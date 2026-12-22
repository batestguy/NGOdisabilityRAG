# HANDOFF — start here (60 seconds, updated 2026-12-22)

> **■■ 2026-12-22: PROTOTYPE BRANCH `proto/langgraph-mobile` — BUILT, VERIFIED, COMMITTED & PUSHED ■■**
>
> **Branch:** `proto/langgraph-mobile` (`origin/proto/langgraph-mobile`; `main` = `7e778b8`, Render live site,
> `data/`, `requirements*.txt`, and `C:\conda-envs\drlca-rag` remain **untouched**; `app.py`, `src/rag.py`,
> `src/ui_i18n.py`, `src/ui_render.py`, `static/`, and `scripts/test_phase05.py` are updated on this branch only). Pushing this branch does
> **not** deploy Render. Full results: **`docs/phases/20_langgraph_multimodal_android_prototype.md`**.
>
> * **Default test UI — HTML Phone Mode (owner decision 2026-12-22):**
>   * The Android emulator (`saurara`, `9.7 GB`) and Android build outputs were deleted, reclaiming **`+10.17 GB`**
>     (Drive D now **`12.74 GB` free**). Root cause of emulator slowness: Intel UHD 620 Vulkan `1.3.215` is below
>     the Android 17 emulator's required `1.3.240`, forcing CPU software rendering.
>   * All day-to-day UI/chat testing now uses **HTML Phone Mode** (`proto_agents/static/index.html`,
>     `/offline-bundle`, phone-frame + Wide View toggle, verified in Playwright with 0 console errors).
>   * **One-command start for next session:**
>     `$env:FASTEMBED_CACHE_PATH = "D:\NGORAG\.cache\fastembed"; D:\NGORAG\.venv-proto\Scripts\python.exe -m uvicorn proto_agents.api:app --host 0.0.0.0 --port 8000`
>     then open **`http://127.0.0.1:8000/`**.
>
> * **Final Android APK rule (owner decision 2026-12-22):**
>   * Tracked Kotlin source (`mobile/`) remains intact. When ready to install on a real phone, build **ONE** clean
>     phone-only APK (`arm64-v8a`), save that single final APK outside `mobile/app/build/`, and clear temporary
>     Gradle/build folders immediately so Drive D stays free.
>
> * **Locked product & UI decisions (updated 2026-12-22 — live in HTML Phone Mode; Android `mobile/` sync pending owner approval):**
>   * **Robolexi:** Female Nigerian lawyer caricature (curled white wig, white bands, green-white-green inner wear,
>     black gown), `"Robolexi"` name label attached below portrait, cartoon speech bubbles.
>   * **Startup flow (KONAMI-style studio intro → full-screen onboarding → returning prompt):**
>     * White full-screen `#splashScreen` (`Robolexi`, subtitle, `"Developed by"`, **JJMB Data Science Hub** above
>       **Impact Mosaic**, 7 s auto-advance + `"Tap to continue"`, reduced-motion safe, DRAC footer).
>     * First run shows full-screen **Step 1 of 2 — Choose your language** (`EN / PCM / HA / IG / YO`) and
>       **Step 2 of 2 — Optional name** (`_clean_user_name()` filter, *"Skip / Stay anonymous"*), with **no bottom
>       tabs or composer** until complete.
>     * Returning runs remember language + optional name **only on this device** (`localStorage`, never shared,
>       honestly stated in onboarding + About privacy note) and ask *"Continue as {name}?"* and
>       *"Continue with {lang}?"* with buttons to switch name or language.
>   * **Main app shell (Option A) & Chat/Settings cleanup:** Opens straight into Chat with bottom tabs
>     (`Chat | About | Help & NGOs | Settings`) and a *"Browse Help & NGOs"* button inside Robolexi's greeting.
>     Language chips removed from top of Chat (replaced by a clickable active-language pill jumping to Settings)
>     and `New chat` moved exclusively into Chat (keeps current language & name, never bounces back to the intro).
>     25-reply soft reminder + 50-reply hard cap with `Copy last answer`, explicit green Online / amber
>     **Offline mode (limited features)** banner.
>   * **Full 5-language localization (`proto_agents/static/i18n.json`):** `111` UI keys across `en/pcm/ha/ig/yo`
>     (cached offline) + natural translations (`location`, `disability_focus`, `description`) for all **21** NGOs
>     (keeping org names, phone numbers, emails, and websites verbatim); backend `graph.py` notices, clarify,
>     refusal, cite-warning, and news notices also localized. Official Nigerian law excerpts stay verbatim in English.
>     Honest note shown whenever a non-English language is active (not yet native-speaker reviewed). Fixed
>     multi-number `tel:` links (JONAPWD/CCD) and localized screen-reader region labels + `<html lang>` + voice/mic
>     locale hints.
>   * **Branding & About tab:** **JJMB Data Science Hub** logo placed **ABOVE** **Impact Mosaic** Nigeria disability
>     unity emblem (collaboration). Soft Streamlit wheelchair-basketball watermark (`Onwuka Glory, Wikimedia Commons,
>     CC BY 4.0`, automatically hidden in High-Contrast mode). **About** tab placed right next to **Chat** featuring
>     **Jerry Zachary Bannister** (bundled GitHub `@batestguy` photo, *"Wheelchair user • Statistician, Data Scientist
>     & ML Builder"*, *"Built to assist disabled Nigerians"*), links to GitHub (`https://github.com/batestguy`),
>     Flutterwave (`https://flutterwave.com/donate/gmyzcbwwzafs`), and email (`batesthommie@gmail.com`).
>   * **Helpline invariant:** DRAC Toll-Free `08000-3000-100` ONLY, pinned on top; removed WhatsApp `08000-3000-10`
>     absent everywhere.
>
> * **Backend (6-node LangGraph + DeepSeek `deepseek-flash`):**
>   * Drive D isolated Python env (`D:\NGORAG\.venv-proto`) + local **FAISS** index (2,355 corpus v3 chunks, `dim=384`,
>     `sha=1f1f8c083a24…`; `[Act cl. 29]` cosine `0.6650`; direct ONNX vs FastEmbed cosine `1.0`).
>   * Intake + Supervisor + Legal Agent (5 languages `en/pcm/ha/ig/yo` with verbatim English citation tags & honest
>     AI-translation notice) + NGO Agent (DRAC `08000-3000-100` first) + separate **$0 Google News RSS Recent Cases
>     & News Agent** (`proto_agents/case_news.py`, Africa/Nigeria disability rulings, strictly isolated from statutory
>     answer, mechanical `[Web N]` fail-closed verifier) + Safety & Citation Verifier.
>
> * **Verified checks:** `proto_agents/test_proto.py` ALL PASS (0 API calls); `smoke_deepseek.py --live-deepseek` PASS
>   (6 calls incl. live vision repair retry & Hausa); live 6th-agent test PASS (2 calls, 5 trusted outlets, statutory
>   agent cleanly refused); Playwright HTML Phone Mode check PASS (0 console errors); earlier Android unit tests +
>   live `saurara` emulator online & offline (`offline-hybrid` / portable SQLite keyword fallback + ONNX Runtime
>   `1.32.0`) checks PASS; all 6 existing `drlca-rag` suites PASS.
>
> * **Streamlit web app polished + DeepSeek + 10-chat Flutterwave gate (2026-12-22, on `proto/langgraph-mobile` only; `main`/Render untouched):**
>   * **Run locally:** `C:\conda-envs\drlca-rag\python.exe -m streamlit run app.py --server.port 8501` → **`http://127.0.0.1:8501/`**.
>   * **Added:** stdlib-only DeepSeek (`deepseek-flash`) alongside Gemini free tier in `src/rag.py` (zero new pip packages; `C:\conda-envs\drlca-rag` untouched), server-wide daily cap (`DRLCA_DEEPSEEK_DAILY_CAP`, default `100`), 5 languages (`en/pcm/ha/ig/yo`) + all 21 NGOs translated via `translate_ngo_row()` (org names & phones verbatim), 3 tabs (`Chat | Help & NGOs | About & Support`), `✚ New chat` inside Chat, Robolexi welcome card + **JJMB** above **Impact Mosaic** + Jerry's photo & links, and a **10-chat session limit** (`DRLCA_FREE_CHAT_LIMIT`, default `10`) prompting **Flutterwave** support (`https://flutterwave.com/donate/gmyzcbwwzafs`) with optional `DRLCA_SUPPORTER_CODE` unlock.
>   * **Verified:** all 6 `drlca-rag` suites PASS (`test_phase05` **`219` asserts**), `proto_agents/test_proto.py` ALL PASS (0 paid API calls), Playwright live Streamlit check **0 console errors**.
>
> * **Final phone-only Android APK built & saved (2026-12-22):**
>   * Synced full HTML Phone Mode UX into `mobile/`: 7 s white studio splash (`JJMB` above `Impact Mosaic`),
>     full-screen first-run onboarding (`EN/PCM/HA/IG/YO` + optional name), returning-user confirmation saved
>     device-only (`SharedPreferences`), shared `assets/i18n.json` (`111` UI keys + `21` NGO translations, org
>     names & phones verbatim), active-language pill + `New chat` inside Chat (keeps language & name),
>     *"Browse Help & NGOs"* greeting button, clean `**bold**` rendering, multi-number `tel:` fix
>     (`firstDialablePhone()`), and `arm64-v8a` phone-only packaging (`versionName = 1.0.0`).
>   * **Saved install file (gitignored):** `D:\NGORAG\releases\Robolexi-phone-arm64.apk` (**`121.54 MB`**,
>     `arm64-v8a` only — down from `164.10 MB`; bundles offline SQLite FTS5 + ONNX `bge-small-en-v1.5`
>     search + 21 verified NGOs + 5-language `i18n.json`).
>   * **Portrait v2 retry:** `image-generator` returned HTTP 503 capacity error again on 2026-12-22, so the
>     build uses the existing approved Robolexi portrait.
>
> * **Open next steps:**
>   1. **Physical Android phone test:** copy `D:\NGORAG\releases\Robolexi-phone-arm64.apk` onto a phone and verify
>      install, offline hybrid search, camera/mic voice packs, and TalkBack.
>   2. **Live Streamlit `main` release:** Streamlit polish + 5 languages + 21 NGO translations + DeepSeek +
>      10-chat Flutterwave gate ported to `main` (keeping corpus v2 on `main` until Accessibility Regulations
>      2023 clears its final AI check). Set `DEEPSEEK_API_KEY` and optional `DRLCA_SUPPORTER_CODE` on Render if
>      enabling DeepSeek live.
>   3. **Remaining unproven checks:** live DeepSeek turns in Pidgin/Igbo/Yorùbá, native-speaker translation
>      review, and retrying Robolexi portrait v2 when image capacity returns.
>
> * Existing `2026-10-25` H8 / H6-S / H7 items remain active below.

---

> **■■ 2026-10-25: READ THIS BLOCK FIRST ■■**
>
> **Live: `main` = `7e778b8` (PR #24, README badges; before it `8c4665d` (PR #23, the README demo with the AI answer, 2026-10-25); PR #22 `36e5107` came before it.** PR #24
> (README badges + author) is merged, and `main` is merged into this branch.
> PR #21 (`6ee7978`) went
> live earlier the same day. Both live checks were page loads only, so no question was asked and no telemetry was
> written. **Quota 2026-10-25: 1 call** (`gemini-2.5-flash`, the README demo's AI answer;
> PR #23). Its answer cache lives in the worktree, which is gitignored.
>
> **H8a.5 is now DONE (reviewed 2026-10-25).** The 2026-10-23 session had committed it and stopped before the reviewer
> pass and the doc close-out. The four commits on `phase11/h8a-accessregs` are **local only (branch 4 ahead of origin)**:
> * `5595763` held-out opt-out flags (`eval_heldout --no-test`, `eval_chat --dev-only`; defaults unchanged);
> * `09e38c1` `CORPUS_VERSION = "v3"`; harnesses take the version budget; v2-only harnesses pinned to v2;
> * `8d56ba0` H6 review pack regenerated on v3 (F10); the v2 sheet kept as `docs/review/h6_review_sheet_v2_2026-10-21.*`;
> * `aeb317f` `scripts/baseline_v3_2026-10-23.txt` (now with an ERRATA block from the review).
>
> **Baseline headline (as the file states it; unreviewed):** existing law identical on v3 (frozen-10 0.734, dev 0.613);
> accessregs-dev2 0.800; test2/test3 *cited* from `h8aR_blind`, not re-run; `test` not scored; 0 false refusals
> everywhere; calibrate 0/212; suites 03/04/09_ops ALL PASS, 05 193/193. Reported, not gated: off-corpus answered
> 13 → 14/17 (OFF12, v3 bridge suspected, undiagnosed); dev strict@3 0.373 → 0.353 and MRR(shown) 0.428 → 0.399;
> chat_dev r@3 drops as Regs chunks enter the pool top; eval_phase06 reverse_rel 0.667 → 0.630.
>
> **HELPLINE (closed 2026-10-25):** the owner removed the unverified WhatsApp `08000-3000-10`, so it is toll-free only
> now. Banner-skipping slices use `ngo.N_HELPLINES`. Three AI answers recorded in Sep/Oct still quote the old
> refusal text with WhatsApp inside the H6 sheet. They are records, so leave them unaltered. **Open retrieval
> miss** found while recording the demo: "Can my employer refuse to hire me because I'm blind?" returns
> Constitution s. 5/s. 1, not Act cl. 29 ("denied employment" works). It is a vocabulary gap (hire/blind). A candidate
> dev question needs a pre-declared gate, and `SYNONYMS` must not be edited casually.
>
> **OWNER RULE 2026-10-25: zero cost, self-review first.** Paid or recruited reviewers (legal H6, language H5b, AT users)
> wait for grant funding (phase F). Self-review gates replace them, honestly labelled "not reviewed by a lawyer". Full
> text and the new order: `docs/phases/19_zero_cost_self_review.md`. It is also an invariant in `CLAUDE.md`.
>
> **Next, in this order (all $0):**
> 1. ~~Reviewer pass on H8a.5~~ **DONE 2026-10-25**: ship to next step; review fixes committed; branch pushed. Open:
>    OFF12 is answered on v3 (pinned by `off12-v3-characterised-answered`), so diagnose the v3 bridge terms (zero quota).
> 2. ~~H6-S.1~~ **LIVE** (PR #21 → `6ee7978`): the notice, the HA/IG/YO notice, the language switcher and the HC fixes.
>    `main` is merged back into `phase11/h8a-accessregs` (conflicts resolved: the AI expander keeps both captions;
>    test_phase05 212/212). **H8a.7 must still re-run the browser matrix on the merged branch** (v3 + switcher).
> 3. ~~H6-S.2~~ **PASS 2026-10-25** (`f7e02b2`): the audit is in CI. The note gained its missing `[Regs general]` tags.
>    **Owner:** keep or drop "subsidiary legislation with legal force", which no source states (listed UNTRACEABLE).
> 4. **On/after 2026-10-28: H7 week-1 read** (discount the 4 smoke ids below).
> 5. **H6-S.3** agent self-review of the H6 sheet, harmful-first, with a quote for each verdict.
> 6. **Owner: book free quota days for H8a.6** (~30 calls, one clean day, no `--failover`). Then H8a.7 merge on the
>    owner's word.
> 7. H9a if approved. H5b is deferred to F2.
>
> **Still open:** owner: approve H9a and decide on `via=suggestion`; is `test` still clean?; are the demo GIF and LinkedIn still wanted? `k_by_doc` (used only by R-b) is undecided. Agent, small: NVDA
> listen-through, `heading-order`, Cedar RECHECK, Streamlit 1.66 `aria-expanded`. `scripts/eval_tmp.json` (untracked,
> 2026-09-20) is a stale scratch output; leave it or delete it, but never commit it.
>
> The 2026-10-23 block moved to `docs/history/handoff_history.md`.

---

Older blocks (2026-09-10 → 2026-10-22) moved verbatim to `docs/history/handoff_history.md` by H8c on 2026-10-22.
Durable rules live in `CLAUDE.md` and `.claude/rules/*.md`; current state in `STATUS.md`.

## Standing facts (still true 2026-10-22)

- **Render CLI:** `%LOCALAPPDATA%/Programs/render-cli/render.exe` (v2.28.0, logged in). Signal read:
  `render logs -r srv-dah26opt0dsc73e9a350 --text DRLCA_SIGNAL --limit 100 --direction backward -o text --confirm`.
  The log API returns transient 503s; retry after ~30 s.
- **Held-out state:** `test2` clean. `test` cleanliness is the owner's open decision. Unread blind sets:
  `data/eval/offtopic_h4.json` (all), the `pidgin_test` half of `data/eval/pidgin_h5a.json`.
- **Telemetry ids to discount** in the week-1 read: `b9be6975e327`, `7cba04a4cbd6`, `6c1d650bf360`, `cf37bfd78551`.
- **H5b design notes** (calls per question = 3, mask tags/helplines before translate-out, fail closed) are in the
  2026-10-18 block of `docs/history/handoff_history.md`.
- Writing text with `\r` or other control characters: use the Edit tool, not a heredoc.
