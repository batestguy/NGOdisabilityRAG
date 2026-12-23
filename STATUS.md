# STATUS — current state (updated 2026-12-23)

Current state only. Replace lines; do not append history. Dated history to 2026-10-22:
`docs/history/status_history.md`. Phase records: `docs/phases/`. Narrative: `LEARNING_JOURNAL.md`.

## Live

- **https://ngodisabilityrag.onrender.com** (Render free, `srv-dah26opt0dsc73e9a350`), deploying Streamlit polish
  update (2026-12-22): 3 tabs (`Chat | Help & NGOs | About & Support`), Robolexi welcome card with **JJMB Data
  Science Hub** above **Impact Mosaic**, creator bio/photo/links, 5 interface languages (`en/pcm/ha/ig/yo`) + all
  21 NGO descriptions translated via `static/i18n.json` (org names & phones verbatim), stdlib-only DeepSeek
  (`deepseek-flash`) alongside Gemini free tier (`DRLCA_DEEPSEEK_DAILY_CAP`, default `100`), safe single-number
  `tel:` links, and a 10-chat session limit (`DRLCA_FREE_CHAT_LIMIT`, default `10`) with Flutterwave support link
  and optional `DRLCA_SUPPORTER_CODE`. `requirements.txt` unchanged (zero new packages).
- Multi-turn chat; helplines first on the page and on every turn (DRAC Toll-Free `08000-3000-100` only); offline
  by default; AI expander opt-in, default OFF (`cite-strict-v3` / `chat-cite-strict-v2`).
- Corpus v2 (Act gazette-OCR, clause-aligned, cl.1/12/20 corrections signed; Constitution; Factsheet).
  Retrieval `k=4/doc, top_n=12`, hand `SYNONYMS` + OOV bridge, `MIN_SCORE = 0.10`.
- **Android phone app (`Robolexi-phone-arm64.apk`)** remains on separate branch `proto/langgraph-mobile`
  (with corpus v3 Accessibility Regulations 2023 + offline SQLite FTS5 / ONNX vector search).
- NGO directory: 20 verified orgs, 6 zones, filter/sort (H3). Cedar Foundation = RECHECK (website blank).
- Accessibility: WCAG 2.2 AA audit (H2) + leftovers fixed (skip link, landmarks, native route radio,
  single-name slider, read-aloud follows NGO filter). Axe WCAG 0 except one Streamlit-internal node.
- H7 counts-only "Was this answer helpful?" signal in Render logs (`DRLCA_SIGNAL`).
- CI: `.github/workflows/offline-suites.yml` on every PR and push.

## Numbers (current)

- Retrieval (`scripts/baseline_phaseE_2026-09-24.txt`): recall_strict frozen-10 0.734 · dev 0.613 ·
  test 0.647 · test2 0.629. False refusals 0 on every set. `calibrate_refusal` 0/212.
- Generation (Phase G, 2026-10-15): judge 23/23, G4 0 cross-turn drift, G6 10/10 answered, 0 fabricated tags.
- Suites (2026-10-22): `test_phase03` matrix 24/24 + statics 16/16 · `test_phase04` ALL PASS ·
  `test_phase05` 179/179 · `test_phase09_ops` ALL PASS · `import app` + `import ui_render` OK.
- UI code: `app.py` (run / render_turn / replay_turn / history / banner / loaders) 1,352 lines +
  `src/ui_render.py` (shared render helpers, re-exported by `app`) 437 lines (H8b).

## Open

- **Queued: two demo videos (`docs/demo_videos_plan.md`, 2026-12-22)** — DONE 2026-12-23: both 9:16 videos (`Robolexi_Mobile_Phone_Demo_9x16.mp4` + `DRLCA_Streamlit_Web_Demo_9x16.mp4` + `.srt`) mastered in `releases/` and published on GitHub Release `v2.1.0` alongside `Robolexi-phone-arm64.apk`; compact previews (`docs/media/demo.mp4`, `demo_mobile.mp4`, `demo.gif`, `showcase_*.jpg`) committed.
- **Active: H8 — `docs/phases/17_h8_corpus_expansion.md`.** H8c (doc slimming) DONE on
  `phase11/h8c-docs`; H8b (render helpers → `src/ui_render.py`) DONE on `phase11/h8b-split`, not
  merged, reviewer pending; next H8a (new legal source; H8a.0 dossier first).
- **H7 week-1 read on/after 2026-10-28** (command in `HANDOFF.md`; discount 4 smoke ids).
- **Owner:** is `test` still clean? · send the H6 review sheet (`docs/review/h6_review_sheet.md`) to a
  legal reviewer · H5b needs 2 quota days (~45 calls) + native Yoruba/Hausa/Igbo checkers · H8a source pick.
- **Deferred:** NGO directory growth past 20 (no Facebook route). Old owner items (demo GIF encode, LinkedIn) are in `docs/history/status_history.md`; still wanted?
- **Small:** NVDA listen-through of radio + skip link · best-practice `heading-order` (H1 → H3) ·
  Cedar RECHECK · Streamlit 1.66 bump (`aria-expanded` migration).
- **Unmerged docs branches** (merging redeploys; bundle with the next code merge):
  `phase11/docs-a11y-deploy` (`2325e29`, includes the H8 playbook), `phase11/h8c-docs`.
- **Unmerged code branch:** `phase11/h8b-split` (stacks on the docs branches; H8b, no behaviour change).
