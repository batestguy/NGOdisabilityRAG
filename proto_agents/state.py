"""State and API schemas for the DRLCA multi-agent multimodal prototype."""
from __future__ import annotations

from typing import Annotated, Any
from typing_extensions import TypedDict

from langgraph.graph.message import add_messages
from pydantic import BaseModel, Field


class AgentState(TypedDict, total=False):
    """Shared LangGraph state across Intake -> Supervisor -> Legal / NGO -> Verifier."""

    messages: Annotated[list[Any], add_messages]
    thread_id: str
    user_text: str
    attachments: list[dict[str, Any]]
    extracted_media_text: str
    image_data_urls: list[str]
    attachment_summaries: list[str]

    use_llm: bool
    plain_language: bool
    use_faiss: bool
    language: str
    user_name: str

    route_decision: str  # "legal" | "ngo" | "both" | "greeting" | "clarify"
    route_reason: str
    supervisor_keywords: str
    retrieval_query: str

    # History of user texts for chat.contextualise() / chat.merge_help_slots()
    user_history: list[str]
    help_slots: dict[str, str]

    legal_hits: list[dict[str, Any]]
    status_notes: list[str]
    ngo_records: list[dict[str, Any]]
    ngo_meta: dict[str, Any]

    # Separate 6th agent: unverified recent Nigeria/Africa disability case news context
    needs_case_news: bool
    case_news_ran: bool
    case_news_items: list[dict[str, Any]]
    case_news_summary: str | None
    case_news_notice: str | None

    draft_answer: str | None
    cite_check: list[dict[str, Any]]
    cite_feedback: str
    verifier_retries: int
    verified_answer: str | None
    refused: bool
    cite_warning: str | None
    translation_notice: str | None

    agent_trace: list[dict[str, Any]]
    usage: dict[str, int]
    error: str | None


class ExcerptItem(BaseModel):
    tag: str
    doc_id: str
    ref: str
    text: str
    score: float
    retrieval_source: str = "lexical"


class NgoItem(BaseModel):
    name: str
    disability_focus: str = ""
    location: str = ""
    phone: str = ""
    email: str = ""
    website: str = ""
    description: str = ""
    is_helpline: bool = False


class CitationCheckItem(BaseModel):
    tag: str
    number_ok: bool


class AgentTraceItem(BaseModel):
    agent: str
    status: str
    detail: str


class CaseNewsItem(BaseModel):
    index: int
    title: str
    source: str = ""
    published: str = ""
    url: str = ""
    trusted: bool = False


class ChatRequest(BaseModel):
    message: str = Field(..., min_length=0)
    thread_id: str = "default"
    use_llm: bool = True
    plain_language: bool = True
    use_faiss: bool = True
    language: str = "en"
    user_name: str | None = None


class ChatResponse(BaseModel):
    thread_id: str
    route: str
    route_reason: str
    language: str = "en"
    translation_notice: str | None = None
    helpline: dict[str, str]
    legal_notice: str
    answer: str | None = None
    refused: bool = False
    cite_warning: str | None = None
    cite_check: list[CitationCheckItem] = Field(default_factory=list)
    excerpts: list[ExcerptItem] = Field(default_factory=list)
    status_notes: list[str] = Field(default_factory=list)
    ngos: list[NgoItem] = Field(default_factory=list)
    case_news_summary: str | None = None
    case_news_notice: str | None = None
    case_news_items: list[CaseNewsItem] = Field(default_factory=list)
    attachment_summaries: list[str] = Field(default_factory=list)
    extracted_media_text: str = ""
    agent_trace: list[AgentTraceItem] = Field(default_factory=list)
    usage: dict[str, int] = Field(default_factory=dict)
    model_used: str | None = None
    error: str | None = None


class HealthResponse(BaseModel):
    status: str
    corpus_version: str
    corpus_chunks: int
    faiss_ready: bool
    faiss_chunks: int
    ngo_count: int
    helpline: str
    deepseek_configured: bool
    model: str
