"""FastAPI server exposing the DRLCA LangGraph multi-agent multimodal prototype.

Run locally on Drive D:
  D:\\NGORAG\\.venv-proto\\Scripts\\python.exe -m uvicorn proto_agents.api:app --host 0.0.0.0 --port 8000
"""
from __future__ import annotations

from pathlib import Path
from typing import Any

from fastapi import FastAPI, File, Form, HTTPException, Query, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from langgraph.checkpoint.memory import MemorySaver

from proto_agents import graph as graph_mod
from proto_agents import llm as llm_mod
from proto_agents import multimodal, tools
from proto_agents.state import ChatResponse, HealthResponse, NgoItem

app = FastAPI(
    title="DRLCA Multi-Agent Multimodal API (Prototype)",
    version="0.1.0-proto",
    description="LangGraph + DeepSeek + FAISS Hybrid RAG prototype over Nigerian disability-rights law.",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

_checkpointer = MemorySaver()
_compiled_graph = graph_mod.build_graph(checkpointer=_checkpointer)

_STATIC_DIR = Path(__file__).resolve().parent / "static"
if _STATIC_DIR.exists():
    app.mount("/static", StaticFiles(directory=str(_STATIC_DIR)), name="static")


@app.get("/", include_in_schema=False)
def phone_web_ui():
    index_file = _STATIC_DIR / "index.html"
    if not index_file.exists():
        raise HTTPException(status_code=404, detail="HTML Phone Mode UI not found.")
    return FileResponse(str(index_file), media_type="text/html")


@app.get("/offline-bundle")
def offline_bundle() -> dict[str, Any]:
    """Serve verified NGOs + v3 law chunks so HTML Phone Mode works offline in-browser."""
    df = tools.get_ngo_df()
    with_banner = tools.ngo.with_helplines(df)
    ngo_rows = [
        NgoItem(
            name=str(row.get("name") or ""),
            disability_focus=str(row.get("disability_focus") or ""),
            location=str(row.get("location") or ""),
            phone=str(row.get("phone") or ""),
            email=str(row.get("email") or ""),
            website=str(row.get("website") or ""),
            description=str(row.get("description") or ""),
            is_helpline=(i < tools.ngo.N_HELPLINES),
        ).model_dump()
        for i, row in enumerate(with_banner.to_dict("records"))
    ]
    docs = tools.get_corpus_v3()
    chunks = [
        {
            "doc_id": doc_id,
            "ref": c.ref,
            "tag": tools.retrieve.cite_tag(doc_id, c.ref),
            "text": c.text,
        }
        for doc_id, doc_chunks in docs.items()
        for c in doc_chunks
    ]
    return {
        "helpline": tools.HELPLINE_INFO,
        "legal_notice": tools.LEGAL_INFO_NOTICE,
        "refusal_message": tools.rag.REFUSAL_MESSAGE,
        "status_notes": tools.rag.DOC_STATUS_NOTES,
        "ngos": ngo_rows,
        "chunks": chunks,
    }


@app.get("/health", response_model=HealthResponse)
def health() -> HealthResponse:
    stats = tools.get_system_stats()
    return HealthResponse(
        status="ok",
        corpus_version=stats["corpus_version"],
        corpus_chunks=stats["corpus_chunks"],
        faiss_ready=stats["faiss_ready"],
        faiss_chunks=stats["faiss_chunks"],
        ngo_count=stats["ngo_count"],
        helpline=stats["helpline"],
        deepseek_configured=llm_mod.is_deepseek_configured(),
        model=llm_mod.get_deepseek_model_name(),
    )


@app.get("/ngos")
def list_ngos(
    disability: str = Query(default=""),
    location: str = Query(default=""),
    k: int = Query(default=25, ge=1, le=50),
) -> dict[str, Any]:
    df = tools.get_ngo_df()
    frame, meta = tools.ngo.find_ngo_with_meta(df, disability=disability, location=location, k=k)
    items = [
        NgoItem(
            name=str(row.get("name") or ""),
            disability_focus=str(row.get("disability_focus") or ""),
            location=str(row.get("location") or ""),
            phone=str(row.get("phone") or ""),
            email=str(row.get("email") or ""),
            website=str(row.get("website") or ""),
            description=str(row.get("description") or ""),
            is_helpline=(i < tools.ngo.N_HELPLINES),
        ).model_dump()
        for i, row in enumerate(frame.to_dict("records"))
    ]
    return {
        "helpline": tools.HELPLINE_INFO,
        "count": len(items),
        "meta": meta,
        "ngos": items,
    }


@app.post("/chat", response_model=ChatResponse)
async def chat_endpoint(
    request: Request,
    message: str | None = Form(default=None),
    thread_id: str | None = Form(default=None),
    use_llm: bool | None = Form(default=None),
    plain_language: bool | None = Form(default=None),
    use_faiss: bool | None = Form(default=None),
    language: str | None = Form(default=None),
    user_name: str | None = Form(default=None),
    file: UploadFile | None = File(default=None),
) -> ChatResponse:
    ctype = (request.headers.get("content-type") or "").lower()
    attachments: list[dict[str, Any]] = []

    if "application/json" in ctype:
        body = await request.json()
        msg_text = str(body.get("message") or "")
        tid = str(body.get("thread_id") or "default")
        llm_flag = bool(body.get("use_llm", True))
        plain_flag = bool(body.get("plain_language", True))
        faiss_flag = bool(body.get("use_faiss", True))
        lang_code = str(body.get("language") or "en")
        uname = body.get("user_name")
        uname_str = str(uname) if uname is not None else ""
    else:
        msg_text = message or ""
        tid = thread_id or "default"
        llm_flag = True if use_llm is None else bool(use_llm)
        plain_flag = True if plain_language is None else bool(plain_language)
        faiss_flag = True if use_faiss is None else bool(use_faiss)
        lang_code = (language or "en").strip()
        uname_str = (user_name or "").strip()
        if file is not None and file.filename:
            raw = await file.read()
            if len(raw) > multimodal.MAX_UPLOAD_BYTES:
                raise HTTPException(status_code=413, detail="Uploaded file exceeds 10 MB limit.")
            attachments.append(
                {
                    "filename": file.filename,
                    "content_type": file.content_type or "",
                    "bytes": raw,
                }
            )

    if not msg_text.strip() and not attachments:
        raise HTTPException(status_code=400, detail="Please provide a message or attach a file.")

    # Auto-fallback cleanly to offline excerpts if API key is missing
    if llm_flag and not llm_mod.is_deepseek_configured():
        llm_flag = False

    result = graph_mod.run_turn(
        _compiled_graph,
        message=msg_text,
        thread_id=tid,
        attachments=attachments,
        use_llm=llm_flag,
        plain_language=plain_flag,
        use_faiss=faiss_flag,
        language=lang_code,
        user_name=uname_str,
    )
    return ChatResponse(**result)


@app.post("/reset/{thread_id}")
def reset_thread(thread_id: str) -> dict[str, str]:
    try:
        _checkpointer.delete_thread(thread_id)
    except Exception:
        # Fallback for older MemorySaver versions
        if hasattr(_checkpointer, "storage"):
            _checkpointer.storage.pop(thread_id, None)
    return {"status": "ok", "thread_id": thread_id}
