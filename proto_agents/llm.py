"""DeepSeek LLM factory (OpenAI-compatible endpoint via langchain-openai)."""
from __future__ import annotations

import os
from typing import Any

from langchain_openai import ChatOpenAI

DEFAULT_DEEPSEEK_MODEL = "deepseek-flash"
DEFAULT_DEEPSEEK_BASE_URL = "https://api.deepseek.com/v1"


def get_deepseek_model_name(model: str | None = None) -> str:
    return model or os.getenv("DEEPSEEK_MODEL", DEFAULT_DEEPSEEK_MODEL)


def is_deepseek_configured() -> bool:
    return bool(os.getenv("DEEPSEEK_API_KEY", "").strip())


def get_deepseek_model(model: str | None = None, temperature: float = 0.0) -> ChatOpenAI:
    """Create a DeepSeek ChatOpenAI client.

    Uses `deepseek-flash` (DeepSeek-V4.1-Flash) by default, which supports
    both text and image inputs (`input_modalities: ["text", "image"]`).
    """
    api_key = os.getenv("DEEPSEEK_API_KEY", "").strip()
    if not api_key:
        raise RuntimeError(
            "DEEPSEEK_API_KEY is not set in the environment. "
            "Set it or run with use_llm=False for offline mode."
        )
    return ChatOpenAI(
        model=get_deepseek_model_name(model),
        base_url=os.getenv("DEEPSEEK_BASE_URL", DEFAULT_DEEPSEEK_BASE_URL),
        api_key=api_key,
        temperature=temperature,
        timeout=45.0,
        max_retries=1,
    )


def extract_usage(msg: Any) -> dict[str, int]:
    """Extract normalized token counts from a LangChain AIMessage (safe fallback)."""
    in_tok = 0
    out_tok = 0
    meta = getattr(msg, "usage_metadata", None)
    if isinstance(meta, dict):
        in_tok = int(meta.get("input_tokens") or 0)
        out_tok = int(meta.get("output_tokens") or 0)
    else:
        rm = getattr(msg, "response_metadata", None) or {}
        tu = rm.get("token_usage") or rm.get("usage") or {}
        if isinstance(tu, dict):
            in_tok = int(tu.get("prompt_tokens") or tu.get("input_tokens") or 0)
            out_tok = int(tu.get("completion_tokens") or tu.get("output_tokens") or 0)
    return {"input_tokens": in_tok, "output_tokens": out_tok, "calls": 1}


def merge_usage(a: dict[str, int] | None, b: dict[str, int] | None) -> dict[str, int]:
    a = a or {}
    b = b or {}
    return {
        "input_tokens": int(a.get("input_tokens", 0)) + int(b.get("input_tokens", 0)),
        "output_tokens": int(a.get("output_tokens", 0)) + int(b.get("output_tokens", 0)),
        "calls": int(a.get("calls", 0)) + int(b.get("calls", 0)),
    }
