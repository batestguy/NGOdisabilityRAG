"""Read-only adapter wrapping DRLCA's audited src/ modules + local FAISS vector DB."""
from __future__ import annotations

import re
import sys
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "src"
if str(SRC_DIR) not in sys.path:
    sys.path.insert(0, str(SRC_DIR))

import chat  # noqa: E402
import ngo  # noqa: E402
import rag  # noqa: E402
import retrieve  # noqa: E402
import router  # noqa: E402

from proto_agents.vectorstore import FaissVectorStore  # noqa: E402

NGO_CSV = ROOT / "data" / "ngo.csv"

LEGAL_INFO_NOTICE = (
    "This tool gives general information from the text of Nigerian law. "
    "It is not legal advice, and no lawyer has checked it yet. For help with "
    "your own situation, call DRAC on 08000-3000-100."
)

HELPLINE_INFO = {
    "name": "DRAC Toll-Free (National Helpline)",
    "phone": ngo.DRAC_TOLLFREE,
}

# Lazy singletons
_corpus_v3 = None
_corpus_sha: str | None = None
_retriever = None
_faiss_store: FaissVectorStore | None = None
_ngo_df = None


def get_corpus_v3():
    global _corpus_v3, _corpus_sha
    if _corpus_v3 is None:
        _corpus_v3 = rag.build_corpus("v3")
        _corpus_sha = retrieve.corpus_sha256(_corpus_v3)
    return _corpus_v3


def get_retriever() -> retrieve.PerDocRetriever:
    global _retriever
    if _retriever is None:
        _retriever = retrieve.PerDocRetriever(get_corpus_v3())
    return _retriever


def get_faiss_store() -> FaissVectorStore:
    global _faiss_store
    if _faiss_store is None:
        get_corpus_v3()
        _faiss_store = FaissVectorStore(expected_sha256=_corpus_sha)
    return _faiss_store


def get_ngo_df():
    global _ngo_df
    if _ngo_df is None:
        _ngo_df = ngo.load_ngo(str(NGO_CSV))
    return _ngo_df


def get_system_stats() -> dict[str, Any]:
    docs = get_corpus_v3()
    total_chunks = sum(len(v) for v in docs.values())
    fs = get_faiss_store()
    df = get_ngo_df()
    return {
        "corpus_version": "v3",
        "corpus_chunks": total_chunks,
        "faiss_ready": fs.ready,
        "faiss_chunks": fs.count,
        "ngo_count": len(df),
        "helpline": ngo.DRAC_TOLLFREE,
    }


def _compact_media_keywords(text: str, max_words: int = 40) -> str:
    words = re.findall(r"[A-Za-z0-9]+", text or "")
    # Deduplicate while preserving order so OCR noise doesn't drown the query
    seen: set[str] = set()
    kept: list[str] = []
    for w in words:
        low = w.lower()
        if len(low) <= 2 or low in seen:
            continue
        seen.add(low)
        kept.append(w)
        if len(kept) >= max_words:
            break
    return " ".join(kept)


def hybrid_legal_retrieve(
    question: str,
    user_history: list[str] | None = None,
    media_text: str = "",
    supervisor_keywords: str = "",
    use_faiss: bool = True,
    k_per_doc: int | None = None,
    max_total: int = 16,
    faiss_min_cosine: float = 0.56,
    faiss_only_refusal_floor: float = 0.65,
) -> dict[str, Any]:
    """Combine audited v3 TF-IDF PerDocRetriever + local FAISS semantic search via RRF."""
    retriever = get_retriever()
    k = k_per_doc if k_per_doc is not None else rag.K_PER_DOC
    top_n = rag.default_top_n(retriever)

    history_objs = [{"question": t} for t in (user_history or []) if (t or "").strip()]
    ctx_q, ctx_meta = chat.contextualise(history_objs, question)

    extra_parts = []
    if supervisor_keywords.strip():
        extra_parts.append(supervisor_keywords.strip())
    media_kw = _compact_media_keywords(media_text, max_words=40)
    if media_kw:
        extra_parts.append(media_kw)
    full_query = f"{ctx_q} {' '.join(extra_parts)}".strip() if extra_parts else ctx_q

    # 1. Lexical retrieval (audited src/retrieve.py + MIN_SCORE = 0.10 floor)
    raw_lex = retriever.query(full_query, k=k)
    merged_lex = retrieve.select_top(raw_lex, top_n, min_per_doc=1, floor=rag.MIN_SCORE)
    lex_hits = [h for h in merged_lex if h.score >= rag.MIN_SCORE]

    # 2. Semantic vector DB retrieval (local FAISS + BAAI/bge-small-en-v1.5)
    faiss_hits: list[dict[str, Any]] = []
    fs = get_faiss_store() if use_faiss else None
    if fs is not None and fs.ready:
        faiss_hits = fs.search(full_query, k_per_doc=3, min_cosine=faiss_min_cosine)

    # Layer 1 refusal gate:
    # - Always allow if audited lexical retrieval cleared MIN_SCORE.
    # - Only allow FAISS-only rescue if top semantic similarity is genuinely strong
    #   (prevents nonsense like "quantum teleportation zebra" from passing).
    top_faiss = max((h["score"] for h in faiss_hits), default=0.0)
    if not lex_hits and top_faiss < faiss_only_refusal_floor:
        return {
            "retrieval_query": full_query,
            "ctx_meta": ctx_meta,
            "hits": [],
            "status_notes": [],
            "refused": True,
            "lex_count": 0,
            "faiss_count": len(faiss_hits),
        }

    # 3. Reciprocal Rank Fusion (RRF) deduplicated by (doc_id, ref, text)
    rrf_k = 60.0
    combined: dict[tuple[str, str, str], dict[str, Any]] = {}

    for rank, h in enumerate(lex_hits):
        key = (h.doc_id, h.ref, h.text)
        tag = retrieve.cite_tag(h.doc_id, h.ref)
        entry = combined.setdefault(
            key,
            {
                "doc_id": h.doc_id,
                "ref": h.ref,
                "tag": tag,
                "text": h.text,
                "score": round(float(h.score), 4),
                "rrf": 0.0,
                "sources": set(),
            },
        )
        entry["rrf"] += 1.0 / (rrf_k + rank + 1)
        entry["sources"].add("lexical")

    # If lexical had zero hits, keep only high-confidence FAISS hits
    eligible_faiss = (
        faiss_hits if lex_hits else [h for h in faiss_hits if h["score"] >= faiss_only_refusal_floor]
    )
    for rank, h in enumerate(eligible_faiss):
        key = (h["doc_id"], h["ref"], h["text"])
        entry = combined.setdefault(
            key,
            {
                "doc_id": h["doc_id"],
                "ref": h["ref"],
                "tag": h["tag"],
                "text": h["text"],
                "score": round(float(h["score"]), 4),
                "rrf": 0.0,
                "sources": set(),
            },
        )
        entry["rrf"] += 1.0 / (rrf_k + rank + 1)
        entry["sources"].add("faiss")
        # Keep the higher readable similarity score when hybrid
        if "lexical" not in entry["sources"]:
            entry["score"] = round(float(h["score"]), 4)

    ranked = sorted(combined.values(), key=lambda x: (-x["rrf"], -x["score"]))[:max_total]

    hits_out: list[dict[str, Any]] = []
    seen_docs: set[str] = set()
    for item in ranked:
        srcs = item["sources"]
        source_label = "hybrid" if len(srcs) > 1 else next(iter(srcs))
        seen_docs.add(item["doc_id"])
        hits_out.append(
            {
                "doc_id": item["doc_id"],
                "ref": item["ref"],
                "tag": item["tag"],
                "text": item["text"],
                "score": item["score"],
                "retrieval_source": source_label,
            }
        )

    status_notes = [
        rag.DOC_STATUS_NOTES[d]
        for d in ("accessregs2023",)
        if d in seen_docs and d in rag.DOC_STATUS_NOTES
    ]

    return {
        "retrieval_query": full_query,
        "ctx_meta": ctx_meta,
        "hits": hits_out,
        "status_notes": status_notes,
        "refused": False,
        "lex_count": len(lex_hits),
        "faiss_count": len(eligible_faiss),
    }


def lookup_verified_ngos(
    question: str,
    user_history: list[str] | None = None,
    k: int = 5,
) -> dict[str, Any]:
    """Verified Nigerian NGO lookup with DRAC Toll-Free ALWAYS at index 0."""
    df = get_ngo_df()
    history_objs = [{"question": t} for t in (user_history or []) if (t or "").strip()]
    slots = chat.merge_help_slots(history_objs, question)
    frame, meta = ngo.find_ngo_with_meta(
        df,
        disability=slots.get("disability", ""),
        location=slots.get("location", ""),
        k=k,
    )
    records = []
    for i, row in enumerate(frame.to_dict("records")):
        records.append(
            {
                "name": str(row.get("name") or ""),
                "disability_focus": str(row.get("disability_focus") or ""),
                "location": str(row.get("location") or ""),
                "phone": str(row.get("phone") or ""),
                "email": str(row.get("email") or ""),
                "website": str(row.get("website") or ""),
                "description": str(row.get("description") or ""),
                "is_helpline": i < ngo.N_HELPLINES,
            }
        )
    return {
        "slots": slots,
        "records": records,
        "meta": meta,
    }


def verify_answer_citations(answer: str, hits: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Run audited src/rag.py verify_citations() verbatim against retrieved hits."""
    hit_objs = [
        retrieve.Hit(doc_id=h["doc_id"], ref=h["ref"], text=h["text"], score=h.get("score", 0.0))
        for h in hits
    ]
    return rag.verify_citations(answer, hit_objs)


def extract_citations(answer: str) -> list[str]:
    return rag.extract_citations(answer)
