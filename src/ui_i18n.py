"""Interface-language switcher: English, Nigerian Pidgin, Hausa, Igbo, Yoruba.

Scope, on purpose: interface chrome and optional NGO directory descriptions
only. The law is NEVER translated -- excerpts stay in the official English text,
citation tags and helpline numbers stay byte-identical.

The translations are the project's own, NOT checked by a native speaker
(funded phase F2), and the page says so whenever a non-English language is on.

Keys are the English strings themselves, so app.py keeps its English literals
in place (its source-text asserts read them) and a missing translation falls
back to English rather than to a blank.

Import-safe: no Streamlit call at import time.
"""
import json
from pathlib import Path

LANG_KEY = "ui-lang"
LANG_CODES = ("en", "pcm", "ha", "ig", "yo")
LANG_NAMES = {
    "en": "English",
    "pcm": "Nigerian Pidgin",
    "ha": "Hausa",
    "ig": "Igbo",
    "yo": "Yorùbá",
}
# Stable, multilingual widget label: it never changes with the language, so
# the selector never remounts and keyboard focus stays on it (.claude/rules/ui.md).
LANG_LABEL = "🌐 Language · Pidgin · Harshe · Asụsụ · Èdè"

STRINGS = {
    "♿ Accessibility": {
        "pcm": "♿ Easy Access",
        "ha": "♿ Sauƙin amfani",
        "ig": "♿ Ịnweta ohere",
        "yo": "♿ Ìrọ̀rùn ìlò"},
    "High contrast mode": {
        "pcm": "Strong black & white mode",
        "ha": "Launuka masu bambanci sosai",
        "ig": "Agba dị iche nke ukwuu",
        "yo": "Àwọ̀ tó yàtọ̀ gidigidi"},
    "Text size": {
        "pcm": "Word size",
        "ha": "Girman rubutu",
        "ig": "Nha mkpụrụedemede",
        "yo": "Ìtóbi ọ̀rọ̀"},
    "Explain in plain language": {
        "pcm": "Explain am with simple words",
        "ha": "Bayyana da harshe mai sauƙi",
        "ig": "Kọwaa n'asụsụ dị mfe",
        "yo": "Ṣàlàyé ní èdè tó rọrùn"},
    "💬 Conversation": {
        "pcm": "💬 Chat Control",
        "ha": "💬 Tattaunawa",
        "ig": "💬 Mkparịta ụka",
        "yo": "💬 Ìjíròrò"},
    "Clear conversation": {
        "pcm": "Clear this chat",
        "ha": "Share tattaunawa",
        "ig": "Hichapụ mkparịta ụka",
        "yo": "Pa ìjíròrò rẹ́"},
    "How should I handle your next question?": {
        "pcm": "How you want make I handle your next question?",
        "ha": "Ta yaya zan amsa tambayarku ta gaba?",
        "ig": "Kedu ka m ga-esi zaa ajụjụ gị ọzọ?",
        "yo": "Báwo ni kí n ṣe ìbéèrè rẹ tó kàn?"},
    "⚖️ Ask about my rights": {
        "pcm": "⚖️ Ask about my rights",
        "ha": "⚖️ Tambaya game da haƙƙoƙina",
        "ig": "⚖️ Jụọ maka ikike m",
        "yo": "⚖️ Béèrè nípa ẹ̀tọ́ mi"},
    "🤝 Find help near me": {
        "pcm": "🤝 Find help near me",
        "ha": "🤝 Nemo taimako kusa da ni",
        "ig": "🤝 Chọta enyemaka dị m nso",
        "yo": "🤝 Wá ìrànlọ́wọ́ nítòsí mi"},
    "✨ Auto-route": {
        "pcm": "✨ Make app choose",
        "ha": "✨ Bari shafin ya zaɓa",
        "ig": "✨ Ka saịtị ahụ họrọ",
        "yo": "✨ Jẹ́ kí ojú-òpó yàn"},
    "🤖 AI answers": {
        "pcm": "🤖 AI answers",
        "ha": "🤖 Amsoshin AI",
        "ig": "🤖 Azịza AI",
        "yo": "🤖 Ìdáhùn AI"},
    "AI-answer every new turn": {
        "pcm": "Make AI answer every new question",
        "ha": "Amsar AI ga kowace sabuwar tambaya",
        "ig": "Azịza AI maka ajụjụ ọhụrụ ọ bụla",
        "yo": "Ìdáhùn AI fún ìbéèrè tuntun kọ̀ọ̀kan"},
    "📊 Help improve this service": {
        "pcm": "📊 Help make this service better",
        "ha": "📊 Taimaka a inganta wannan sabis",
        "ig": "📊 Nyere aka melite ọrụ a",
        "yo": "📊 Ràn wá lọ́wọ́ láti mú iṣẹ́ yìí dára sí i"},
    "Also share the words of my questions": {
        "pcm": "Share the words inside my questions too",
        "ha": "Kuma raba kalmomin tambayoyina",
        "ig": "Kesaakwa okwu dị n'ajụjụ m",
        "yo": "Pín ọ̀rọ̀ inú ìbéèrè mi pẹ̀lú"},
    "National helpline:": {
        "pcm": "National helpline:",
        "ha": "Layin taimako na ƙasa:",
        "ig": "Nọmba enyemaka mba:",
        "yo": "Nọ́mbà ìrànlọ́wọ́ orílẹ̀-èdè:"},
    "Ask your question in the box at the bottom of the page "
    "(keyboard: Tab to it, Enter to send). No answer yet.": {
        "pcm": "Type your question inside the box below "
               "(keyboard: Tab go there, Enter to send). No answer yet.",
        "ha": "Rubuta tambayarku a akwatin da ke ƙasan shafin (madannai: Tab don "
              "zuwa wurin, Enter don aikawa). Har yanzu babu amsa. A yanzu, "
              "tambayoyi da Turanci sun fi aiki.",
        "ig": "Dee ajụjụ gị n'igbe dị n'ala peeji a (kiibọọdụ: Tab iji ruo ya, "
              "Enter iji zipu ya). Enweghị azịza ugbu a. Ugbu a, ajụjụ n'asụsụ "
              "Bekee na-arụ ọrụ kacha mma.",
        "yo": "Kọ ìbéèrè rẹ sínú àpótí tó wà nísàlẹ̀ ojú-ìwé (kọ́kọ́rọ́: Tab láti dé "
              "ibẹ̀, Enter láti fi ránṣẹ́). Kò sí ìdáhùn síbẹ̀. Fún báyìí, ìbéèrè ní "
              "èdè Gẹ̀ẹ́sì ló ń ṣiṣẹ́ jù."},
    "Type your question here": {
        "pcm": "Type your question here",
        "ha": "Rubuta tambayarku a nan",
        "ig": "Dee ajụjụ gị ebe a",
        "yo": "Kọ ìbéèrè rẹ síbí"},
    "🎤 Voice input (optional)": {
        "pcm": "🎤 Talk with voice (optional)",
        "ha": "🎤 Shigar da murya (na zaɓi)",
        "ig": "🎤 Ntinye olu (nhọrọ)",
        "yo": "🎤 Ìfọ̀rọ̀sílẹ̀ ohùn (àṣàyàn)"},
    "⚖️ Your rights (offline excerpts)": {
        "pcm": "⚖️ Your rights (saved law parts)",
        "ha": "⚖️ Haƙƙoƙinku (ɓangarori daga doka)",
        "ig": "⚖️ Ikike gị (akụkụ sitere n'iwu)",
        "yo": "⚖️ Ẹ̀tọ́ rẹ (àyọkà láti inú òfin)"},
    "🤝 Help near you (offline directory)": {
        "pcm": "🤝 Help near you (saved list)",
        "ha": "🤝 Taimako kusa da ku (jerin ƙungiyoyi)",
        "ig": "🤝 Enyemaka dị gị nso (ndepụta otu)",
        "yo": "🤝 Ìrànlọ́wọ́ nítòsí rẹ (àkójọ àwọn àjọ)"},
    "**Retrieved excerpts (offline, citations kept):**": {
        "pcm": "**Saved law parts wey match (citations intact):**",
        "ha": "**Ɓangarorin doka da aka samo (tare da bayanin tushensu):**",
        "ig": "**Akụkụ iwu achọtara (na ntụaka ha):**",
        "yo": "**Àwọn àyọkà òfin tí a rí (pẹ̀lú ìtọ́kasí wọn):**"},
    "💬 Chat": {
        "pcm": "💬 Chat",
        "ha": "💬 Tattaunawa",
        "ig": "💬 Nkata",
        "yo": "💬 Ìfọ̀rọ̀wérọ̀"},
    "🤝 Help & NGOs": {
        "pcm": "🤝 Help & Groups",
        "ha": "🤝 Taimako da Ƙungiyoyi",
        "ig": "🤝 Enyemaka na Otu",
        "yo": "🤝 Ìrànlọ́wọ́ àti Àjọ"},
    "ℹ️ About & Support": {
        "pcm": "ℹ️ About & Support",
        "ha": "ℹ️ Game da Mu da Tallafi",
        "ig": "ℹ️ Gbasara Anyị na Nkwado",
        "yo": "ℹ️ Nípa Wa àti Ìtìlẹ́yìn"},
    "New chat": {
        "pcm": "New chat",
        "ha": "Sabuwar tattaunawa",
        "ig": "Nkata ọhụrụ",
        "yo": "Ìfọ̀rọ̀wérọ̀ tuntun"},
    "💛 Support via Flutterwave": {
        "pcm": "💛 Support with Flutterwave",
        "ha": "💛 Tallafa ta Flutterwave",
        "ig": "💛 Kwado site na Flutterwave",
        "yo": "💛 Ṣètìlẹ́yìn lórí Flutterwave"},
    "Support this free project": {
        "pcm": "Support dis free project",
        "ha": "Tallafa wa wannan aikin kyauta",
        "ig": "Kwado ọrụ efu a",
        "yo": "Ṣètìlẹ́yìn fún iṣẹ́ ọ̀fẹ́ yìí"},
    "AI provider": {
        "pcm": "AI helper",
        "ha": "Mataimakin AI",
        "ig": "Onye enyemaka AI",
        "yo": "Olùrànlọ́wọ́ AI"},
    "Search by city, state, or disability": {
        "pcm": "Search by city, state, or disability",
        "ha": "Nema ta gari, jiha, ko nau'in nakasa",
        "ig": "Chọọ site na obodo, steeti, ma ọ bụ nkwarụ",
        "yo": "Wá nípa ìlú, ìpínlẹ̀, tàbí àìlera"},
    "Designed & Built in Collaboration": {
        "pcm": "Designed & Built Together",
        "ha": "An Ƙera da Gina ta Tare",
        "ig": "E jiri Mmekọrịta Hazie ma Rụọ Ya",
        "yo": "A Fọwọ́sowọ́pọ̀ Ṣe é"},
    "About the Creator": {
        "pcm": "About the Creator",
        "ha": "Game da Mai Ƙirƙira",
        "ig": "Gbasara Onye Mepụtara Ya",
        "yo": "Nípa Olùdásílẹ̀"},
    "About DRLCA & Robolexi": {
        "pcm": "About this App & Robolexi",
        "ha": "Game da Wannan Manhaja da Robolexi",
        "ig": "Gbasara Ngwa a na Robolexi",
        "yo": "Nípa Áàpù yìí àti Robolexi"},
    "Privacy": {
        "pcm": "Privacy",
        "ha": "Sirri",
        "ig": "Nzuzo",
        "yo": "Àṣírí"},
    "Chats used in this session": {
        "pcm": "Chats wey you don use",
        "ha": "Tattaunawar da aka yi",
        "ig": "Nkata e jirila",
        "yo": "Ìfọ̀rọ̀wérọ̀ tí o ti lò"},
    "Free chat limit reached": {
        "pcm": "Free chat limit don finish",
        "ha": "An kai iyakar tattaunawa ta kyauta",
        "ig": "Eruola oke nkata efu",
        "yo": "Ó ti dé òpin ìfọ̀rọ̀wérọ̀ ọ̀fẹ́"},
    "Active language": {
        "pcm": "Language now",
        "ha": "Harshe yanzu",
        "ig": "Asụsụ ugbu a",
        "yo": "Èdè lọ́wọ́lọ́wọ́"},
}

# Shown under the excerpts heading when the interface is not English: the law
# itself is quoted in its official English text, never translated.
LAW_IN_ENGLISH = {
    "pcm": "Official Nigerian law text dey stay word-for-word in English.",
    "ha": "Ana nakalto dokar da rubutunta na Turanci na hukuma.",
    "ig": "E dere iwu ahụ n'asụsụ Bekee gọọmentị ji bipụta ya.",
    "yo": "A fa òfin yọ ní èdè Gẹ̀ẹ́sì tí ìjọba fi tẹ̀ ẹ́ jáde.",
}

# Shown once near the top whenever a non-English interface is on.
UI_TRANSLATION_CAVEAT = {
    "pcm": "Na this project translate dis one, native speaker never check am yet.",
    "ha": "Wannan fassarar aikin wannan shafin ce, kuma har yanzu wani mai "
          "magana da harshen bai duba ta ba.",
    "ig": "Ọ bụ ndị saịtị a sụgharịrị nke a; onye na-asụ asụsụ ahụ elebabeghị ya "
          "anya.",
    "yo": "Àwa ni a túmọ̀ èyí, ẹni tí èdè náà jẹ́ èdè abínibí rẹ̀ kò tíì yẹ̀ ẹ́ wò.",
}

LEGAL_INFO_NOTICE_PCM = (
    "Dis site dey give general info from Nigerian law text. "
    "No be legal advice, and lawyer never check am yet. "
    "If you need help for your own matter, call DRAC on the number above."
)

# Lazy-loaded NGO translation table shared with HTML Phone Mode (read-only).
_NGO_TR_CACHE: dict | None = None
_I18N_JSON_PATHS = (
    Path(__file__).resolve().parent.parent / "static" / "i18n.json",
    Path(__file__).resolve().parent.parent / "proto_agents" / "static" / "i18n.json",
)


def _load_ngo_translations() -> dict:
    global _NGO_TR_CACHE
    if _NGO_TR_CACHE is not None:
        return _NGO_TR_CACHE
    for path in _I18N_JSON_PATHS:
        try:
            if path.is_file():
                data = json.loads(path.read_text(encoding="utf-8"))
                ngos = data.get("ngos")
                if isinstance(ngos, dict):
                    _NGO_TR_CACHE = ngos
                    return _NGO_TR_CACHE
        except Exception:
            continue
    _NGO_TR_CACHE = {}
    return _NGO_TR_CACHE


def translate_ngo_row(row: dict, lang: str | None = None) -> dict:
    """Return a copy of an NGO row with localized descriptors only.

    Organisation name, phone, email, and website are NEVER translated or altered.
    """
    code = lang or current_lang()
    out = dict(row)
    if code == "en":
        return out
    entry = _load_ngo_translations().get(str(row.get("name") or ""), {})
    tr = entry.get(code) if isinstance(entry, dict) else None
    if not isinstance(tr, dict):
        return out
    for field in ("location", "disability_focus", "description"):
        val = tr.get(field)
        if val:
            out[field] = val
    return out


def current_lang() -> str:
    """The session's interface language; English outside a Streamlit run."""
    try:
        import streamlit as st
        lang = st.session_state.get(LANG_KEY, "en")
    except Exception:
        return "en"
    return lang if lang in LANG_CODES else "en"


def T(text: str, lang: str | None = None) -> str:
    """`text` in the interface language; the English text when none exists."""
    lang = lang or current_lang()
    if lang == "en":
        return text
    return STRINGS.get(text, {}).get(lang, text)
