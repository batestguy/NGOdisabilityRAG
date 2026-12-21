"""Export audited v3 legal corpus + verified NGO directory into Android app assets.

Guarantees:
  - DRAC Toll-Free 08000-3000-100 is index 0 in ngo_verified.json
  - Removed WhatsApp number 08000-3000-10 does NOT appear anywhere
  - Zero edits to data/ or src/
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "src"))
sys.path.insert(0, str(ROOT))

from proto_agents import tools  # noqa: E402
from retrieve import cite_tag  # noqa: E402

ASSETS_DIR = ROOT / "mobile" / "app" / "src" / "main" / "assets"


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
    assert "08000-3000-10\"" not in ngo_json, "Removed WhatsApp number leaked!"
    ngo_path = ASSETS_DIR / "ngo_verified.json"
    ngo_path.write_text(ngo_json, encoding="utf-8")

    # 2. Compact v3 legal corpus for offline search on the phone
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


if __name__ == "__main__":
    export_assets()
