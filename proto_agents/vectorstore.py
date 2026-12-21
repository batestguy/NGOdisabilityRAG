"""Local FAISS vector database for DRLCA corpus v3 (semantic search, Drive D workspace-local).

Stores:
  - D:\\NGORAG\\proto_agents\\vectorstore\\faiss_v3.index  (IndexFlatIP over L2-normalized vectors)
  - D:\\NGORAG\\proto_agents\\vectorstore\\chunks_v3.json  (metadata + corpus_sha256 + model_name)
Model cache lives strictly inside D:\\NGORAG\\.cache\\fastembed.
"""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "src"
if str(SRC_DIR) not in sys.path:
    sys.path.insert(0, str(SRC_DIR))

VECTORSTORE_DIR = ROOT / "proto_agents" / "vectorstore"
INDEX_PATH = VECTORSTORE_DIR / "faiss_v3.index"
META_PATH = VECTORSTORE_DIR / "chunks_v3.json"
FASTEMBED_CACHE_DIR = ROOT / ".cache" / "fastembed"
EMBED_MODEL_NAME = "BAAI/bge-small-en-v1.5"

_embedder = None


def _get_embedder():
    global _embedder
    if _embedder is None:
        FASTEMBED_CACHE_DIR.mkdir(parents=True, exist_ok=True)
        os.environ.setdefault("FASTEMBED_CACHE_PATH", str(FASTEMBED_CACHE_DIR))
        from fastembed import TextEmbedding

        _embedder = TextEmbedding(
            model_name=EMBED_MODEL_NAME,
            cache_dir=str(FASTEMBED_CACHE_DIR),
        )
    return _embedder


def build_faiss_index(docs: dict[str, list[Any]], corpus_version: str = "v3") -> dict[str, Any]:
    """Embed all corpus chunks and write a normalized FAISS IndexFlatIP store."""
    import faiss
    import numpy as np

    from retrieve import cite_tag, corpus_sha256

    sha = corpus_sha256(docs)
    records: list[dict[str, Any]] = []
    texts: list[str] = []

    for doc_id, chunks in docs.items():
        for c in chunks:
            tag = cite_tag(doc_id, c.ref)
            records.append(
                {
                    "doc_id": doc_id,
                    "ref": c.ref,
                    "tag": tag,
                    "text": c.text,
                }
            )
            # Include the document tag header so semantic search can match section references
            texts.append(f"{tag}\n{c.text}")

    embedder = _get_embedder()
    vectors = list(embedder.embed(texts, batch_size=64))
    mat = np.asarray(vectors, dtype=np.float32)
    faiss.normalize_L2(mat)

    dim = int(mat.shape[1])
    index = faiss.IndexFlatIP(dim)
    index.add(mat)

    VECTORSTORE_DIR.mkdir(parents=True, exist_ok=True)
    faiss.write_index(index, str(INDEX_PATH))
    payload = {
        "corpus_version": corpus_version,
        "corpus_sha256": sha,
        "model_name": EMBED_MODEL_NAME,
        "dim": dim,
        "count": len(records),
        "chunks": records,
    }
    META_PATH.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
    return {
        "index_path": str(INDEX_PATH),
        "meta_path": str(META_PATH),
        "count": len(records),
        "dim": dim,
        "corpus_sha256": sha,
        "model_name": EMBED_MODEL_NAME,
    }


class FaissVectorStore:
    """Read-only wrapper over the built local FAISS index with corpus hash verification."""

    def __init__(self, expected_sha256: str | None = None):
        self.ready = False
        self.index = None
        self.chunks: list[dict[str, Any]] = []
        self.meta: dict[str, Any] = {}
        self.reason = "not built"

        if not INDEX_PATH.exists() or not META_PATH.exists():
            return

        import faiss

        payload = json.loads(META_PATH.read_text(encoding="utf-8"))
        if expected_sha256 and payload.get("corpus_sha256") != expected_sha256:
            self.reason = (
                f"stale corpus hash (index={str(payload.get('corpus_sha256'))[:12]}, "
                f"corpus={expected_sha256[:12]})"
            )
            return

        self.index = faiss.read_index(str(INDEX_PATH))
        self.chunks = payload["chunks"]
        self.meta = {k: v for k, v in payload.items() if k != "chunks"}
        self.ready = True
        self.reason = "ready"

    @property
    def count(self) -> int:
        return len(self.chunks) if self.ready else 0

    def search(
        self,
        query: str,
        k_per_doc: int = 3,
        min_cosine: float = 0.56,
        search_top_k: int = 60,
    ) -> list[dict[str, Any]]:
        """Semantic per-doc search returning top cosine hits per document."""
        if not self.ready or not (query or "").strip():
            return []

        import faiss
        import numpy as np

        embedder = _get_embedder()
        qvec = np.asarray(list(embedder.embed([query])), dtype=np.float32)
        faiss.normalize_L2(qvec)

        k_search = min(search_top_k, len(self.chunks))
        scores, indices = self.index.search(qvec, k_search)

        per_doc_counts: dict[str, int] = {}
        results: list[dict[str, Any]] = []
        for score, idx in zip(scores[0], indices[0]):
            if idx < 0:
                continue
            sc = float(score)
            if sc < min_cosine:
                continue
            row = self.chunks[int(idx)]
            doc_id = row["doc_id"]
            if per_doc_counts.get(doc_id, 0) >= k_per_doc:
                continue
            per_doc_counts[doc_id] = per_doc_counts.get(doc_id, 0) + 1
            results.append(
                {
                    "doc_id": doc_id,
                    "ref": row["ref"],
                    "tag": row["tag"],
                    "text": row["text"],
                    "score": round(sc, 4),
                    "retrieval_source": "faiss",
                }
            )
        return results
