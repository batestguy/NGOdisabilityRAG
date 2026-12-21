"""Offline automated tests for the DRLCA LangGraph multi-agent multimodal prototype.

Zero API calls, zero spend. Run with:
  D:\\NGORAG\\.venv-proto\\Scripts\\python.exe proto_agents\\test_proto.py
"""
from __future__ import annotations

import io
import sys
from pathlib import Path

from langchain_core.messages import AIMessage
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "src"))
sys.path.insert(0, str(ROOT))

from proto_agents import graph as graph_mod  # noqa: E402
from proto_agents import multimodal, tools  # noqa: E402
from proto_agents.vectorstore import FaissVectorStore  # noqa: E402


def _make_text_png(text: str) -> bytes:
    im = Image.new("RGB", (900, 220), "white")
    draw = ImageDraw.Draw(im)
    try:
        font = ImageFont.truetype("arial.ttf", 28)
    except Exception:
        font = ImageFont.load_default()
    draw.multiline_text((30, 60), text, fill="black", font=font, spacing=10)
    buf = io.BytesIO()
    im.save(buf, format="PNG")
    return buf.getvalue()


def _make_pdf(text: str) -> bytes:
    import fitz

    doc = fitz.open()
    page = doc.new_page()
    page.insert_text((50, 72), text, fontsize=14)
    pdf_bytes = doc.tobytes()
    doc.close()
    return pdf_bytes


class FakeLLM:
    """Deterministic mock LLM returning scripted AIMessages in order."""

    def __init__(self, replies: list[str]):
        self.replies = list(replies)
        self.calls: list[list] = []

    def invoke(self, messages):
        self.calls.append(messages)
        text = self.replies.pop(0) if self.replies else "I can't answer this from the available excerpts."
        return AIMessage(content=text, usage_metadata={"input_tokens": 100, "output_tokens": 40, "total_tokens": 140})


def check(name: str, cond: bool, detail: str = "") -> None:
    if not cond:
        raise AssertionError(f"FAIL: {name} {detail}")
    print(f"PASS: {name}" + (f" -- {detail}" if detail else ""))


def main() -> None:
    # 1. Corpus & FAISS vector database
    docs = tools.get_corpus_v3()
    stats = tools.get_system_stats()
    check("corpus-v3-loaded", stats["corpus_chunks"] > 2000, f"chunks={stats['corpus_chunks']}")
    fs: FaissVectorStore = tools.get_faiss_store()
    check("faiss-ready", fs.ready and fs.count == stats["corpus_chunks"], f"faiss_chunks={fs.count}")

    sem_hits = fs.search("Can my employer refuse to hire me because I'm blind?", k_per_doc=4, min_cosine=0.45)
    sem_tags = [h["tag"] for h in sem_hits]
    check("faiss-finds-act-cl-29", "[Act cl. 29]" in sem_tags, f"top_tags={sem_tags[:8]}")

    # 2. Multimodal intake (image OCR + base64 JPEG, and PDF extraction)
    png_bytes = _make_text_png("DISMISSAL NOTICE\nTerminated for using a wheelchair")
    att_img = multimodal.process_attachment("notice.png", "image/png", png_bytes)
    check("intake-image-b64", att_img["image_data_url"].startswith("data:image/jpeg;base64,"))
    check("intake-image-ocr", "wheelchair" in att_img["extracted_text"].lower() or "notice" in att_img["extracted_text"].lower(),
          f"ocr={att_img['extracted_text']!r}")

    pdf_bytes = _make_pdf("Refusal of employment due to visual impairment in Lagos.")
    att_pdf = multimodal.process_attachment("letter.pdf", "application/pdf", pdf_bytes)
    check("intake-pdf-text", "visual impairment" in att_pdf["extracted_text"].lower(), f"chars={len(att_pdf['extracted_text'])}")

    # 3. Offline LangGraph routing (zero LLM calls)
    g_off = graph_mod.build_graph()
    r_greet = graph_mod.run_turn(g_off, "hello", thread_id="t-greet", use_llm=False)
    check("route-greeting", r_greet["route"] == "greeting" and r_greet["ngos"][0]["phone"] == "08000-3000-100")

    r_clar = graph_mod.run_turn(g_off, "xyzqw", thread_id="t-clar", use_llm=False)
    check("route-clarify", r_clar["route"] == "clarify")

    r_ngo = graph_mod.run_turn(g_off, "I need help finding deaf organisations in Lagos", thread_id="t-ngo", use_llm=False)
    check("route-ngo", r_ngo["route"] == "ngo" and r_ngo["ngos"][0]["phone"] == "08000-3000-100" and len(r_ngo["ngos"]) >= 2,
          f"count={len(r_ngo['ngos'])}, first={r_ngo['ngos'][0]['name']}")

    r_both = graph_mod.run_turn(
        g_off,
        "My employer fired me because of my disability, who can help in Lagos?",
        thread_id="t-both",
        use_llm=False,
    )
    check("route-dual-both", r_both["route"] == "both" and len(r_both["excerpts"]) > 0 and len(r_both["ngos"]) >= 2,
          f"excerpts={len(r_both['excerpts'])}, ngos={len(r_both['ngos'])}")
    check("offline-answer-pending-not-faked", r_both["answer"] is None and not r_both["refused"])

    r_refuse = graph_mod.run_turn(
        g_off,
        "quantum teleportation rights zebra unleaded gasoline",
        thread_id="t-refuse",
        use_llm=False,
        use_faiss=True,
    )
    check("layer1-refusal-or-strict-floor", r_refuse["route"] in ("legal", "clarify"),
          f"route={r_refuse['route']}, refused={r_refuse['refused']}, n_excerpts={len(r_refuse['excerpts'])}")

    # 4. Multi-turn memory check
    r_m1 = graph_mod.run_turn(g_off, "What are the rights of blind employees under the Disability Act?", thread_id="t-multi", use_llm=False)
    r_m2 = graph_mod.run_turn(g_off, "What penalty for that?", thread_id="t-multi", use_llm=False)
    check("multi-turn-followup", r_m1["route"] == "legal" and r_m2["route"] == "legal" and len(r_m2["excerpts"]) > 0,
          f"turn2_route={r_m2['route']}")

    # 5. Verifier Case A: catches fabricated [Act cl. 999], retries ONCE, succeeds with real tag
    ret = tools.hybrid_legal_retrieve("What are the rights of persons with disabilities to employment?", use_faiss=True)
    valid_tag = ret["hits"][0]["tag"]
    fake_repair = FakeLLM([
        "You have employment rights [Act cl. 999].",
        f"Nigerian law protects employment rights {valid_tag}.",
    ])
    g_repair = graph_mod.build_graph(llm_factory=lambda: fake_repair)
    r_rep = graph_mod.run_turn(
        g_repair,
        "What are the rights of persons with disabilities to employment?",
        thread_id="t-repair",
        use_llm=True,
    )
    check(
        "verifier-retry-repairs-bad-tag",
        r_rep["answer"] is not None
        and valid_tag in r_rep["answer"]
        and all(c["number_ok"] for c in r_rep["cite_check"])
        and len(fake_repair.calls) == 2,
        f"calls={len(fake_repair.calls)}, checks={r_rep['cite_check']}",
    )

    # 6. Verifier Case B: keeps fabricating [Act cl. 999] -> fail-closed hides prose
    fake_bad = FakeLLM([
        "Fabricated claim one [Act cl. 999].",
        "Fabricated claim two [Act cl. 999].",
    ])
    g_bad = graph_mod.build_graph(llm_factory=lambda: fake_bad)
    r_bad = graph_mod.run_turn(
        g_bad,
        "What are the rights of persons with disabilities to employment?",
        thread_id="t-failclosed",
        use_llm=True,
    )
    check(
        "verifier-fail-closed",
        r_bad["answer"] is None and r_bad["cite_warning"] is not None and len(r_bad["excerpts"]) > 0,
        f"warning={r_bad['cite_warning']!r}",
    )

    # 7. Verifier Case C: Layer 2 semantic refusal (NO_ANSWER_SENTENCE)
    fake_refuse = FakeLLM([tools.rag.NO_ANSWER_SENTENCE])
    g_ref2 = graph_mod.build_graph(llm_factory=lambda: fake_refuse)
    r_ref2 = graph_mod.run_turn(
        g_ref2,
        "What are the rights of persons with disabilities to employment?",
        thread_id="t-layer2",
        use_llm=True,
    )
    check("verifier-layer2-refusal", r_ref2["refused"] is True and r_ref2["answer"] == tools.rag.REFUSAL_MESSAGE)

    # 8. FastAPI TestClient checks (JSON + multipart image upload)
    from fastapi.testclient import TestClient
    from proto_agents import api as api_mod

    client = TestClient(api_mod.app)
    rh = client.get("/health")
    check("api-health-200", rh.status_code == 200 and rh.json()["faiss_ready"] is True, str(rh.json()))

    rn = client.get("/ngos?location=Lagos")
    check("api-ngos-helpline-first", rn.status_code == 200 and rn.json()["ngos"][0]["phone"] == "08000-3000-100")

    rc = client.post("/chat", json={"message": "Who can help deaf people in Kano?", "thread_id": "api-1", "use_llm": False})
    check("api-chat-json", rc.status_code == 200 and rc.json()["route"] == "ngo" and rc.json()["ngos"][0]["is_helpline"] is True)

    rm = client.post(
        "/chat",
        data={"message": "Is this legal?", "thread_id": "api-2", "use_llm": "false"},
        files={"file": ("notice.png", png_bytes, "image/png")},
    )
    check("api-chat-multipart-image", rm.status_code == 200 and len(rm.json()["attachment_summaries"]) == 1,
          str(rm.json()["attachment_summaries"]))

    print("\nALL OFFLINE PROTO TESTS PASSED (zero API calls spent).")


if __name__ == "__main__":
    main()
