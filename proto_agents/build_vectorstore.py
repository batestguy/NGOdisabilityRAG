"""Build the local FAISS vector database inside D:\\NGORAG\\proto_agents\\vectorstore\\."""
from __future__ import annotations

import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "src"))
sys.path.insert(0, str(ROOT))

from rag import build_corpus  # noqa: E402
from proto_agents.vectorstore import FaissVectorStore, build_faiss_index  # noqa: E402
from retrieve import corpus_sha256  # noqa: E402


def main() -> None:
    t0 = time.perf_counter()
    print("Building corpus v3 (read-only from src/rag.py)...")
    docs = build_corpus("v3")
    sha = corpus_sha256(docs)
    for doc_id, chunks in docs.items():
        print(f"  {doc_id}: {len(chunks)} chunks")

    print("Embedding chunks with BAAI/bge-small-en-v1.5 (FastEmbed ONNX, cached in .cache/fastembed)...")
    info = build_faiss_index(docs, corpus_version="v3")
    elapsed = time.perf_counter() - t0
    print(f"Built FAISS index: {info['count']} vectors, dim={info['dim']}, sha={info['corpus_sha256'][:12]}... in {elapsed:.1f}s")
    print(f"  index: {info['index_path']}")
    print(f"  meta : {info['meta_path']}")

    store = FaissVectorStore(expected_sha256=sha)
    assert store.ready, f"Vector store failed reload: {store.reason}"
    test_q = "Can my employer refuse to hire me because I'm blind?"
    hits = store.search(test_q, k_per_doc=3, min_cosine=0.50)
    print(f"\nSanity query: {test_q!r}")
    for h in hits[:8]:
        print(f"  {h['tag']:<28} cosine={h['score']:.4f}")


if __name__ == "__main__":
    main()
