"""Separate 6th Agent: Recent Disability-Rights Court Cases & News (Nigeria & Africa).

Design invariants:
  - $0/month: uses public Google News RSS (en-NG) via already-installed httpx + stdlib XML.
  - Strictly SEPARATE from statutory legal answers: never merged into legal_hits or draft_answer.
  - Every item passes a hard relevance filter (disability stem AND Nigeria/Africa marker).
  - Mechanically verified [Web N] citations; fails closed to None summary (keeping clickable links).
"""
from __future__ import annotations

import re
import urllib.parse
import xml.etree.ElementTree as ET
from typing import Any

import httpx

CASE_NEWS_NOTICE = (
    "Live web news context (unverified — for awareness only, not official Nigerian law)."
)

TRUSTED_SOURCE_HINTS: tuple[str, ...] = (
    "premium times",
    "punch",
    "vanguard",
    "guardian",
    "channels",
    "arise",
    "thecable",
    "daily trust",
    "icir",
    "businessday",
    "leadership",
    "nigerialii",
    "africanlii",
    "groundup",
    "bbc",
    "reuters",
    "al jazeera",
    "ap news",
    "human rights watch",
    "amnesty",
    "ohchr",
    "united nations",
    "legal 500",
    "allafrica",
    "thisday",
    "the nation",
    "sahara reporters",
    "drac",
    "ncpwd",
)

_TRIGGER_RE = re.compile(
    r"\b("
    r"recent|latest|news|update|updates|court\s+case|cases|ruling|rulings|"
    r"judgment|judgement|precedent|played\s+out|play\s+out|enforc\w+|"
    r"convict\w+|prosecut\w+|africa|kenya|south\s+africa|ghana|ecowas|"
    r"uganda|tanzania|2024|2025|2026"
    r")\b",
    re.IGNORECASE,
)

_DISABILITY_STEMS: tuple[str, ...] = (
    "disabilit",
    "blind",
    "deaf",
    "wheelchair",
    "accessib",
    "albin",
    "autis",
    "impair",
    "ncpwd",
    "inclusive",
    "sign language",
    "cerebral palsy",
)

_AFRICA_MARKERS: tuple[str, ...] = (
    "nigeria",
    "africa",
    "lagos",
    "abuja",
    "kano",
    "imo",
    "ogun",
    "rivers",
    "kaduna",
    "enugu",
    "oyo",
    "ibadan",
    "anambra",
    "delta",
    "edo",
    "benue",
    "kenya",
    "south africa",
    "ghana",
    "uganda",
    "tanzania",
    "ecowas",
    "blind sa",
    "sa ",
)

_STOP_TOPIC = frozenset({
    "about", "after", "again", "against", "anyone", "are", "been", "between",
    "cases", "case", "court", "did", "does", "from", "have", "here", "how",
    "into", "latest", "law", "laws", "legal", "more", "news", "nigeria",
    "nigerian", "africa", "african", "played", "play", "recent", "rights",
    "ruling", "rulings", "said", "some", "that", "their", "them", "there",
    "these", "they", "this", "those", "update", "updates", "what", "when",
    "where", "which", "with", "would", "your", "disability", "disabilities",
})

_WEB_TAG_RE = re.compile(r"\[Web\s+(\d+)\]")


def should_search_case_news(text: str) -> bool:
    """Trigger live news search ONLY when the user asks for recent cases/rulings/news/Africa updates."""
    return bool(_TRIGGER_RE.search(text or ""))


def _extract_topic_words(query: str, max_words: int = 4) -> list[str]:
    words = re.findall(r"[A-Za-z]{3,}", (query or "").lower())
    out: list[str] = []
    seen: set[str] = set()
    for w in words:
        if w in _STOP_TOPIC or w in seen:
            continue
        seen.add(w)
        out.append(w)
        if len(out) >= max_words:
            break
    return out


def _is_relevant_item(title: str, source: str) -> bool:
    hay = f"{title} {source}".lower()
    has_disab = any(stem in hay for stem in _DISABILITY_STEMS)
    has_geo = any(marker in hay for marker in _AFRICA_MARKERS)
    return has_disab and has_geo


def _is_trusted(source: str) -> bool:
    low = (source or "").lower()
    return any(hint in low for hint in TRUSTED_SOURCE_HINTS)


def fetch_africa_disability_case_news(
    query: str,
    max_items: int = 5,
    timeout: float = 8.0,
) -> list[dict[str, Any]]:
    """Fetch recent Nigeria/Africa disability-rights court/case/enforcement news via Google News RSS."""
    topics = _extract_topic_words(query, max_words=4)
    topic_part = (" ".join(topics) + " ") if topics else ""
    rss_query = f"{topic_part}disability rights (Nigeria OR Africa) (court OR case OR law OR enforcement)"
    encoded = urllib.parse.quote_plus(rss_query)
    url = f"https://news.google.com/rss/search?q={encoded}&hl=en-NG&gl=NG&ceid=NG:en"

    try:
        resp = httpx.get(url, timeout=timeout, follow_redirects=True)
        if resp.status_code != 200 or not resp.text:
            return []
        root = ET.fromstring(resp.text)
    except Exception:
        return []

    raw_items: list[dict[str, Any]] = []
    seen_titles: set[str] = set()
    for item in root.findall("./channel/item"):
        title = (item.findtext("title") or "").strip()
        link = (item.findtext("link") or "").strip()
        pub_date = (item.findtext("pubDate") or "").strip()
        source_el = item.find("source")
        source = (source_el.text if source_el is not None and source_el.text else "").strip()

        if not title or not link:
            continue
        if not _is_relevant_item(title, source):
            continue
        norm_title = re.sub(r"\W+", " ", title.lower()).strip()
        if norm_title in seen_titles:
            continue
        seen_titles.add(norm_title)

        raw_items.append(
            {
                "title": title,
                "source": source or "Web news",
                "published": pub_date[:16].strip(),
                "url": link,
                "trusted": _is_trusted(source),
            }
        )

    # Prefer trusted Nigerian/African/legal outlets first while preserving RSS recency order
    raw_items.sort(key=lambda x: (0 if x["trusted"] else 1))
    selected = raw_items[:max_items]
    for idx, entry in enumerate(selected, start=1):
        entry["index"] = idx
    return selected


def verify_web_citations(summary: str, items: list[dict[str, Any]]) -> tuple[bool, list[int]]:
    """Verify every [Web N] citation in the news summary points to a real item index."""
    if not summary or not items:
        return False, []
    found = [int(n) for n in _WEB_TAG_RE.findall(summary)]
    if not found:
        return False, []
    max_idx = len(items)
    valid = all(1 <= n <= max_idx for n in found)
    return valid, found
