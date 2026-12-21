"""5-Node LangGraph Multi-Agent Multimodal Workflow for DRLCA.

Graph topology:
  START -> intake -> supervisor
    - "legal"    -> legal_agent -> verifier
    - "ngo"      -> ngo_agent   -> verifier
    - "both"     -> legal_agent -> ngo_agent -> verifier
    - "greeting" -> verifier
    - "clarify"  -> verifier
  verifier:
    - "retry_legal" (invalid citation tag, retries < 1, use_llm=True) -> legal_agent
    - "done" -> END
"""
from __future__ import annotations

import json
import re
from typing import Any, Callable

from langchain_core.messages import AIMessage, HumanMessage, SystemMessage
from langgraph.checkpoint.memory import MemorySaver
from langgraph.graph import END, START, StateGraph

from proto_agents import llm as llm_mod
from proto_agents import multimodal, tools
from proto_agents.state import AgentState

LEGAL_SYSTEM_PROMPT = f"""You are DRLCA's Legal Rights Agent for Nigerian disability rights.
You answer strictly from the retrieved official Nigerian legal excerpts provided in THIS turn.

Rules (no exceptions):
1. Every factual legal claim MUST end with its EXACT verbatim citation tag from the excerpt header:
   [Act cl. N], [Constitution s. N], [Factsheet Section N], [Regs reg. N], [Regs general], or [Factsheet general].
2. Copy clause/section/regulation numbers VERBATIM from the excerpt headers. Never invent, renumber, or merge tags.
3. Act clause N, Constitution section N, Factsheet Section N, and Regs reg. N are DIFFERENT numbering schemes. Never mix them up.
4. If the retrieved excerpts do NOT contain enough information to answer the user's question, reply with EXACTLY this sentence and nothing else:
   "{tools.rag.NO_ANSWER_SENTENCE}"
5. Do NOT use outside legal knowledge. No citation -> no claim.
6. If the user uploaded an image or document, clearly separate two short parts:
   - "What your photo/document shows:" (describe only what is visible/extracted; never claim it is legally verified)
   - "What Nigerian law says:" (every claim cited verbatim to the retrieved excerpts)
7. Remember: general legal information only, not legal advice. Mention DRAC Toll-Free 08000-3000-100 only if relevant as a helpline — never invent other phone numbers."""

PLAIN_INSTRUCTION = (
    "\nWrite in plain, simple, accessible English: short sentences, everyday words, one idea per sentence. "
    "Same facts, same verbatim citations."
)

SUPERVISOR_PROMPT = """You are the Supervisor/Triage Agent for a Nigerian disability-rights assistant.
Decide which specialist agent(s) should handle this turn and extract short English search keywords for Nigerian disability law.

Return ONLY valid JSON with these exact keys:
{"route": "legal" | "ngo" | "both" | "clarify", "search_keywords": "3 to 10 relevant legal keywords"}

Guidance:
- "legal": rights, discrimination, penalties, workplace hiring/firing, ramps/accessibility, education, healthcare, photos of signs/notices/letters asking if something is allowed.
- "ngo": finding help, organisations, support centres, phone numbers, helplines near a city/state.
- "both": user asks about rights/law AND wants help/organisations/contacts.
- "clarify": completely unrelated or empty/unclear request with no disability-rights or help intent.
Do not explain. Output JSON only."""


def _trace(state: AgentState, agent: str, status: str, detail: str) -> list[dict[str, Any]]:
    items = list(state.get("agent_trace") or [])
    items.append({"agent": agent, "status": status, "detail": detail})
    return items


def _parse_supervisor_json(text: str) -> dict[str, str]:
    raw = (text or "").strip()
    m = re.search(r"\{.*\}", raw, re.DOTALL)
    if not m:
        return {}
    try:
        obj = json.loads(m.group(0))
        route = str(obj.get("route") or "").lower().strip()
        if route not in {"legal", "ngo", "both", "clarify"}:
            return {}
        return {
            "route": route,
            "search_keywords": str(obj.get("search_keywords") or "").strip()[:160],
        }
    except Exception:
        return {}


def build_graph(
    llm_factory: Callable[[], Any] | None = None,
    checkpointer: Any | None = None,
):
    """Compile and return the DRLCA multi-agent LangGraph app."""
    get_model = llm_factory or llm_mod.get_deepseek_model

    def intake_node(state: AgentState) -> dict[str, Any]:
        attachments = state.get("attachments") or []
        extracted_parts: list[str] = []
        image_urls: list[str] = []
        summaries: list[str] = []
        errors: list[str] = []

        for att in attachments:
            try:
                if att.get("processed"):
                    proc = att
                else:
                    proc = multimodal.process_attachment(
                        filename=str(att.get("filename") or "upload"),
                        content_type=str(att.get("content_type") or ""),
                        raw_bytes=att["bytes"],
                    )
                if proc.get("summary"):
                    summaries.append(proc["summary"])
                if proc.get("image_data_url"):
                    image_urls.append(proc["image_data_url"])
                if proc.get("extracted_text"):
                    extracted_parts.append(proc["extracted_text"])
            except Exception as e:
                errors.append(str(e))

        joined_text = "\n\n".join(extracted_parts).strip()
        detail = (
            f"{len(summaries)} attachment(s) processed; {len(image_urls)} image(s); {len(joined_text)} text chars"
            if summaries
            else "text-only turn"
        )
        if errors:
            detail += f"; errors: {'; '.join(errors)}"

        return {
            "extracted_media_text": joined_text,
            "image_data_urls": image_urls,
            "attachment_summaries": summaries,
            "agent_trace": _trace(state, "Intake & Multimodal", "ok" if not errors else "warn", detail),
            "error": "; ".join(errors) if errors else None,
        }

    def supervisor_node(state: AgentState) -> dict[str, Any]:
        user_text = (state.get("user_text") or "").strip()
        extracted = (state.get("extracted_media_text") or "").strip()
        image_urls = state.get("image_data_urls") or []
        use_llm = bool(state.get("use_llm", True))
        usage = dict(state.get("usage") or {})

        combined_for_router = f"{user_text}\n{extracted[:500]}".strip()

        if not image_urls and not extracted and tools.router.is_greeting(user_text):
            return {
                "route_decision": "greeting",
                "route_reason": "greeting detected offline",
                "supervisor_keywords": "",
                "agent_trace": _trace(state, "Supervisor", "ok", "greeting -> direct welcome"),
            }

        # Check audited keyword router first
        kw_res = tools.router.route_question(combined_for_router)
        primary = kw_res["primary"]
        secondary = kw_res.get("secondary")
        if primary in ("legal", "help") and secondary:
            kw_route = "both"
        elif primary == "help":
            kw_route = "ngo"
        elif primary == "legal":
            kw_route = "legal"
        else:
            kw_route = "clarify"

        route_reason = f"keyword router -> {kw_route} (scores={kw_res.get('scores')})"
        sup_kw = ""

        # Refine with DeepSeek multimodal Supervisor when input is ambiguous OR has attachments
        needs_llm_triage = use_llm and (kw_route == "clarify" or bool(image_urls) or bool(extracted))
        if needs_llm_triage:
            try:
                model = get_model()
                content: list[dict[str, Any]] = [
                    {
                        "type": "text",
                        "text": (
                            f"User message: {user_text or '(no text — see attachment)'}\n"
                            + (f"Extracted attachment text (preview): {extracted[:1000]}\n" if extracted else "")
                            + f"Keyword router hint: {kw_route}"
                        ),
                    }
                ]
                for url in image_urls[:2]:
                    content.append({"type": "image_url", "image_url": {"url": url}})
                resp = model.invoke([SystemMessage(content=SUPERVISOR_PROMPT), HumanMessage(content=content)])
                usage = llm_mod.merge_usage(usage, llm_mod.extract_usage(resp))
                parsed = _parse_supervisor_json(str(resp.content or ""))
                if parsed:
                    kw_route = parsed["route"]
                    sup_kw = parsed["search_keywords"]
                    route_reason = f"DeepSeek supervisor -> {kw_route}"
            except Exception as e:
                route_reason += f" (LLM supervisor fallback: {type(e).__name__})"

        # Multi-turn short legal follow-up check (e.g., "What penalty for that?")
        prior_hist = state.get("user_history") or []
        if kw_route == "clarify" and prior_hist and not image_urls:
            hist_objs = [{"question": t} for t in prior_hist]
            _, cmeta = tools.chat.contextualise(hist_objs, user_text)
            if cmeta.get("carried"):
                # Carry prior legal context into legal retrieval
                kw_route = "legal"
                route_reason = f"follow-up carried from history ({cmeta.get('reason')})"

        return {
            "route_decision": kw_route,
            "route_reason": route_reason,
            "supervisor_keywords": sup_kw,
            "usage": usage,
            "agent_trace": _trace(state, "Supervisor", "ok", f"{route_reason}" + (f" | kw: {sup_kw}" if sup_kw else "")),
        }

    def legal_agent_node(state: AgentState) -> dict[str, Any]:
        user_text = (state.get("user_text") or "").strip()
        extracted = (state.get("extracted_media_text") or "").strip()
        image_urls = state.get("image_data_urls") or []
        use_llm = bool(state.get("use_llm", True))
        plain = bool(state.get("plain_language", True))
        use_faiss = bool(state.get("use_faiss", True))
        retries = int(state.get("verifier_retries") or 0)
        cite_feedback = (state.get("cite_feedback") or "").strip()
        usage = dict(state.get("usage") or {})

        # Retrieve only on first pass; reuse retrieved hits during citation-repair retry
        hits = state.get("legal_hits") if retries > 0 and state.get("legal_hits") else None
        status_notes = list(state.get("status_notes") or [])
        retrieval_query = state.get("retrieval_query") or user_text

        if hits is None:
            ret = tools.hybrid_legal_retrieve(
                question=user_text or "disability rights accessibility",
                user_history=state.get("user_history") or [],
                media_text=extracted,
                supervisor_keywords=state.get("supervisor_keywords") or "",
                use_faiss=use_faiss,
            )
            hits = ret["hits"]
            status_notes = ret["status_notes"]
            retrieval_query = ret["retrieval_query"]
            if ret["refused"] or not hits:
                return {
                    "retrieval_query": retrieval_query,
                    "legal_hits": [],
                    "status_notes": [],
                    "draft_answer": tools.rag.REFUSAL_MESSAGE,
                    "refused": True,
                    "agent_trace": _trace(
                        state,
                        "Legal Agent",
                        "refused",
                        f"Layer 1 refusal: no excerpt cleared overlap/semantic floor (lex={ret['lex_count']}, faiss={ret['faiss_count']})",
                    ),
                }

        # Offline mode: return excerpts verbatim with answer=None (never faked)
        if not use_llm:
            return {
                "retrieval_query": retrieval_query,
                "legal_hits": hits,
                "status_notes": status_notes,
                "draft_answer": None,
                "refused": False,
                "agent_trace": _trace(
                    state,
                    "Legal Agent",
                    "offline",
                    f"retrieved {len(hits)} excerpt(s) offline (use_llm=False)",
                ),
            }

        # Build multimodal grounded prompt
        system_txt = LEGAL_SYSTEM_PROMPT + (PLAIN_INSTRUCTION if plain else "")
        excerpts_block = "\n\n".join(
            f"{h['tag']} (source={h['retrieval_source']}, score={h['score']:.3f}):\n{h['text']}"
            for h in hits
        )
        notes_block = ("\n\nSource status notes:\n" + "\n".join(status_notes)) if status_notes else ""
        prior_hist = state.get("user_history") or []
        hist_block = ""
        if prior_hist:
            hist_lines = [f"- Earlier user question: {q}" for q in prior_hist[-4:]]
            hist_block = "\n\nEarlier conversation (context ONLY — NOT citable evidence):\n" + "\n".join(hist_lines)
        media_block = ""
        if extracted:
            media_block = f"\n\nExtracted text from user's uploaded attachment (for understanding only — NOT law):\n{extracted[:3000]}"
        retry_block = ""
        if cite_feedback:
            retry_block = (
                f"\n\nCORRECTION REQUIRED FROM CITATION VERIFIER:\n{cite_feedback}\n"
                "Rewrite your answer using ONLY exact citation tags that appear verbatim in the excerpt headers above."
            )

        user_prompt = (
            f"Retrieved official Nigerian legal excerpts (cite VERBATIM):\n\n{excerpts_block}"
            f"{notes_block}{hist_block}{media_block}{retry_block}\n\n"
            f"User question: {user_text or 'Please explain whether what is shown in the uploaded attachment complies with Nigerian disability law.'}\n"
            "Answer (every legal claim must end with its verbatim citation tag, or reply with the exact no-answer sentence):"
        )

        content: list[dict[str, Any]] = [{"type": "text", "text": user_prompt}]
        for url in image_urls[:2]:
            content.append({"type": "image_url", "image_url": {"url": url}})

        try:
            model = get_model()
            resp = model.invoke([SystemMessage(content=system_txt), HumanMessage(content=content)])
            usage = llm_mod.merge_usage(usage, llm_mod.extract_usage(resp))
            draft = str(resp.content or "").strip()
            status_lbl = "retry_ok" if retries > 0 else "ok"
            detail = f"synthesised answer from {len(hits)} excerpt(s)" + (f" + {len(image_urls)} image(s)" if image_urls else "")
            if retries > 0:
                detail = f"retry #{retries}: " + detail
            return {
                "retrieval_query": retrieval_query,
                "legal_hits": hits,
                "status_notes": status_notes,
                "draft_answer": draft,
                "refused": False,
                "usage": usage,
                "agent_trace": _trace(state, "Legal Agent", status_lbl, detail),
            }
        except Exception as e:
            return {
                "retrieval_query": retrieval_query,
                "legal_hits": hits,
                "status_notes": status_notes,
                "draft_answer": None,
                "refused": False,
                "error": f"{type(e).__name__}: {e}",
                "usage": usage,
                "agent_trace": _trace(state, "Legal Agent", "error", f"LLM unavailable ({type(e).__name__}); excerpts preserved"),
            }

    def ngo_agent_node(state: AgentState) -> dict[str, Any]:
        user_text = (state.get("user_text") or "").strip()
        prior_hist = state.get("user_history") or []
        res = tools.lookup_verified_ngos(user_text, user_history=prior_hist, k=5)
        recs = res["records"]
        slots = res["slots"]
        n_orgs = max(0, len(recs) - 1)
        return {
            "ngo_records": recs,
            "ngo_meta": res["meta"],
            "help_slots": slots,
            "agent_trace": _trace(
                state,
                "NGO & Helpline Agent",
                "ok",
                f"DRAC Toll-Free first + {n_orgs} verified org(s) (slots={slots})",
            ),
        }

    def verifier_node(state: AgentState) -> dict[str, Any]:
        route = state.get("route_decision") or "clarify"
        hits = state.get("legal_hits") or []
        draft = state.get("draft_answer")
        use_llm = bool(state.get("use_llm", True))
        retries = int(state.get("verifier_retries") or 0)
        ngo_records = list(state.get("ngo_records") or [])

        # Guarantee DRAC helpline is always attached even on non-NGO routes
        if not ngo_records:
            ngo_records = [
                {
                    "name": tools.HELPLINE_INFO["name"],
                    "disability_focus": "national helpline",
                    "location": "Nigeria (national)",
                    "phone": tools.HELPLINE_INFO["phone"],
                    "email": "",
                    "website": "",
                    "description": "National disability helpline -- always listed first.",
                    "is_helpline": True,
                }
            ]

        if route == "greeting":
            return {
                "ngo_records": ngo_records,
                "verified_answer": (
                    "Hello! I can help you check Nigerian disability-rights law "
                    "(Disability Act 2018, 1999 Constitution, Accessibility Regulations 2023) "
                    "or find verified disability support organisations across Nigeria. "
                    "You can type, speak, or attach a photo or PDF."
                ),
                "refused": False,
                "cite_check": [],
                "cite_warning": None,
                "cite_feedback": "",
                "agent_trace": _trace(state, "Safety & Citation Verifier", "ok", "greeting verified"),
            }

        if route == "clarify":
            return {
                "ngo_records": ngo_records,
                "verified_answer": tools.router.CLARIFY_QUESTION,
                "refused": False,
                "cite_check": [],
                "cite_warning": None,
                "cite_feedback": "",
                "agent_trace": _trace(state, "Safety & Citation Verifier", "ok", "clarification prompt issued"),
            }

        if route == "ngo":
            n_orgs = max(0, len(ngo_records) - 1)
            return {
                "ngo_records": ngo_records,
                "verified_answer": (
                    f"National helpline DRAC Toll-Free ({tools.ngo.DRAC_TOLLFREE}) is listed first, "
                    f"followed by {n_orgs} verified Nigerian organisation(s) matching your request."
                ),
                "refused": False,
                "cite_check": [],
                "cite_warning": None,
                "cite_feedback": "",
                "agent_trace": _trace(state, "Safety & Citation Verifier", "ok", "helpline-first order confirmed"),
            }

        # Legal / Both route checks
        if state.get("refused"):
            return {
                "ngo_records": ngo_records,
                "verified_answer": tools.rag.REFUSAL_MESSAGE,
                "refused": True,
                "cite_check": [],
                "cite_warning": None,
                "cite_feedback": "",
                "agent_trace": _trace(state, "Safety & Citation Verifier", "refused", "Layer 1 refusal preserved"),
            }

        if draft is None:
            return {
                "ngo_records": ngo_records,
                "verified_answer": None,
                "refused": False,
                "cite_check": [],
                "cite_warning": None,
                "cite_feedback": "",
                "agent_trace": _trace(
                    state,
                    "Safety & Citation Verifier",
                    "offline",
                    "excerpts shown verbatim without AI prose",
                ),
            }

        # Layer 2 semantic refusal
        if tools.rag.NO_ANSWER_SENTENCE in draft:
            return {
                "ngo_records": ngo_records,
                "verified_answer": tools.rag.REFUSAL_MESSAGE,
                "refused": True,
                "cite_check": [],
                "cite_warning": None,
                "cite_feedback": "",
                "agent_trace": _trace(
                    state,
                    "Safety & Citation Verifier",
                    "refused",
                    "Layer 2 semantic refusal (NO_ANSWER_SENTENCE)",
                ),
            }

        checks = tools.verify_answer_citations(draft, hits)
        bad_tags = [c["tag"] for c in checks if not c["number_ok"]]
        missing_all = len(checks) == 0 and len(hits) > 0

        if bad_tags or missing_all:
            if retries < 1 and use_llm:
                fb = (
                    f"These citation tags do NOT match any retrieved excerpt: {bad_tags}."
                    if bad_tags
                    else "Your draft made legal claims with NO valid citation tag."
                )
                return {
                    "ngo_records": ngo_records,
                    "cite_check": checks,
                    "cite_feedback": fb,
                    "verifier_retries": retries + 1,
                    "agent_trace": _trace(
                        state,
                        "Safety & Citation Verifier",
                        "retry",
                        f"triggered 1 repair pass: {fb}",
                    ),
                }
            # Fail closed: never show unverified AI legal prose
            warning = (
                "AI wording was hidden because a legal reference could not be verified "
                "against the retrieved law text. Please read the verified excerpts below."
            )
            return {
                "ngo_records": ngo_records,
                "verified_answer": None,
                "refused": False,
                "cite_check": checks,
                "cite_warning": warning,
                "cite_feedback": "",
                "agent_trace": _trace(
                    state,
                    "Safety & Citation Verifier",
                    "blocked",
                    f"fail-closed after {retries} retry(ies); bad={bad_tags}, missing={missing_all}",
                ),
            }

        return {
            "ngo_records": ngo_records,
            "verified_answer": draft,
            "refused": False,
            "cite_check": checks,
            "cite_warning": None,
            "cite_feedback": "",
            "agent_trace": _trace(
                state,
                "Safety & Citation Verifier",
                "pass",
                f"all {len(checks)} citation tag(s) verified against retrieved law",
            ),
        }

    def route_after_supervisor(state: AgentState) -> str:
        r = state.get("route_decision") or "clarify"
        if r == "legal":
            return "legal_agent"
        if r == "ngo":
            return "ngo_agent"
        if r == "both":
            return "legal_agent"
        return "verifier"

    def route_after_legal(state: AgentState) -> str:
        if (state.get("route_decision") == "both") and not (state.get("ngo_records")):
            return "ngo_agent"
        return "verifier"

    def route_after_verifier(state: AgentState) -> str:
        if (state.get("cite_feedback") or "").strip():
            return "legal_agent"
        return END

    graph = StateGraph(AgentState)
    graph.add_node("intake", intake_node)
    graph.add_node("supervisor", supervisor_node)
    graph.add_node("legal_agent", legal_agent_node)
    graph.add_node("ngo_agent", ngo_agent_node)
    graph.add_node("verifier", verifier_node)

    graph.add_edge(START, "intake")
    graph.add_edge("intake", "supervisor")
    graph.add_conditional_edges(
        "supervisor",
        route_after_supervisor,
        {
            "legal_agent": "legal_agent",
            "ngo_agent": "ngo_agent",
            "verifier": "verifier",
        },
    )
    graph.add_conditional_edges(
        "legal_agent",
        route_after_legal,
        {"ngo_agent": "ngo_agent", "verifier": "verifier"},
    )
    graph.add_edge("ngo_agent", "verifier")
    graph.add_conditional_edges(
        "verifier",
        route_after_verifier,
        {"legal_agent": "legal_agent", END: END},
    )

    return graph.compile(checkpointer=checkpointer or MemorySaver())


def run_turn(
    app_graph,
    message: str,
    thread_id: str = "default",
    attachments: list[dict[str, Any]] | None = None,
    use_llm: bool = True,
    plain_language: bool = True,
    use_faiss: bool = True,
) -> dict[str, Any]:
    """Invoke the compiled LangGraph workflow and normalize output for the API."""
    config = {"configurable": {"thread_id": thread_id}}

    # Pull prior user messages from checkpoint for chat.contextualise() / slot memory
    prior_history: list[str] = []
    try:
        snap = app_graph.get_state(config)
        if snap and snap.values:
            prior_history = list(snap.values.get("user_history") or [])
    except Exception:
        prior_history = []

    new_history = prior_history + ([message.strip()] if (message or "").strip() else [])

    initial: AgentState = {
        "messages": [HumanMessage(content=message or "(attachment uploaded)")],
        "thread_id": thread_id,
        "user_text": message or "",
        "attachments": attachments or [],
        "extracted_media_text": "",
        "image_data_urls": [],
        "attachment_summaries": [],
        "use_llm": use_llm,
        "plain_language": plain_language,
        "use_faiss": use_faiss,
        "user_history": prior_history,  # prior turns only; current turn is passed as user_text
        "help_slots": {},
        "legal_hits": [],
        "status_notes": [],
        "ngo_records": [],
        "ngo_meta": {},
        "draft_answer": None,
        "cite_check": [],
        "cite_feedback": "",
        "verifier_retries": 0,
        "verified_answer": None,
        "refused": False,
        "cite_warning": None,
        "agent_trace": [],
        "usage": {"input_tokens": 0, "output_tokens": 0, "calls": 0},
        "error": None,
    }

    final = app_graph.invoke(initial, config=config)

    # Persist updated user_history in checkpoint for the next follow-up turn
    try:
        app_graph.update_state(config, {"user_history": new_history[-10:]})
    except Exception:
        pass

    usage = final.get("usage") or {}
    model_used = llm_mod.get_deepseek_model_name() if (use_llm and usage.get("calls", 0) > 0) else None

    return {
        "thread_id": thread_id,
        "route": final.get("route_decision") or "clarify",
        "route_reason": final.get("route_reason") or "",
        "helpline": dict(tools.HELPLINE_INFO),
        "legal_notice": tools.LEGAL_INFO_NOTICE,
        "answer": final.get("verified_answer"),
        "refused": bool(final.get("refused")),
        "cite_warning": final.get("cite_warning"),
        "cite_check": final.get("cite_check") or [],
        "excerpts": final.get("legal_hits") or [],
        "status_notes": final.get("status_notes") or [],
        "ngos": final.get("ngo_records") or [],
        "attachment_summaries": final.get("attachment_summaries") or [],
        "extracted_media_text": final.get("extracted_media_text") or "",
        "agent_trace": final.get("agent_trace") or [],
        "usage": usage,
        "model_used": model_used,
        "error": final.get("error"),
    }
