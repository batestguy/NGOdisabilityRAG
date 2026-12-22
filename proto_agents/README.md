# DRLCA Multi-Agent Multimodal Prototype (`proto_agents/`)

Isolated prototype branch (`proto/langgraph-mobile`) that wraps the audited `src/` modules with:
- **6-node LangGraph workflow** (`intake` -> `supervisor` -> `legal_agent` / `ngo_agent` / `news_agent` -> `verifier`) with `MemorySaver` multi-turn memory.
- **Hybrid RAG** combining `src/retrieve.py::PerDocRetriever` (corpus v3, `MIN_SCORE = 0.10`) with a local **FAISS** `IndexFlatIP` vector store (`BAAI/bge-small-en-v1.5` via FastEmbed, cached inside `D:\NGORAG\.cache\fastembed`).
- **Separate Recent Cases & News Agent (`case_news.py`)** using free Google News RSS (Nigeria/Africa) strictly isolated from statutory law answers, with relevance filtering and fail-closed `[Web N]` citation checks.
- **Multilingual online replies** (`en`, `pcm`, `ha`, `ig`, `yo`, `auto`) using **DeepSeek `deepseek-flash`** (text + image) with **Robolexi** greetings, optional sanitized display name, verbatim English citation tags, and an explicit AI-translation notice.
- **Strict citation verification** via `src/rag.py::verify_citations()` with 1 bounded repair retry and fail-closed fallback.
- **Multimodal intake** for images (resize + base64 + RapidOCR) and PDFs (PyMuPDF + OCR fallback), capped at 10 MB.

## Run on Drive D (`D:\NGORAG\.venv-proto`)

```powershell
# 1. Build local FAISS index (2,355 corpus v3 chunks)
$env:FASTEMBED_CACHE_PATH = "D:\NGORAG\.cache\fastembed"
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\build_vectorstore.py

# 2. Export Android offline assets (NGO JSON, SQLite FTS5 DB, ONNX vector bundle)
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\export_mobile_assets.py

# 3. Offline automated test suite (0 API calls)
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\test_proto.py

# 4. Bounded live DeepSeek smoke test (spends a few API calls)
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\smoke_deepseek.py --live-deepseek

# 5. Run local FastAPI server + HTML Phone Mode (open http://127.0.0.1:8000 in Chrome/Edge)
D:\NGORAG\.venv-proto\Scripts\python.exe -m uvicorn proto_agents.api:app --host 0.0.0.0 --port 8000
```

## Notes
- Never commit `.venv-proto/`, `.cache/`, or `proto_agents/vectorstore/`.
- Existing `src/`, `app.py`, `data/`, and `C:\conda-envs\drlca-rag` remain untouched.
- DRAC Toll-Free `08000-3000-100` is always returned first; the removed WhatsApp number is excluded.
