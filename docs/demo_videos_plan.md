# Demo Videos Plan — Robolexi Phone App & DRLCA Streamlit Web App

**Status:** PLANNED — awaiting owner's song track and editing style next session (documented 2026-12-22).
**Live web branch:** `main` (`c146732`, deployed at `https://ngodisabilityrag.onrender.com`).
**Phone app & multi-agent branch:** `proto/langgraph-mobile` (`0fff075`, backed up on GitHub).
**Saved Android install file (gitignored):** `D:\NGORAG\releases\Robolexi-phone-arm64.apk` (`121.54 MB`, `arm64-v8a` only).

---

## 1. Waiting on Owner Next Session (Inputs Needed Before Recording)

1. **Song / audio track:** exact audio file path (or link/track name) + whether to fade under voiceover or run full volume with beat-synced cuts.
2. **Visual & editing style:**
   - Aspect ratio: vertical **9:16** (Reels / TikTok / WhatsApp Status / Shorts), horizontal **16:9** (YouTube / LinkedIn / GitHub README), or both.
   - Narration: voiceover + subtitles, or music + bold on-screen kinetic captions only.
   - Mood/pacing, color accents, intro/outro branding card preferences.
3. **Phone capture source for Video 1:**
   - **Option A (preferred for authenticity):** screen-record a **real Android phone** running `D:\NGORAG\releases\Robolexi-phone-arm64.apk` (shows native Android splash, Airplane Mode offline hybrid search, real dialer, TalkBack/TTS).
   - **Option B (PC-only fallback):** Playwright `recordVideo` of HTML Phone Mode (`proto_agents/static/index.html` on `proto/langgraph-mobile`) — note: local `.venv-proto` was cleared during Drive D cleanup, so Option B requires reinstalling it or running the static view.

---

## 2. Core Thesis — Why Specialized RAG Beats a General Foundational LLM

Weave these **6 concrete reasons** through both videos as crisp caption cards / voiceover beats (contrasting Robolexi/DRLCA against typing a legal question straight into ChatGPT/Gemini/Claude/etc.):

| # | On-Screen Hook | Why It Matters (Plain Proof) |
|---|---|---|
| 1 | **Real Nigerian law, not guesses** | Popular models frequently mix up US ADA rules or invent Nigerian section numbers. Robolexi/DRLCA retrieves verbatim excerpts from official Nigerian law text (Disability Act 2018, 1999 Constitution, official Factsheet, plus Accessibility Regulations 2023 on the phone build) and runs a mechanical citation checker that **hides the AI reply** if any tag doesn't match the retrieved source. |
| 2 | **Honest "I don't know" beats confident wrong answers** | General chatbots try to answer everything. DRLCA uses a **two-layer refusal floor**: if the official law text does not cover a question, it refuses honestly and sends the user straight to the free national helpline DRAC Toll-Free `08000-3000-100`. |
| 3 | **Works 100% offline / zero data** | Foundational LLMs require constant internet and metered API calls. The Android app bundles SQLite + on-device ONNX semantic search (`bge-small-en-v1.5`) so users get instant cited legal excerpts in **Airplane Mode**, and the web app runs **offline-by-default** before any AI call is spent. |
| 4 | **Audited Nigerian helplines & 20 real NGOs** | General LLMs hallucinate phone numbers and cite dead organisations. DRLCA pins the verified DRAC Toll-Free `08000-3000-100` first on every view (removed unverified WhatsApp `08000-3000-10`) and lists 20 audited Nigerian disability-support organisations across 6 zones with clean one-tap dial links. |
| 5 | **Privacy-first & accessible by design** | Conversations are never logged to a server database (memory-only; language and optional name on Android stay device-only). Built for WCAG 2.2 AA: High-Contrast mode, text scaling, keyboard navigation, voice input, Read Aloud (pronouncing `₦500,000` properly as naira), and 5 Nigerian languages (`EN / PCM / HA / IG / YO`). |
| 6 | **Law kept separate from live web news** | Unlike general AI search that blurs blogs, news, and statutes together, the phone prototype's Recent Cases & News Agent runs in a **separate isolated card** labelled unverified web context (`[Web N]`), never polluting statutory citations. |

---

## 3. Video 1 — Robolexi Phone App Demo Storyboard

**Target length:** ~75–90 s (trim to 60 s for Reels/Shorts if requested).

| Beat | Est. Time | Scene / Action | Key Features Highlighted | Caption / Narration Angle |
|---|---|---|---|---|
| 1 | 0:00–0:08 | Launch app → 7-second crisp white studio splash | Robolexi portrait, `"Developed by"`, **JJMB Data Science Hub** above **Impact Mosaic**, DRAC Toll-Free `08000-3000-100` footer | *"Built for disabled Nigerians. Works even with zero internet."* |
| 2 | 0:08–0:18 | Full-screen onboarding (`Step 1` language → `Step 2` optional name) + quick reload showing *"Welcome back! Continue as [Name]?"* | 5 languages (`EN / PCM / HA / IG / YO`), no bottom tabs until done, honest device-only privacy note, `Skip / Stay anonymous` | *"Speaks five languages. Remembers your preference only on your phone."* |
| 3 | 0:18–0:33 | **Turn on Airplane Mode** → ask *"Can my employer refuse to hire me because I'm blind?"* | **100% offline hybrid search** (SQLite + on-device ONNX vectors) surfacing `[Act cl. 29]` & `[Factsheet Section 9]` with verbatim official English law quotes | **RAG vs LLM #3:** *"Ask ChatGPT in Airplane Mode — nothing. Ask Robolexi offline — exact Section 29 of Nigeria's Disability Act."* |
| 4 | 0:33–0:50 | Turn Wi-Fi/backend ON → ask in **Hausa** or **Pidgin** + attach a photo/PDF notice (e.g., dismissal/access sign) | 6-agent workflow (Intake OCR/Vision, Supervisor, Legal Agent, Verifier, NGO Agent, separate Recent Cases & News Agent), verbatim English citation tags, honest translation caveat, separate unverified `[Web N]` news card | **RAG vs LLM #1, #2, #6:** *"Reads photos & PDFs, replies in your language, checks every citation mechanically, and keeps news strictly separate from law."* |
| 5 | 0:50–1:02 | Open **Help & NGOs** tab → search `"Abuja"` or `"deaf"` → show Hausa/Igbo/Yorùbá translated descriptions + tap **Call** | DRAC Toll-Free `08000-3000-100` pinned first, all 21 orgs translated (org names & phones verbatim!), fixed single-number dialer intent | **RAG vs LLM #4:** *"No made-up phone numbers. 20 real Nigerian support groups + DRAC free helpline."* |
| 6 | 1:02–1:12 | Toggle **High-Contrast** (shows watermark disappearing) + scale text + tap **Read Aloud** & show **Mic** button + **About** tab | True accessibility, TTS pronouncing naira properly, Jerry Zachary Bannister creator card + JJMB × Impact Mosaic + Flutterwave link | **RAG vs LLM #5:** *"Accessibility is the product, not an afterthought."* |
| 7 | 1:12–1:20 | End card: `Robolexi` + **JJMB Data Science Hub × Impact Mosaic** + live site URL + GitHub | Recap: *"Grounded. Cited. Offline. Free for Nigerians."* | *"Real law over AI guesswork."* |

---

## 4. Video 2 — DRLCA / Robolexi Streamlit Web App Demo Storyboard

**Target URL:** `https://ngodisabilityrag.onrender.com` (record live once Render rollout of `c146732` is confirmed visually).
**Target length:** ~65–85 s.

| Beat | Est. Time | Scene / Action | Key Features Highlighted | Caption / Narration Angle |
|---|---|---|---|---|
| 1 | 0:00–0:08 | Land on live URL → hold on top banner | DRAC Toll-Free `08000-3000-100` pinned above the fold + honest *"not legal advice, not yet checked by a lawyer"* notice (+ Hausa/Igbo/Yorùbá/Pidgin expander) | *"A free Nigerian disability-rights web assistant anyone can open — no install needed."* |
| 2 | 0:08–0:16 | Robolexi welcome card + 3 tabs (`Chat | Help & NGOs | About & Support`) | Optional session-only name, active language, chat counter (`0 / 10`), `✚ New chat` inside Chat, JJMB × Impact Mosaic | *"Simple three-tab layout built to stay fast and private."* |
| 3 | 0:16–0:32 | Ask a legal question offline-by-default → expand retrieved excerpts → turn on opt-in AI answer (plain-language toggle) | Exact cited excerpts (Disability Act 2018, 1999 Constitution, official Factsheet), DeepSeek / Gemini free-tier opt-in, mechanical citation verifier (`cite-strict-v3`), zero chat logs on disk | **RAG vs LLM #1 & #2:** *"Quotes the law first before AI writes a single word — then checks every citation."* |
| 4 | 0:32–0:42 | Ask an off-corpus question (e.g., unrelated topic) | Two-layer refusal returning the honest refusal message + DRAC Toll-Free `08000-3000-100` | **RAG vs LLM #2:** *"General chatbots bluff. DRLCA admits when the law text doesn't answer it."* |
| 5 | 0:42–0:54 | Switch language live (`English → Hausa → Igbo → Yorùbá → Pidgin`) & open **Help & NGOs** tab | Instant chrome + 21-NGO descriptor translation while law quotes, org names, and phone numbers stay exact; search/filter + clean single-number `tel:` links | **RAG vs LLM #4 & #5:** *"Five languages across the entire interface and NGO directory — law text stays word-for-word official English."* |
| 6 | 0:54–1:04 | Toggle **High-Contrast**, slide **Text size** (`14 → 28 px`), tab through keyboard focus, show **Mic / Read Aloud** | WCAG 2.2 AA accessibility built in | **RAG vs LLM #5:** *"Keyboard, screen-reader, high-contrast, large text, voice — verified by automated audits."* |
| 7 | 1:04–1:15 | Open **About & Support** tab + brief look at the transparent 10-chat **Flutterwave** support notice | **JJMB Data Science Hub** above **Impact Mosaic**, Jerry Zachary Bannister bio/photo/GitHub/Email/Flutterwave; note helplines & NGOs remain **always free** | *"Sustained transparently by community support so life-saving helplines stay free forever."* |

---

## 5. Next-Session Technical Production Checklist

1. **Collect owner inputs** from Section 1 (song file, aspect ratio, narration vs music+captions, phone capture option).
2. **Capture raw clips:**
   - **Phone App (Option A — real phone):**
     - Copy `D:\NGORAG\releases\Robolexi-phone-arm64.apk` to the Android phone and install.
     - Record via phone's built-in screen recorder or USB `adb shell screenrecord /sdcard/robolexi_demo.mp4` (note: `adb screenrecord` caps at 180 s per clip; pull with `adb pull /sdcard/robolexi_demo.mp4`).
   - **Streamlit Web App:**
     - Confirm `https://ngodisabilityrag.onrender.com` visually shows the new `c146732` UI (and optionally add `DEEPSEEK_API_KEY` on Render first if demonstrating live DeepSeek multilingual replies).
     - Record via Playwright (`recordVideo` in headless/headed Chromium at `1280x720` or `1920x1080`, or vertical mobile viewport) — note: `D:\NGORAG\tools\a11y_audit\` still holds Playwright tooling if `node_modules` is present, or use the system browser/OBS.
3. **Edit & master with `ffmpeg`:**
   - Cut to beat/narration timing, overlay crisp high-contrast caption cards (**minimum WCAG AA contrast**), add the **6 "Why RAG" callouts**, mix the owner's song (loudness normalize to `-14 LUFS` for social / `-16 LUFS` with voiceover), and burn in accessible subtitles + generate a separate `.srt` file.
   - Check output: smooth frame rate, readable text on a phone screen, DRAC Toll-Free `08000-3000-100` spelled accurately everywhere, **never** show removed WhatsApp `08000-3000-10`, and never claim Accessibility Regulations 2023 is on the live Streamlit site (it is only on the `proto/langgraph-mobile` phone build).
4. **Save outputs safely:**
   - Place large rendered `.mp4` masters in gitignored `D:\NGORAG\releases\` (keep git lean; only put lightweight compressed previews in `docs/media/` if explicitly requested for README).
5. **Post-production cleanup:** delete any temporary raw frame dumps or scratch audio/video files after final exports are confirmed playable.
