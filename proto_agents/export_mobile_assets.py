"""Export audited v3 legal corpus, verified NGO directory, SQLite FTS5 DB,
and quantized ONNX semantic search bundle into Android app assets.

Guarantees:
  - DRAC Toll-Free 08000-3000-100 is index 0 in ngo_verified.json
  - Removed WhatsApp number 08000-3000-10 does NOT appear anywhere
  - legal_v3.db and assets/vectorstore/* are gitignored and built locally from FAISS + FastEmbed cache
  - Zero edits to data/ or src/
"""
from __future__ import annotations

import json
import shutil
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "src"))
sys.path.insert(0, str(ROOT))

from proto_agents import tools, vectorstore  # noqa: E402
from retrieve import cite_tag  # noqa: E402

ASSETS_DIR = ROOT / "mobile" / "app" / "src" / "main" / "assets"
ANDROID_VECTOR_DIR = ASSETS_DIR / "vectorstore"
SQLITE_DB_PATH = ASSETS_DIR / "legal_v3.db"


def _find_fastembed_snapshot() -> Path:
    cache = vectorstore.FASTEMBED_CACHE_DIR
    matches = sorted(cache.rglob("model_optimized.onnx"))
    if not matches:
        matches = sorted(cache.rglob("*.onnx"))
    if not matches:
        raise FileNotFoundError(
            f"No ONNX model found inside {cache}. Run proto_agents/build_vectorstore.py first."
        )
    return matches[0].parent


def _export_vocab_txt(snap_dir: Path, dest_path: Path) -> int:
    vocab_src = snap_dir / "vocab.txt"
    if vocab_src.exists():
        shutil.copy2(vocab_src, dest_path)
        lines = dest_path.read_text(encoding="utf-8").splitlines()
        return len(lines)

    tok_json = snap_dir / "tokenizer.json"
    if not tok_json.exists():
        raise FileNotFoundError(f"Neither vocab.txt nor tokenizer.json found in {snap_dir}")
    data = json.loads(tok_json.read_text(encoding="utf-8"))
    vocab = data.get("model", {}).get("vocab", {})
    if not vocab:
        raise ValueError(f"No model.vocab found in {tok_json}")

    ordered = sorted(vocab.items(), key=lambda kv: int(kv[1]))
    # Validate contiguous 0..N-1 IDs so line index == token ID
    expected_ids = list(range(len(ordered)))
    actual_ids = [int(v) for _, v in ordered]
    if actual_ids != expected_ids:
        raise ValueError("tokenizer.json vocab IDs are not contiguous starting at 0")

    dest_path.write_text("\n".join(tok for tok, _ in ordered) + "\n", encoding="utf-8")
    return len(ordered)


def _export_sqlite_fts(chunks: list[dict], corpus_version: str, corpus_sha256: str) -> None:
    if SQLITE_DB_PATH.exists():
        SQLITE_DB_PATH.unlink()

    conn = sqlite3.connect(str(SQLITE_DB_PATH))
    try:
        cur = conn.cursor()
        cur.execute("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT)")
        cur.execute(
            """
            CREATE TABLE chunks (
                id INTEGER PRIMARY KEY,
                doc_id TEXT NOT NULL,
                ref TEXT NOT NULL,
                tag TEXT NOT NULL,
                text TEXT NOT NULL
            )
            """
        )
        cur.execute(
            """
            CREATE VIRTUAL TABLE chunks_fts USING fts5(
                tag,
                text,
                content='chunks',
                content_rowid='id',
                tokenize='porter unicode61'
            )
            """
        )
        cur.executemany(
            "INSERT INTO chunks (id, doc_id, ref, tag, text) VALUES (?, ?, ?, ?, ?)",
            [
                (idx, c["doc_id"], c["ref"], c["tag"], c["text"])
                for idx, c in enumerate(chunks)
            ],
        )
        cur.execute("INSERT INTO chunks_fts(chunks_fts) VALUES('rebuild')")
        cur.executemany(
            "INSERT INTO meta (key, value) VALUES (?, ?)",
            [
                ("corpus_version", corpus_version),
                ("corpus_sha256", corpus_sha256),
                ("count", str(len(chunks))),
            ],
        )
        conn.commit()
    finally:
        conn.close()


def _export_onnx_vector_bundle() -> tuple[int, int, str]:
    import faiss
    import numpy as np
    import onnxruntime as ort

    if not vectorstore.INDEX_PATH.exists() or not vectorstore.META_PATH.exists():
        raise FileNotFoundError(
            "FAISS index not found. Run proto_agents/build_vectorstore.py first."
        )

    meta = json.loads(vectorstore.META_PATH.read_text(encoding="utf-8"))
    chunks = meta["chunks"]
    sha = meta["corpus_sha256"]
    corpus_version = meta.get("corpus_version", "v3")

    index = faiss.read_index(str(vectorstore.INDEX_PATH))
    n = int(index.ntotal)
    d = int(index.d)
    if n != len(chunks):
        raise ValueError(f"FAISS vector count {n} != chunks metadata count {len(chunks)}")

    mat = index.reconstruct_n(0, n).astype("<f4", copy=False)
    # Re-normalize defensively for exact dot-product cosine similarity on Android
    norms = np.linalg.norm(mat, axis=1, keepdims=True)
    norms[norms == 0] = 1.0
    mat = (mat / norms).astype("<f4", copy=False)

    ANDROID_VECTOR_DIR.mkdir(parents=True, exist_ok=True)
    emb_path = ANDROID_VECTOR_DIR / "embeddings_v3.f32"
    mat.tofile(str(emb_path))

    snap_dir = _find_fastembed_snapshot()
    onnx_src = snap_dir / "model_optimized.onnx"
    if not onnx_src.exists():
        onnx_src = sorted(snap_dir.glob("*.onnx"))[0]
    onnx_dest = ANDROID_VECTOR_DIR / "model_optimized.onnx"
    shutil.copy2(onnx_src, onnx_dest)

    sess = ort.InferenceSession(str(onnx_dest), providers=["CPUExecutionProvider"])
    onnx_inputs = [i.name for i in sess.get_inputs()]
    onnx_output = sess.get_outputs()[0].name

    vocab_dest = ANDROID_VECTOR_DIR / "vocab.txt"
    vocab_size = _export_vocab_txt(snap_dir, vocab_dest)

    manifest = {
        "corpus_version": corpus_version,
        "corpus_sha256": sha,
        "model_name": meta.get("model_name", vectorstore.EMBED_MODEL_NAME),
        "count": n,
        "dim": d,
        "vocab_size": vocab_size,
        "onnx_file": "model_optimized.onnx",
        "embeddings_file": "embeddings_v3.f32",
        "vocab_file": "vocab.txt",
        "onnx_inputs": onnx_inputs,
        "onnx_output": onnx_output,
    }
    manifest_path = ANDROID_VECTOR_DIR / "manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2), encoding="utf-8")

    # Build SQLite FTS5 using the exact same row order 0..N-1 as embeddings_v3.f32
    _export_sqlite_fts(chunks, corpus_version=corpus_version, corpus_sha256=sha)

    print(
        f"Exported {SQLITE_DB_PATH.name}: {n} rows (FTS5), "
        f"{SQLITE_DB_PATH.stat().st_size / 1024:.1f} KB"
    )
    print(
        f"Exported {emb_path.name}: {n}x{d} float32, "
        f"{emb_path.stat().st_size / (1024 * 1024):.2f} MB"
    )
    print(
        f"Exported {onnx_dest.name}: {onnx_dest.stat().st_size / (1024 * 1024):.2f} MB "
        f"(inputs={onnx_inputs}, output={onnx_output})"
    )
    print(f"Exported {vocab_dest.name}: {vocab_size} tokens")
    return n, d, sha


def export_assets() -> None:
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Verified NGOs (DRAC always row 0 via ngo.with_helplines())
    df = tools.get_ngo_df()
    with_banner = tools.ngo.with_helplines(df)
    ngo_rows = []
    for i, row in enumerate(with_banner.to_dict("records")):
        ngo_rows.append(
            {
                "name": str(row.get("name") or ""),
                "disability_focus": str(row.get("disability_focus") or ""),
                "location": str(row.get("location") or ""),
                "phone": str(row.get("phone") or ""),
                "email": str(row.get("email") or ""),
                "website": str(row.get("website") or ""),
                "description": str(row.get("description") or ""),
                "is_helpline": i < tools.ngo.N_HELPLINES,
            }
        )

    ngo_payload = {
        "helpline": tools.HELPLINE_INFO,
        "count": len(ngo_rows),
        "ngos": ngo_rows,
    }
    ngo_json = json.dumps(ngo_payload, ensure_ascii=False, indent=1)
    assert "08000-3000-100" in ngo_json
    assert ngo_rows[0]["phone"] == "08000-3000-100"
    assert '08000-3000-10"' not in ngo_json, "Removed WhatsApp number leaked!"
    ngo_path = ASSETS_DIR / "ngo_verified.json"
    ngo_path.write_text(ngo_json, encoding="utf-8")

    # 2. Compact v3 legal corpus metadata (notices, refusal message, fallback chunks)
    docs = tools.get_corpus_v3()
    chunks = []
    for doc_id, doc_chunks in docs.items():
        for c in doc_chunks:
            chunks.append(
                {
                    "doc_id": doc_id,
                    "ref": c.ref,
                    "tag": cite_tag(doc_id, c.ref),
                    "text": c.text,
                }
            )
    corpus_payload = {
        "corpus_version": "v3",
        "legal_notice": tools.LEGAL_INFO_NOTICE,
        "refusal_message": tools.rag.REFUSAL_MESSAGE,
        "status_notes": tools.rag.DOC_STATUS_NOTES,
        "count": len(chunks),
        "chunks": chunks,
    }
    corpus_json = json.dumps(corpus_payload, ensure_ascii=False)
    corpus_path = ASSETS_DIR / "legal_corpus_v3.json"
    corpus_path.write_text(corpus_json, encoding="utf-8")

    print(f"Exported {ngo_path.name}: {len(ngo_rows)} rows, {ngo_path.stat().st_size / 1024:.1f} KB")
    print(f"Exported {corpus_path.name}: {len(chunks)} chunks, {corpus_path.stat().st_size / 1024:.1f} KB")

    # 2b. Shared 5-language UI + 21-NGO translation bundle (committed asset)
    i18n_src = ROOT / "proto_agents" / "static" / "i18n.json"
    i18n_data = json.loads(i18n_src.read_text(encoding="utf-8"))
    for code in ("en", "pcm", "ha", "ig", "yo"):
        assert code in i18n_data.get("ui", {}), f"Missing UI language '{code}' in i18n.json"
    ngos_tr = i18n_data.get("ngos", {})
    missing_ngos = [r["name"] for r in ngo_rows if r["name"] not in ngos_tr]
    assert not missing_ngos, f"Missing NGO translations in i18n.json: {missing_ngos}"
    i18n_dest = ASSETS_DIR / "i18n.json"
    shutil.copy2(i18n_src, i18n_dest)
    print(
        f"Exported {i18n_dest.name}: 5 langs, {len(ngos_tr)} NGOs, "
        f"{i18n_dest.stat().st_size / 1024:.1f} KB"
    )

    # 3. Gitignored on-device hybrid RAG bundle (SQLite FTS5 + ONNX vectors)
    _export_onnx_vector_bundle()


if __name__ == "__main__":
    export_assets()
