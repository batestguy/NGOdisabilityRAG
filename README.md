# DRLCA / Robolexi — Disability Rights & Help Finder (Nigeria)

[![Offline test suites](https://github.com/batestguy/NGOdisabilityRAG/actions/workflows/offline-suites.yml/badge.svg)](https://github.com/batestguy/NGOdisabilityRAG/actions/workflows/offline-suites.yml)
[![Live web app](https://img.shields.io/badge/live-ngodisabilityrag.onrender.com-1a7f37)](https://ngodisabilityrag.onrender.com)
[![Release v2.1.0](https://img.shields.io/badge/release-v2.1.0%20%28APK%20%2B%20HD%20demos%29-0a7d8c)](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v2.1.0)
[![WCAG 2.2 AA: 0 axe issues](https://img.shields.io/badge/WCAG%202.2%20AA-0%20axe%20issues-1a7f37)](docs/accessibility.md)
![Languages: EN · PCM · HA · IG · YO](https://img.shields.io/badge/languages-EN%20%C2%B7%20PCM%20%C2%B7%20HA%20%C2%B7%20IG%20%C2%B7%20YO-555)
![Cost: $0 free tier](https://img.shields.io/badge/cost-%240%20free%20tier-555)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

A free, accessible Nigerian disability-rights assistant that tells persons with disabilities **what the law says** (quoting official Nigerian law word for word with checked citations) and **who can help** (putting the national toll-free helpline first alongside 20 browser-verified organisations across all six geopolitical zones).

Available both as a **live browser web app** (no install needed) and as an **offline-capable Android app** (**Robolexi**) built on a separate prototype branch with on-device search and the Accessibility Regulations 2023.

**National helpline, always shown first on every screen and every answer:**
**DRAC Toll-Free `08000-3000-100`** (verified on [drac-ng.org](https://drac-ng.org) on 2026-10-25).

> **Not legal advice.** DRLCA / Robolexi gives general information from the text of Nigerian law. No lawyer has reviewed it yet, and every page states so clearly. For help with your own situation, call DRAC Toll-Free `08000-3000-100`.

---

## Quick Access & Downloads

| Deliverable | Access / Download | Legal Text | Notes |
|---|---|---|---|
| **Live Web App** (Streamlit) | [**ngodisabilityrag.onrender.com**](https://ngodisabilityrag.onrender.com) | Corpus **v2** (Disability Act 2018, 1999 Constitution, 2020 Factsheet) | No install; free host sleeps when idle (~1 min wake). 5 languages, DeepSeek + Gemini opt-in, WCAG 2.2 AA. |
| **Android Phone App** (Robolexi APK) | [**Download `Robolexi-phone-arm64.apk`**](https://github.com/batestguy/NGOdisabilityRAG/releases/download/v2.1.0/Robolexi-phone-arm64.apk) *(121.5 MB, `arm64-v8a`)* | Corpus **v3** (adds Accessibility Regulations 2023) | Built from [`proto/langgraph-mobile`](https://github.com/batestguy/NGOdisabilityRAG/tree/proto/langgraph-mobile). Works offline via SQLite FTS5 + on-device ONNX vectors. |
| **Mobile App Demo Video** (9:16) | [Watch preview (`demo_mobile.mp4`)](https://cdn.jsdelivr.net/gh/batestguy/NGOdisabilityRAG@main/docs/media/demo_mobile.mp4) · [Full HD 1080×1920](https://github.com/batestguy/NGOdisabilityRAG/releases/download/v2.1.0/Robolexi_Mobile_Phone_Demo_9x16.mp4) · [Subtitles (`.srt`)](https://github.com/batestguy/NGOdisabilityRAG/releases/download/v2.1.0/Robolexi_Mobile_Phone_Demo_9x16.srt) | Corpus **v3** | 1m 22s phone-view walkthrough: studio launch, 5-lang setup, offline law, OCR + Hausa + isolated `[Web N]` news, NGOs, High-Contrast, About. |
| **Web App Demo Video** (9:16) | [Watch preview (`demo.mp4`)](https://cdn.jsdelivr.net/gh/batestguy/NGOdisabilityRAG@main/docs/media/demo.mp4) · [Full HD 1080×1920](https://github.com/batestguy/NGOdisabilityRAG/releases/download/v2.1.0/DRLCA_Streamlit_Web_Demo_9x16.mp4) · [Subtitles (`.srt`)](https://github.com/batestguy/NGOdisabilityRAG/releases/download/v2.1.0/DRLCA_Streamlit_Web_Demo_9x16.srt) | Corpus **v2** | 1m 28s mobile-browser walkthrough: DRAC banner, offline excerpts, verified DeepSeek plain-language AI, honest refusal, 5 languages, WCAG 2.2 AA, Flutterwave gate. |
| **All Release Assets** | [**Release `v2.1.0`**](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v2.1.0) | — | Direct downloads for the APK, both 1080×1920 videos, and `.srt` subtitle tracks. |

<details>
<summary><strong>How to install the Robolexi Android APK (3 steps)</strong></summary>

1. Download **`Robolexi-phone-arm64.apk`** on an Android phone (64-bit ARM, Android 8+; most phones made after 2018).
2. Tap the downloaded file and allow **"Install unknown apps"** for your browser or file manager when Android prompts.
3. Open **Robolexi**, pick your language (`EN / PCM / HA / IG / YO`), and search official Nigerian law offline — no account required.

</details>

---

## Demo Videos & Visual Showcase

![DRLCA and Robolexi highlight reel: studio launch, offline Nigerian law search, Hausa OCR with checked citations, web offline Act cl. 29 excerpts, verified plain-language DeepSeek answer, and WCAG 2.2 AA High-Contrast mode](docs/media/demo.gif)

*Compact 12-second highlight reel stitching both 9:16 videos above. Watch the full previews: [Robolexi Mobile (`demo_mobile.mp4`)](https://cdn.jsdelivr.net/gh/batestguy/NGOdisabilityRAG@main/docs/media/demo_mobile.mp4) · [DRLCA Web (`demo.mp4`)](https://cdn.jsdelivr.net/gh/batestguy/NGOdisabilityRAG@main/docs/media/demo.mp4) — or grab the 1080×1920 masters + `.srt` captions on [Release `v2.1.0`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v2.1.0).*

### Robolexi Mobile App — Phone View Showcase *(corpus v3, `proto/langgraph-mobile`)*

![Robolexi mobile app 4-panel showcase: white studio splash with JJMB Data Science Hub above Impact Mosaic, Hausa OCR verified answer citing Act cl. 4, 5 and Regs reg. 25, 81, Abuja NGO directory with DRAC pinned first, and High-Contrast settings](docs/media/showcase_mobile.jpg)

### DRLCA Streamlit Web App — Mobile Browser Showcase *(corpus v2, live on `main`)*

![DRLCA web app 4-panel showcase: offline Act cl. 29 excerpt before any AI call, verified DeepSeek plain-language answer citing Factsheet Section 28 and Act cl. 29, honest Layer-1 refusal pointing to DRAC, and WCAG 2.2 AA High-Contrast mode with large text](docs/media/showcase_web.jpg)

<details>
<summary><strong>Classic desktop & mobile screenshots (early web release)</strong></summary>

| | |
|---|---|
| ![Landing page: title, the DRAC toll-free helpline, and the not-legal-advice notice](docs/media/01_landing.jpg) | ![A legal answer: excerpts from the Act and the factsheet, each with its citation tag, such as Act cl. 29](docs/media/02_legal_answer_citations.jpg) |
| **Helpline first**, then the honest notice | **Legal answers** quote the law word for word, with a citation tag on every excerpt |
| ![A help answer: the helpline, then a verified organisation with phone, email and website](docs/media/03_help_organisations.jpg) | ![The interface in Hausa, with the notice in Hausa and a caveat that the translation is not native-checked](docs/media/04_hausa_interface.jpg) |
| **Help near you**: helpline first, then verified organisations, with filters | **Multilingual interface** (the law itself stays in its official English text) |
| ![High-contrast mode: black background, white text, visible help icons](docs/media/05_high_contrast.jpg) | ![The phone layout at 390 pixels wide](docs/media/06_phone.jpg) |
| **High contrast** and adjustable text size | **Phone-first** layout |
| ![The AI answer in plain language with citations listed underneath](docs/media/07_ai_plain_answer.jpg) | *Opt-in plain-language AI answer with mechanical citation checking.* |

</details>

---

## Why Specialized Legal RAG Beats a General Chatbot

| # | Advantage | What happens in practice |
|---|---|---|
| 1 | **Real Nigerian law, not guesses** | General models frequently mix up US ADA rules or invent Nigerian section numbers. DRLCA / Robolexi retrieves verbatim excerpts from official Nigerian law text and runs a **mechanical citation checker** that hides the AI reply if any tag does not match the retrieved source. |
| 2 | **Honest "I don't know" over bluffing** | A **two-layer refusal floor** returns an honest refusal pointing straight to DRAC Toll-Free `08000-3000-100` whenever the official law text does not cover a question. |
| 3 | **Offline / zero-data capability** | The Android app bundles SQLite FTS5 + on-device ONNX semantic vectors (`bge-small-en-v1.5`) to answer in Airplane Mode. The live web app runs **offline-by-default** before spending a single AI call. |
| 4 | **Audited Nigerian helplines & 20 real NGOs** | Pins the verified DRAC Toll-Free `08000-3000-100` first on every view (an unverified WhatsApp line was removed on 2026-10-25) and lists 20 browser-verified organisations across all six zones with safe single-number `tel:` links. |
| 5 | **Accessible & private by design** | WCAG 2.2 AA audited (0 axe violations across 33 views on web), High-Contrast mode, text scaling, keyboard skip link, voice input, Naira-aware Read Aloud, 5 Nigerian languages (`EN / PCM / HA / IG / YO`), and memory-only conversations (zero chat logs written to disk). |
| 6 | **Law kept strictly separate from live news** | In the 6-agent mobile prototype, the Recent Cases & News Agent runs in a separate amber card labelled unverified web context (`[Web N]`), never polluting statutory citations. |

---

## How the App Has Improved (Deliverables & Release Tags)

Every major milestone is tagged in git so changes and measured numbers trace directly to their commits:

| Tag | Milestone | Key Deliverable / Measured Improvement |
|---|---|---|
| [`v1.0.0`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v1.0.0) | **Corpus v2 Rebuild** | Gazette-OCR clause-aligned Disability Act 2018 (clause 38 restored, `[Act cl. 39]` mis-citation fixed) + 1999 Constitution + 2020 Factsheet. |
| [`v1.1.0`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v1.1.0) | **Retrieval Upgrades (Phase E)** | Budget expanded `3/6 → 4/12` + OOV synonym bridge. Held-out **`test` `recall_strict` improved `0.471 → 0.647`** (`test2`: `0.629`, `frozen-10`: `0.734`, `dev`: `0.613`), **0 false refusals**, refusal calibration **0 / 212**. |
| [`v1.2.0`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v1.2.0) | **Generation Evaluation (Phase G)** | Judge pass **23 / 23**, cross-turn drift **0 / 9**, **0 fabricated citation tags**, G6 **10 / 10** answered. |
| [`v2.0.0`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v2.0.0) | **Accessible Launch & Hygiene** | WCAG 2.2 AA audit (**0 axe issues across 33 views**), 20 verified NGOs, unverified WhatsApp removed, H7 counts-only telemetry, 4-lang UI (`EN/HA/IG/YO`), `src/ui_render.py` split, GitHub Actions CI. |
| [`mobile-v0.1.0-proto`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/mobile-v0.1.0-proto) | **Robolexi Android & 6-Agent Prototype** | Corpus **v3** (adds Accessibility Regulations 2023), Kotlin + Jetpack Compose Android APK (`arm64-v8a`), on-device SQLite FTS5 + ONNX (`bge-small-en-v1.5`), 6-agent **LangChain (`langchain-core`, `langchain-openai`) + LangGraph** + RapidOCR + FastAPI backend, HTML Phone Mode, isolated `[Web N]` news agent. |
| [`v2.1.0`](https://github.com/batestguy/NGOdisabilityRAG/releases/tag/v2.1.0) | **5-Lang UI, DeepSeek & Release Demos** | **5 languages (`EN / PCM / HA / IG / YO`) + all 21 NGO descriptions translated** (`static/i18n.json`), 3-tab web layout (`Chat \| Help & NGOs \| About & Support`), stdlib DeepSeek alongside Gemini free tier (`requirements.txt` unchanged), transparent 10-chat Flutterwave support gate, Robolexi + **JJMB Data Science Hub × Impact Mosaic** branding, **two 9:16 demo videos + `.srt` captions + public APK release**. |

---

## Web App vs Android Phone App

| Feature | Live Streamlit Web App (`main`) | Robolexi Android App (`proto/langgraph-mobile`) |
|---|---|---|
| **Legal corpus** | **v2** — Disability Act 2018, 1999 Constitution, 2020 Factsheet | **v3** — adds **Accessibility Regulations 2023** (221 chunks) |
| **Offline legal search** | TF-IDF + OOV bridge (`k=4/doc, top_n=12`) | On-device **SQLite FTS5 + ONNX `bge-small-en-v1.5`** hybrid |
| **Online AI options** | Opt-in stdlib DeepSeek + Gemini free tier | 6-agent **LangChain + LangGraph** backend (DeepSeek + FAISS hybrid) |
| **Photo / PDF OCR** | Not enabled on live free web tier | Local **RapidOCR / Vision** Intake Agent |
| **Live court-case / news** | Not enabled on live web tier | Separate isolated **Recent Cases & News Agent** (`[Web N]`) |
| **Languages** | `EN / PCM / HA / IG / YO` + 21 NGO descriptions | `EN / PCM / HA / IG / YO` + 21 NGO descriptions + onboarding |
| **Accessibility** | WCAG 2.2 AA (0 axe issues), High-Contrast, 14–28 px scale, skip link, voice | High-Contrast (hides watermark), 1.0–1.6× scale, TTS (naira-aware), Mic |
| **Sustainability** | 10-chat AI support limit + Flutterwave; helplines & NGOs always free | Free APK; optional backend connection |

---

## Architecture & Tools Used

### Web App (`main`, plain Python — zero LangChain)

```text
Streamlit UI (app.py + src/ui_render.py)
  Tabs: Chat | Help & NGOs | About & Support   (DRAC 08000-3000-100 pinned first)
  ├─ src/chat.py       multi-turn contextualiser & help-slot memory (session only)
  ├─ src/router.py     stateless legal / help / greeting / clarify scorer
  ├─ legal → src/retrieve.py + src/rag.py
  │          per-doc TF-IDF + OOV bridge, MIN_SCORE 0.10 refusal floor,
  │          opt-in DeepSeek (stdlib) / Gemini (google-genai) + cite-strict checker
  └─ help  → src/ngo.py  data/ngo.csv (20 verified orgs, helpline first, safe tel:)
src/ui_i18n.py + static/i18n.json (5 languages) · src/telemetry.py (counts only)
```

- **Web App Runtime (`main`, plain Python — zero LangChain):** Python 3.11, Streamlit, scikit-learn (TF-IDF + OOV bridge), pandas, numpy, `streamlit-mic-recorder`, `SpeechRecognition`, Web Speech API (Naira-aware Read Aloud), DeepSeek API via Python stdlib `urllib` (zero extra deps), Google Gemini free tier (`google-genai`)
- **Corpus & Local OCR Pipeline (`requirements-rag.txt`):** RapidOCR (`rapidocr_onnxruntime`), ONNX Runtime, OpenCV, PyMuPDF (`pymupdf`), pypdf, Pillow, BeautifulSoup
- **Accessibility, Testing & Deployment:** Playwright + axe-core (WCAG 2.2 AA audit across 33 views), GitHub Actions CI, Render free tier

### Android App & 6-Agent Prototype (`proto/langgraph-mobile`)

- **Android Phone App:** Kotlin, Jetpack Compose, Material 3, SQLite FTS5, ONNX Runtime (`bge-small-en-v1.5` + WordPiece tokenizer), Android TTS/Speech, safe single-number dialer intents
- **6-Agent Multimodal Backend:** **LangChain** (`langchain-core`, `langchain-openai`), **LangGraph** (stateful 6-agent graph: `Intake OCR/Vision → Supervisor → Legal Agent → Citation Verifier → NGO Agent → isolated Recent Cases & News Agent`), DeepSeek, FAISS (`faiss-cpu`), FastEmbed, RapidOCR/ONNX, PyMuPDF, pypdf, FastAPI, Uvicorn, Pydantic, HTTPX, Google News RSS (`en-NG`)
- **Demo Media Production:** Playwright headless phone-view capture, FFmpeg (`libx264`/AAC, `-14 LUFS` loudness normalization, `.srt` subtitles), Pillow

---

## Honest Limits

- **No lawyer has reviewed the answers yet.** Every "correct" in our records is a match against official law text or an automated check ([docs/phases/19_zero_cost_self_review.md](docs/phases/19_zero_cost_self_review.md)).
- **Translations are project-authored** (`Hausa`, `Igbo`, `Yorùbá`, `Nigerian Pidgin`) and have not yet been checked by native speakers; official Nigerian law excerpts always remain verbatim in English.
- **Keyword search on the live web app has known phrasing misses** (e.g., certain synonyms or blind-hiring phrasings may surface broader clauses compared to dense vector search on the mobile prototype). Measured numbers are tracked in [STATUS.md](STATUS.md).
- **The live free host sleeps when idle**, so the first visit after a quiet spell takes ~1 minute to wake up.
- **The mobile demo video records HTML Phone Mode** (the exact browser twin of the Kotlin app's UI) rather than a physical Android phone in true Airplane Mode.

---

## Run It Locally & Test Suite

```bash
conda create -p C:\conda-envs\drlca-rag python=3.11 pip -y
C:\conda-envs\drlca-rag\python.exe -m pip install -r requirements-rag.txt
C:\conda-envs\drlca-rag\python.exe -m streamlit run app.py      # -> http://localhost:8501
```

Optional environment variables:

| Variable | Purpose |
|---|---|
| `DEEPSEEK_API_KEY` | Enables opt-in DeepSeek AI replies (stdlib only) |
| `DEEPSEEK_MODEL` | Model override (note: `deepseek-chat` verified live; default in code is `deepseek-flash`) |
| `DRLCA_DEEPSEEK_DAILY_CAP` | Daily per-instance DeepSeek cap (default `100`) |
| `GOOGLE_API_KEY` | Enables opt-in Google Gemini free-tier replies |
| `DRLCA_FREE_CHAT_LIMIT` | Session chat limit before showing the Flutterwave support card (default `10`) |
| `DRLCA_SUPPORTER_CODE` | Optional passcode to unlock extra chats in a session |

**Offline CI test suite** (zero network calls, runs on every push):

```bash
python scripts/test_phase03.py      # NGO directory: helpline first, verified phones, fuzzy matching
python scripts/test_phase04.py      # Intent router
python scripts/test_phase05.py      # UI contract, accessibility, 5-language translations
python scripts/test_phase09_ops.py  # Operations & telemetry invariants
python scripts/audit_corpus.py      # Corpus integrity checks
```

## Project Records

- [STATUS.md](STATUS.md) — current live state and verified numbers
- [HANDOFF.md](HANDOFF.md) — active handoff notes & next steps
- [docs/demo_videos_plan.md](docs/demo_videos_plan.md) — storyboards & RAG-vs-LLM thesis for both videos
- [docs/phases/](docs/phases/) — phase playbooks with results (including arms tried and declined)
- [docs/accessibility.md](docs/accessibility.md) — WCAG 2.2 AA audit record
- [LEARNING_JOURNAL.md](LEARNING_JOURNAL.md) — dated build log and lessons learned
- `RAGNGO.txt` — original project specification

---

## Creator, Collaboration & Support

Designed and built in collaboration by **JJMB Data Science Hub** × **Impact Mosaic**.

**Jerry Zachary Bannister** — Wheelchair user · Senior Statistician (ATBU), Data Scientist & ML Builder, Bauchi, Nigeria
([GitHub](https://github.com/batestguy) · [Blog](https://batestguy.github.io/QuartoWebsite-blog-others/) · [ORCID](https://orcid.org/0009-0002-3302-9558) · [batesthommie@gmail.com](mailto:batesthommie@gmail.com))

Every tool here is free to use. The national helpline and NGO directory never lock. If this helps you or your community, you can help keep the servers and AI quota running:

[![Support via Flutterwave](https://img.shields.io/badge/%E2%99%A5_Support_via_Flutterwave-Keep_DRLCA_Free-0a7d8c?style=for-the-badge&labelColor=24292f)](https://flutterwave.com/donate/gmyzcbwwzafs)

*Feedback from persons with disabilities, disability organisations, and Nigerian lawyers is warmly welcome — open an issue or send an email. Background photo: Onwuka Glory, Wikimedia Commons (CC BY 4.0). MIT License.*
