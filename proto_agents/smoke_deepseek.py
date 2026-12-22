"""Bounded live smoke test against DeepSeek (deepseek-flash).

Requires --live-deepseek flag. Uses DEEPSEEK_API_KEY from environment.
Run with:
  D:\\NGORAG\\.venv-proto\\Scripts\\python.exe proto_agents\\smoke_deepseek.py --live-deepseek
"""
from __future__ import annotations

import io
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "src"))
sys.path.insert(0, str(ROOT))

from proto_agents import graph as graph_mod  # noqa: E402
from proto_agents import llm as llm_mod  # noqa: E402


def _make_sign_png() -> bytes:
    im = Image.new("RGB", (920, 260), "white")
    draw = ImageDraw.Draw(im)
    try:
        font = ImageFont.truetype("arial.ttf", 32)
    except Exception:
        font = ImageFont.load_default()
    draw.rectangle([20, 20, 900, 240], outline="black", width=6)
    draw.multiline_text(
        (60, 75),
        "NOTICE:\nNo wheelchairs allowed inside this bank.",
        fill="black",
        font=font,
        spacing=16,
    )
    buf = io.BytesIO()
    im.save(buf, format="PNG")
    return buf.getvalue()


def main() -> None:
    if "--live-deepseek" not in sys.argv:
        print("Refusing to call DeepSeek without --live-deepseek flag.")
        sys.exit(2)
    if not llm_mod.is_deepseek_configured():
        print("DEEPSEEK_API_KEY is not set.")
        sys.exit(1)

    g = graph_mod.build_graph()
    total_calls = 0

    print(f"Model: {llm_mod.get_deepseek_model_name()}")

    # Call 1: Dual-route text query (triggers 1 LLM call in legal_agent; keyword router handles triage)
    q1 = "My employer refused to hire me because I am blind. What are my rights and who can help me in Lagos?"
    r1 = graph_mod.run_turn(g, q1, thread_id="smoke-1", use_llm=True, plain_language=True, use_faiss=True)
    total_calls += r1["usage"].get("calls", 0)
    print(f"\n=== CALL 1 (dual-route) | calls={r1['usage'].get('calls')} | tokens={r1['usage']} ===")
    print(f"Route: {r1['route']} | Helpline first: {r1['ngos'][0]['phone']}")
    print(f"Citations: {r1['cite_check']} | Warning: {r1['cite_warning']}")
    print(f"Answer:\n{r1['answer']}")
    print("Trace:", [f"{t['agent']}:{t['status']}" for t in r1["agent_trace"]])
    assert r1["ngos"][0]["phone"] == "08000-3000-100"
    assert r1["route"] == "both"
    assert r1["answer"] is not None or r1["cite_warning"] is not None

    # Call 2: Multi-turn follow-up on same thread_id
    q2 = "What penalty can they face for that?"
    r2 = graph_mod.run_turn(g, q2, thread_id="smoke-1", use_llm=True, plain_language=True, use_faiss=True)
    total_calls += r2["usage"].get("calls", 0)
    print(f"\n=== CALL 2 (follow-up) | calls={r2['usage'].get('calls')} | tokens={r2['usage']} ===")
    print(f"Route: {r2['route']} | Citations: {r2['cite_check']} | Warning: {r2['cite_warning']}")
    print(f"Answer:\n{r2['answer']}")
    print("Trace:", [f"{t['agent']}:{t['status']}" for t in r2["agent_trace"]])

    # Call 3: Multimodal vision image upload (note: passes explicit legal wording so keyword router skips extra supervisor LLM call and keeps total <= 3-4)
    sign_bytes = _make_sign_png()
    q3 = "What are my accessibility rights under Nigerian law if I see this sign at a bank building?"
    r3 = graph_mod.run_turn(
        g,
        q3,
        thread_id="smoke-img",
        attachments=[{"filename": "bank_sign.png", "content_type": "image/png", "bytes": sign_bytes}],
        use_llm=True,
        plain_language=True,
        use_faiss=True,
    )
    total_calls += r3["usage"].get("calls", 0)
    print(f"\n=== CALL 3 (vision image) | calls={r3['usage'].get('calls')} | tokens={r3['usage']} ===")
    print(f"Route: {r3['route']} | Attachments: {r3['attachment_summaries']}")
    print(f"OCR: {r3['extracted_media_text']!r}")
    print(f"Citations: {r3['cite_check']} | Warning: {r3['cite_warning']}")
    print(f"Answer:\n{r3['answer']}")
    print("Trace:", [f"{t['agent']}:{t['status']}" for t in r3["agent_trace"]])

    # Call 4: Multilingual Hausa turn (supervisor keyword extraction + cited Hausa reply)
    q4 = "Mai aiki na ya ki dauka na aiki saboda makanta. Menene hakki na a dokar Najeriya?"
    r4 = graph_mod.run_turn(
        g,
        q4,
        thread_id="smoke-ha",
        use_llm=True,
        plain_language=True,
        use_faiss=True,
        language="ha",
    )
    total_calls += r4["usage"].get("calls", 0)
    print(f"\n=== CALL 4 (Hausa multilingual) | calls={r4['usage'].get('calls')} | tokens={r4['usage']} ===")
    print(f"Route: {r4['route']} | Helpline first: {r4['ngos'][0]['phone']}")
    print(f"Translation notice: {r4['translation_notice']}")
    print(f"Citations: {r4['cite_check']} | Warning: {r4['cite_warning']}")
    print(f"Answer:\n{r4['answer']}")
    print("Trace:", [f"{t['agent']}:{t['status']}" for t in r4["agent_trace"]])
    assert r4["ngos"][0]["phone"] == "08000-3000-100"
    assert r4["language"] == "ha"
    if r4["answer"] is not None:
        assert r4["translation_notice"] is not None
        assert all(c["number_ok"] for c in r4["cite_check"])

    print(f"\nDONE — total DeepSeek LLM calls made: {total_calls}")


if __name__ == "__main__":
    main()
