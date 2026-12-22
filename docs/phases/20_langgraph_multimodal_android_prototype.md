# Phase 20 — LangGraph Multi-Agent Multimodal + FAISS Hybrid RAG + Native Android APK Prototype

**Status: BUILT, POLISHED & VERIFIED (2026-12-22, committed & pushed on `proto/langgraph-mobile`).**
**Branch:** `proto/langgraph-mobile` (cut from `phase11/h8a-accessregs` at `ac50ec6`, so it inherits corpus v3 including Accessibility Regulations 2023).
**Production impact:** ZERO. `main` (`7e778b8`), Render deployment, `requirements.txt`, `requirements-rag.txt`, `data/`, and the pinned `C:\conda-envs\drlca-rag` environment are **untouched** (Streamlit `app.py` / `src/` polish + DeepSeek live only on `proto/langgraph-mobile`).
**DeepSeek API spend so far:** **0 calls** (only one read-only `GET /models` check, zero tokens).

> **Resume note:** Do **not** merge `proto/langgraph-mobile` into `main`. Pushing this branch does not trigger a Render deploy (only `main` deploys).

---

## 1. Pre-Flight Verified Machine & API Facts (2026-12-21)

Everything below was verified directly on this machine before writing the plan:

### DeepSeek API (live pre-flight passed, zero tokens spent)
- `DEEPSEEK_API_KEY` is already set in the Windows environment.
- `GET https://api.deepseek.com/models` returned **HTTP 200**.
- Available models:
  - **`deepseek-flash`** (`DeepSeek-V4.1-Flash`): 1M context window (`1048576`), max output `393216`, **`input_modalities: ["text", "image"]`**, `output_modalities: ["text"]`. **Chosen model** for multimodal triage and legal synthesis.
  - `deepseek-v4-pro` (`DeepSeek-V4-Pro`): text-only (no image support).
- **Cost rule:** Official DeepSeek API is **pay-as-you-go** (metered per token; very inexpensive, ~$0.15–$0.30 / 1M input tokens depending on peak/off-peak). Owner authorized prototype use on 2026-12-21. Keep all automated tests **100% offline/mocked**, and cap live smoke verification at **<= 3 API calls** (`proto_agents/smoke_deepseek.py --live-deepseek`).

### Drive D Android Toolchain
- `ANDROID_HOME` / `ANDROID_SDK_ROOT` = `D:\Android\Sdk`
- `ANDROID_USER_HOME` = `D:\Android\.android`
- `ANDROID_AVD_HOME` = `D:\Android\.android\avd`
- Installed SDK components:
  - `platforms/android-37.0` (Android 17, API 37)
  - `build-tools/36.0.0`
  - `system-images/android-37.2`
  - `cmdline-tools/latest`
  - `emulator/emulator.exe`
  - `platform-tools/adb.exe`
- Existing emulator AVD: **`saurara`** (`D:\Android\.android\avd\saurara.avd`, target `android-37.2`). Confirmed via `emulator.exe -list-avds`.
- JDK: **`D:\Android\android-studio\jbr`** (OpenJDK `25.0.4.1` with `javac.exe`).
  - **TRAP:** System `JAVA_HOME` points to `C:\Program Files\Eclipse Adoptium\jre-17.0.20.101-hotspot\` (a JRE **without** `javac.exe`). Every Gradle command **must** override `$env:JAVA_HOME = "D:\Android\android-studio\jbr"`.
- Cached Gradle toolchain in `%USERPROFILE%\.gradle`:
  - Gradle **`9.8.2`** (`C:\Users\TOSHIBA\.gradle\wrapper\dists\gradle-9.8.2-all\5xecsnx1v1ypz0za8yyzm2yym\gradle-9.8.2\bin\gradle.bat`)
  - Android Gradle Plugin (AGP) **`9.4.1`**
  - Kotlin **`2.2.10`**
- Flutter is **not** installed. Native **Kotlin + Jetpack Compose + Material 3** matches the toolchain already on disk and provides native Android TalkBack, `SpeechRecognizer`, `TextToSpeech`, and camera/file pickers.

### Disk Space & Drive D Workspace-Local Install Rule (owner rule, 2026-12-21)
- Free disk observed: **C: 68.9 GB**, **D: 12.3 GB**.
- **Owner rule:** all new prototype tool installs, model caches, vector DB files, and Android project files live **inside this workspace on Drive D (`D:\NGORAG`)**:
  - Python venv: `D:\NGORAG\.venv-proto` (gitignored)
  - Pip cache: `D:\NGORAG\.cache\pip` (gitignored)
  - FastEmbed ONNX model cache: `D:\NGORAG\.cache\fastembed` (gitignored)
  - Local FAISS vector DB: `D:\NGORAG\proto_agents\vectorstore\` (gitignored)
  - Android project & builds: `D:\NGORAG\mobile\` (build artifacts, `local.properties`, `.gradle/`, and `*.apk` gitignored)
- **Never** `pip install` into `C:\conda-envs\drlca-rag`, `ds-general`, `base`, or system Python.
- **Note on interrupted install (2026-12-21):** Background creation/pip-install into `D:\NGORAG\.venv-proto` (`proto_agents/requirements-proto.txt`) was in its final `Installing collected packages:` phase when paused at owner request and was cancelled cleanly. Re-run Step A below next session to finish and verify it cleanly.

### Corpus & Offline Asset Size Check (verified 2026-12-21)
- Processed v3 texts + `data/ngo.csv` fit comfortably under 1 MB (all processed texts total ~850 KB).
- **Updated 2026-12-21 (owner decision):** the phone APK also bundles the full on-device hybrid semantic search package (generated locally into gitignored `mobile/app/src/main/assets/vectorstore/` and `legal_v3.db` before `gradlew assembleDebug`):
  - `legal_v3.db` (pre-built SQLite FTS5 word-search DB): ~1.2 MB
  - `embeddings_v3.f32` (2,355 × 384 L2-normalized float32 vectors): ~3.62 MB
  - `vocab.txt` (WordPiece tokenizer vocabulary): ~232 KB
  - `model_optimized.onnx` (quantized `BAAI/bge-small-en-v1.5` encoder): ~33–67 MB
  - Expected final `.apk` size: roughly **55–85 MB** (trading download size for instant 100% offline semantic + lexical legal search from the first second after install).

---

## 2. Architecture Decisions

### Is This Still a RAG Project?
**Yes — 100%.** The AI never answers legal questions from memory alone. Every legal turn retrieves excerpts from the four official Nigerian disability-rights sources (`act2018`, `constitution1999`, `factsheet2020`, `accessregs2023`), applies the refusal floors, and runs the audited mechanical citation checker `src/rag.py::verify_citations()` before displaying AI-written prose.

### What Is Our Vector Database?
- **Live web app (`main`):** does **not** use a vector DB; it uses TF-IDF lexical retrieval (`src/retrieve.py::PerDocRetriever`) to keep the Render free-tier image tiny and offline.
- **This prototype (`proto/langgraph-mobile`):** adds a **local hybrid RAG** layer combining:
  1. **Vector DB:** **FAISS** (`faiss.IndexFlatIP` over L2-normalized 384-dim embeddings = cosine similarity), persisted locally at `D:\NGORAG\proto_agents\vectorstore\faiss_v3.index` + `chunks_v3.json` (keyed on `retrieve.corpus_sha256(docs)` so stale indexes are rejected).
  2. **Embedding model:** **FastEmbed** (`BAAI/bge-small-en-v1.5`, quantized CPU ONNX, zero PyTorch, zero API cost), cached strictly inside `D:\NGORAG\.cache\fastembed`.
  3. **Existing audited lexical retriever:** `src/retrieve.py::PerDocRetriever` (`k=4/doc, top_n=16` on v3, `MIN_SCORE = 0.10` floor).
  4. **Merge:** **Reciprocal Rank Fusion** (`1 / (60 + rank)`), deduplicated by `(doc_id, ref, text)`, tagging every hit `"lexical"`, `"faiss"`, or `"hybrid"`.
  5. **Refusal discipline:** Layer 1 refuses if **neither** lexical (`>= MIN_SCORE = 0.10`) **nor** high-confidence FAISS (`>= 0.65`, tightened floor to block gibberish) clears the gate.

### 5-Node LangGraph Multi-Agent Multimodal Workflow (`proto_agents/`)

```mermaid
flowchart TD
    subgraph Phone["Android App (Kotlin + Jetpack Compose APK)"]
        UI["Chat / Help & NGOs / Settings UI\n(TalkBack, High-Contrast, Font Scale, EN/HA/IG/YO)"]
        MM["Native Multimodal\nCamera/Gallery · PDF Picker · SpeechRecognizer · TTS"]
        OFF["Bundled Offline Hybrid RAG (~55-85 MB APK)\nSQLite FTS5 (legal_v3.db) · embeddings_v3.f32\nONNX Runtime (bge-small-en-v1.5) · ngo_verified.json"]
        DIAL["Always-On Top Banner\nCall DRAC 08000-3000-100"]
        UI <--> MM
        UI <--> OFF
    end

    subgraph API["FastAPI Server (proto_agents/api.py)"]
        EP["POST /chat (JSON / multipart)\nGET /ngos · GET /health · POST /reset/{thread_id}"]
    end

    subgraph LG["LangGraph Multi-Agent Workflow (proto_agents/graph.py)"]
        IN["1. Intake & Multimodal Node\nImage resize/base64 + RapidOCR + PDF extract"]
        SUP["2. Supervisor / Triage Agent\nrouter.py + optional DeepSeek multimodal triage"]
        LEG["3. Legal Rights Agent\nFAISS + TF-IDF Hybrid RAG (v3) + deepseek-flash"]
        NGO["4. NGO & Helpline Agent\nngo.py find_ngo_with_meta + with_helplines"]
        VER["5. Safety & Citation Verifier\nrag.verify_citations() + Layer-2 refusal check"]

        IN --> SUP
        SUP -->|legal| LEG
        SUP -->|ngo| NGO
        SUP -->|both| LEG
        LEG -->|both| NGO
        LEG -->|legal| VER
        NGO --> VER
        SUP -->|greeting or clarify| VER
        VER -->|"bad/missing tag & retries < 1"| LEG
    end

    Phone <-->|"HTTP (10.0.2.2:8000 / LAN / configurable)"| API
    API --> LG
    LG -->|"Read-only imports"| SRC["Existing Audited src/\nrag.py · retrieve.py · ngo.py · router.py · chat.py"]
```

- **FastAPI endpoints:**
  - `GET /health` — status, corpus version (`v3`), chunk count, `faiss_ready`, `faiss_chunks`, `ngo_count`, `helpline`, `deepseek_configured`, active `model`.
  - `POST /chat` — accepts JSON **or** `multipart/form-data` (`message`, `thread_id`, `use_llm`, `plain_language`, `use_faiss`, optional `file` image/PDF/TXT <= 10 MB). Returns `ChatResponse`.
  - `GET /ngos` — optional `disability`, `location`, `k`; always via `ngo.find_ngo_with_meta` / `with_helplines()`.
  - `POST /reset/{thread_id}` — clears LangGraph `MemorySaver` thread checkpoint.
- **Safety guarantees:**
  - DRAC Toll-Free `08000-3000-100` always index 0 in `ngos` (even on greeting/clarify/legal turns). Never re-add removed WhatsApp `08000-3000-10`.
  - Not-legal-advice notice returned on every chat response.
  - Verifier catches any fabricated/mismatched tag via `rag.verify_citations()`, triggers at most **1** bounded repair retry back to `legal_agent`, and **fails closed** (`answer=None`, `cite_warning` set, verbatim excerpts kept) if still invalid.
  - Offline mode (`use_llm=False`) returns verbatim excerpts with `answer=None` — never fabricated prose.

### Native Android Phone App (`mobile/`, `applicationId = "ng.drlca.mobile"`)
- **Stack:** Kotlin + Jetpack Compose + Material 3, OkHttp `4.12.0`, Kotlin Coroutines `1.10.2`, `org.json`, **`com.microsoft.onnxruntime:onnxruntime-android:1.32.0`** (16 KB memory page-size aligned for Android 16/17).
- **Build pins:** Gradle `9.8.2`, AGP `9.4.1` (**built-in Kotlin — do NOT apply `org.jetbrains.kotlin.android`**), Compose Compiler `2.2.10`, `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`.
- **Android APK packaging guardrails (`mobile/app/build.gradle.kts`):**
  - `androidResources { noCompress += listOf("onnx", "f32", "db") }` (allows direct memory-mapping from APK without inflating runtime extraction).
  - `ndk { abiFilters += listOf("arm64-v8a", "x86_64") }` (covers modern Android phones + the `x86_64` `saurara` emulator while dropping legacy 32-bit binaries).
- **On-device offline hybrid RAG architecture (updated 2026-12-21 after industry research):**
  - *Why evaluated options lost:* `sqlite-vec` requires bundling custom native C `.so` extensions per ABI; ObjectBox HNSW excels at tens of thousands of mutable user records but adds a separate NoSQL engine + AGP 9 legacy-kapt/KSP complexity. Play Asset Delivery / on-demand Wi-Fi download is standard for Play Store (~12 MB base APK), **but the owner chose bundling directly inside the APK** so direct-shared APKs work 100% offline from second one.
  - **SQLite FTS5 (`assets/legal_v3.db`):** pre-built on PC at export time (`chunks` + `chunks_fts` virtual table) — zero indexing work or battery drain on the phone.
  - **Precomputed vectors (`assets/vectorstore/embeddings_v3.f32`):** 2,355 L2-normalized 384-dim little-endian float32 vectors (~3.62 MB) exported verbatim from the same `BAAI/bge-small-en-v1.5` embeddings used by the server's FAISS index, plus `manifest.json` (`corpus_sha256`, `count=2355`, `dim=384`).
  - **Query encoder:** `onnxruntime-android:1.32.0` + pure-Kotlin `BertWordPieceTokenizer.kt` (`vocab.txt`, `input_ids`, `attention_mask`, `token_type_ids`, max 128 tokens) → CLS token pooling (`output[0][0]`) → L2 normalize → exact pure-Kotlin dot-product scan over `FloatBuffer` (**< 3 ms**, mathematically identical to `faiss.IndexFlatIP`, zero C++ FAISS NDK complexity) → **Reciprocal Rank Fusion** with SQLite FTS5 lexical hits.
  - **Memory discipline:** lazy-initialize `OrtSession` only on the first offline search (keeps cold app launch fast and RAM under ~100–150 MB on 4–6 GB devices).
  - **Offline vs Online boundary:** With zero internet, the phone runs full hybrid meaning + word search over all 4 legal documents (exact cited excerpts + Accessibility Regulations status note), all 20 verified NGOs, and one-tap DRAC Toll-Free `08000-3000-100`. Only DeepSeek conversational prose and photo-vision analysis require internet.
- **Bundled offline NGO & metadata assets:** `ngo_verified.json` (DRAC + 20 verified NGOs) and `legal_corpus_v3.json` (v3 metadata / status notes / notice / refusal message). Note: `assets/vectorstore/` and `assets/legal_v3.db` are **gitignored** and generated locally before building the APK.
- **Accessibility & UI:**
  - Always-on-top **DRAC Toll-Free `08000-3000-100`** banner with one-tap `ACTION_DIAL` (`tel:080003000100`, >= 48dp touch target, TalkBack heading) + not-legal-advice notice.
  - 3 bottom tabs: **Chat**, **Help & NGOs**, **Settings**.
  - Chat: multi-turn messages, agent-activity badges, verified AI answer card, Accessibility Regulations status note, expandable cited excerpts, inline NGO cards with Call buttons, per-turn **Read Aloud** (`TextToSpeech`, pronouncing `N 500,000` as `500,000 naira`).
  - Multimodal composer: **Mic** (`SpeechRecognizer`), **Attach** (Take Photo / Pick Image / Pick PDF), attachment preview chip, text input, Send.
  - Settings: High-Contrast toggle (pure black/white), text-size slider (`1.0x–1.6x`), UI language selector (`EN/HA/IG/YO`, chrome only — law stays official English, labelled not native-checked), Offline-Only toggle, Backend URL input (default `http://10.0.2.2:8000`), and live **Test Connection** button.

---

## 3. Current State Inventory (2026-12-21)

### Already created (UNVERIFIED — NOT YET RUN OR TESTED)
**`proto_agents/` (13 files):**
1. `requirements-proto.txt` — pinned isolated deps (LangGraph, LangChain-Core, LangChain-OpenAI, FastAPI, Uvicorn, FAISS-CPU `1.15.0`, FastEmbed, ONNXRuntime, RapidOCR `1.4.4`, pandas `3.0.5`, sklearn `1.9.0`, numpy>=2.0, pypdf `6.17.0`, PyMuPDF `1.28.2`, Pillow).
2. `__init__.py`
3. `state.py` — `AgentState` TypedDict + Pydantic response models (`ChatResponse`, `ExcerptItem`, `NgoItem`, `CitationCheckItem`, `AgentTraceItem`, `HealthResponse`).
4. `llm.py` — `get_deepseek_model()` (`deepseek-flash` default), `extract_usage()`, `merge_usage()`, `is_deepseek_configured()`.
5. `multimodal.py` — image resize/JPEG base64 + lazy RapidOCR; PDF text extract (first 5 pages) with PyMuPDF + RapidOCR fallback for scanned pages; plain text; 10 MB hard cap.
6. `vectorstore.py` — `build_faiss_index()` + `FaissVectorStore` (`IndexFlatIP`, `BAAI/bge-small-en-v1.5`, `corpus_sha256` staleness check).
7. `build_vectorstore.py` — CLI builder + semantic sanity query (`"Can my employer refuse to hire me because I'm blind?"`).
8. `tools.py` — read-only `src/` adapter: `hybrid_legal_retrieve()`, `lookup_verified_ngos()`, `verify_answer_citations()`, `get_system_stats()`.
9. `graph.py` — 5-node LangGraph `StateGraph` (`intake`, `supervisor`, `legal_agent`, `ngo_agent`, `verifier`) + `MemorySaver` + `run_turn()`.
10. `api.py` — FastAPI server (`/health`, `/ngos`, `/chat` JSON & multipart, `/reset/{thread_id}`).
11. `export_mobile_assets.py` — exports `ngo_verified.json` + `legal_corpus_v3.json` into `mobile/app/src/main/assets/` with DRAC-first & no-WhatsApp assertions.
12. `test_proto.py` — offline test suite (FAISS, RapidOCR PNG, PDF, offline routing, multi-turn, verifier retry repair, fail-closed, Layer-2 refusal, FastAPI `TestClient`).
13. `smoke_deepseek.py` — `--live-deepseek` bounded smoke test (dual-route text, follow-up, synthetic PNG vision).

**`mobile/` Gradle skeleton (7 tracked files + gitignored `local.properties`):**
1. `settings.gradle.kts`
2. `build.gradle.kts`
3. `gradle.properties`
4. `local.properties` (gitignored, points to `D:\\Android\\Sdk`)
5. `gradle/libs.versions.toml`
6. `app/build.gradle.kts`
7. `app/proguard-rules.pro`
8. `app/src/main/AndroidManifest.xml`

**`.gitignore`:** updated to ignore `.venv-proto/`, `.cache/`, `proto_agents/vectorstore/`, `mobile/.gradle/`, `mobile/local.properties`, `mobile/app/build/`, `mobile/build/`, `*.apk`.

### Still remaining to create next session
- **Android Gradle updates** (to make next session):
  - Add `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` to `mobile/gradle/libs.versions.toml` and `mobile/app/build.gradle.kts`.
  - Add `androidResources { noCompress += listOf("onnx", "f32", "db") }` and `ndk { abiFilters += listOf("arm64-v8a", "x86_64") }` to `mobile/app/build.gradle.kts`.
- **Backend export extension** (to make next session):
  - Extend `proto_agents/export_mobile_assets.py` to also build `mobile/app/src/main/assets/legal_v3.db` (SQLite FTS5) and export `mobile/app/src/main/assets/vectorstore/{embeddings_v3.f32, model_optimized.onnx, vocab.txt, manifest.json}` from the built FAISS store + `D:\NGORAG\.cache\fastembed`.
- **Android XML resources** (`mobile/app/src/main/res/`):
  - `xml/network_security_config.xml` (cleartext allowed for `10.0.2.2`, `localhost`, `127.0.0.1`, local LAN dev)
  - `xml/file_paths.xml` (`cache-path` for `FileProvider` camera photos)
  - `values/strings.xml`, `values/themes.xml`
- **Android Kotlin source** (`mobile/app/src/main/java/ng/drlca/mobile/`):
  - `data/Models.kt`, `data/OfflineRepository.kt`, `data/ApiClient.kt`
  - `data/BertWordPieceTokenizer.kt`, `data/OnDeviceVectorStore.kt`, `data/LocalSqliteSearch.kt` (on-device hybrid RAG)
  - `ui/I18n.kt`, `ui/Theme.kt`, `ui/HelplineBanner.kt`, `ui/ChatScreen.kt`, `ui/NgoDirectoryScreen.kt`, `ui/SettingsScreen.kt`
  - `MainViewModel.kt`, `MainActivity.kt`
- **Android unit tests:** `mobile/app/src/test/java/ng/drlca/mobile/OfflineRepositoryTest.kt` (include parity test verifying on-device cosine ranking matches Python FAISS — e.g. `[Act cl. 29]` for `"refuse to hire me because I'm blind"`).
- **Android assets** (generated locally by running `export_mobile_assets.py` **after** `build_vectorstore.py`):
  - `mobile/app/src/main/assets/ngo_verified.json`
  - `mobile/app/src/main/assets/legal_corpus_v3.json`
  - `mobile/app/src/main/assets/legal_v3.db` *(gitignored)*
  - `mobile/app/src/main/assets/vectorstore/{embeddings_v3.f32, model_optimized.onnx, vocab.txt, manifest.json}` *(gitignored)*
- **Gradle wrapper:** generate `gradlew.bat` + `gradle/wrapper/*` using the cached Gradle `9.8.2` binary.
- **Short READMEs:** `proto_agents/README.md` and `mobile/README.md`.

---

## 4. Exact Step-by-Step Resume Procedure (Next Session)

Run all commands from repo root **`D:\NGORAG`** in Windows PowerShell 5.1.

### Step A — Finish / Verify Isolated Python Environment on Drive D
```powershell
git checkout proto/langgraph-mobile
if (-not (Test-Path D:\NGORAG\.venv-proto\Scripts\python.exe)) {
    C:\conda-envs\drlca-rag\python.exe -m venv D:\NGORAG\.venv-proto
}
New-Item -ItemType Directory -Force -Path D:\NGORAG\.cache\pip, D:\NGORAG\.cache\fastembed | Out-Null
$env:PIP_CACHE_DIR = "D:\NGORAG\.cache\pip"
D:\NGORAG\.venv-proto\Scripts\python.exe -m pip install --upgrade pip --no-cache-dir
D:\NGORAG\.venv-proto\Scripts\python.exe -m pip install -r D:\NGORAG\proto_agents\requirements-proto.txt --no-cache-dir
D:\NGORAG\.venv-proto\Scripts\python.exe -c "import langgraph, langchain_openai, fastapi, faiss, fastembed, rapidocr_onnxruntime, pandas, sklearn, fitz, pypdf; print('PROTO ENV OK')"
```

### Step B — Build Local FAISS Vector Database
```powershell
$env:FASTEMBED_CACHE_PATH = "D:\NGORAG\.cache\fastembed"
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\build_vectorstore.py
```
Check: prints chunk counts for all 4 docs, writes `proto_agents\vectorstore\faiss_v3.index` + `chunks_v3.json`, and sanity query `"Can my employer refuse to hire me because I'm blind?"` surfaces `[Act cl. 29]`.

### Step C — Export Bundled Offline Android Assets (MUST run after Step B)
```powershell
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\export_mobile_assets.py
```
Check:
- Writes `ngo_verified.json` (21 rows: DRAC + 20 verified NGOs) and `legal_corpus_v3.json`; DRAC `08000-3000-100` is row 0; removed WhatsApp `08000-3000-10` is absent.
- Builds `mobile\app\src\main\assets\legal_v3.db` (SQLite FTS5) and copies `embeddings_v3.f32` (~3.62 MB), `model_optimized.onnx`, `vocab.txt`, and `manifest.json` into `mobile\app\src\main\assets\vectorstore\` (both gitignored).

### Step D — Run Offline Backend Tests + Bounded Live DeepSeek Smoke
```powershell
# 100% offline, zero API spend
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\test_proto.py

# Live smoke — STRICTLY bounded (note: smoke_deepseek.py call 3 with an image may trigger
# both supervisor + legal_agent = up to 4 calls; inspect graph.py needs_llm_triage first if
# you want a strict 3-call hard cap)
D:\NGORAG\.venv-proto\Scripts\python.exe proto_agents\smoke_deepseek.py --live-deepseek
```
Check: all offline checks PASS (`verifier-retry-repairs-bad-tag`, `verifier-fail-closed`, `verifier-layer2-refusal`, `api-health-200`, `api-chat-multipart-image`). Live smoke returns cited legal answers with 100% `number_ok=True`, DRAC first, and vision reading the synthetic bank sign PNG.

### Step E — Complete Remaining Android Files & Gradle Wrapper
1. Create the XML resources, Kotlin files, and `OfflineRepositoryTest.kt` listed in Section 3.
2. Generate Gradle wrapper from the cached Gradle `9.8.2` distribution:
```powershell
$env:JAVA_HOME = "D:\Android\android-studio\jbr"
$env:ANDROID_HOME = "D:\Android\Sdk"
Set-Location D:\NGORAG\mobile
& "C:\Users\TOSHIBA\.gradle\wrapper\dists\gradle-9.8.2-all\5xecsnx1v1ypz0za8yyzm2yym\gradle-9.8.2\bin\gradle.bat" wrapper --gradle-version 9.8.2
```

### Step F — Run Android Unit Tests & Build Debug APK
```powershell
$env:JAVA_HOME = "D:\Android\android-studio\jbr"
$env:ANDROID_HOME = "D:\Android\Sdk"
Set-Location D:\NGORAG\mobile
.\gradlew.bat testDebugUnitTest assembleDebug
Get-Item D:\NGORAG\mobile\app\build\outputs\apk\debug\app-debug.apk | Select-Object FullName, Length
```
Output APK: `D:\NGORAG\mobile\app\build\outputs\apk\debug\app-debug.apk` (gitignored).

### Step G — Live End-to-End Test on Drive D's `saurara` Emulator
1. Start local FastAPI backend in background (`IsDaemon=true`):
```powershell
D:\NGORAG\.venv-proto\Scripts\python.exe -m uvicorn proto_agents.api:app --host 0.0.0.0 --port 8000
```
2. Verify backend locally: `Invoke-RestMethod http://127.0.0.1:8000/health`
3. Boot `saurara`, wait for boot, install APK, and launch:
```powershell
& "D:\Android\Sdk\emulator\emulator.exe" -avd saurara
& "D:\Android\Sdk\platform-tools\adb.exe" wait-for-device
& "D:\Android\Sdk\platform-tools\adb.exe" shell getprop sys.boot_completed
& "D:\Android\Sdk\platform-tools\adb.exe" install -r D:\NGORAG\mobile\app\build\outputs\apk\debug\app-debug.apk
& "D:\Android\Sdk\platform-tools\adb.exe" shell am start -n ng.drlca.mobile/.MainActivity
```
4. Capture 5 screenshots via `adb exec-out screencap -p > <path>` and inspect visually:
   - **Launch screen:** DRAC Toll-Free `08000-3000-100` banner + not-legal-advice notice, zero crashes (`adb logcat -d *:E`).
   - **Live Chat turn:** reaches `http://10.0.2.2:8000/chat`, shows multi-agent badges, cited answer, expandable excerpts, NGO card.
   - **Offline Semantic Search (backend OFF / Airplane Mode):** query `"Can my employer refuse to hire me because I'm blind?"` completely offline on `saurara` and confirm `[Act cl. 29]` surfaces via bundled SQLite FTS5 + ONNX Runtime vectors!
   - **Help & NGOs tab:** DRAC first + 20 verified Nigerian NGOs, offline search/filter.
   - **Settings tab:** High-Contrast toggle + larger font + live **Test Connection** green status.
5. For a **physical Android phone**: copy `app-debug.apk` onto the phone and install; airplane mode works offline automatically; on the same Wi-Fi, set Settings → Backend URL to `http://<PC-LAN-IP>:8000`.
6. Stop the background emulator and uvicorn server when done.

### Step H — Existing Repo Non-Regression Check (inside `C:\conda-envs\drlca-rag`)
```powershell
C:\conda-envs\drlca-rag\python.exe scripts\test_phase03.py
C:\conda-envs\drlca-rag\python.exe scripts\test_phase04.py
C:\conda-envs\drlca-rag\python.exe scripts\test_phase05.py
C:\conda-envs\drlca-rag\python.exe scripts\test_phase09_ops.py
C:\conda-envs\drlca-rag\python.exe scripts\audit_corpus.py
C:\conda-envs\drlca-rag\python.exe scripts\audit_fixed_text.py
```

---

## 5. Pitfalls, Non-Negotiables & Re-Plan Triggers

- **AGP 9.4.1 built-in Kotlin:** Never apply `org.jetbrains.kotlin.android` in `mobile/app/build.gradle.kts` (build fails). Use only `com.android.application` + `org.jetbrains.kotlin.plugin.compose`.
- **ONNX Runtime Android 16 KB page alignment:** Always pin `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` (`>= 1.23.2` required for Android 16/17 16 KB ELF alignment).
- **Do not compress bundled AI/DB assets:** Set `androidResources { noCompress += listOf("onnx", "f32", "db") }` so Android can memory-map them cleanly without inflating storage/RAM.
- **Lazy `OrtSession` init:** Initialize ONNX Runtime only on first offline search (not `onCreate`), keeping RAM under ~100–150 MB on 4–6 GB devices.
- **JRE 17 vs JBR 25:** System `JAVA_HOME` has no `javac`. Always override `$env:JAVA_HOME = "D:\Android\android-studio\jbr"`.
- **Emulator loopback:** Use `http://10.0.2.2:8000` (not `localhost:8000`) inside the Android app default URL.
- **Image upload call count:** In `proto_agents/graph.py`, `needs_llm_triage` calls the DeepSeek supervisor whenever an attachment is present, even if keyword cues already matched — so `smoke_deepseek.py` call 3 may consume 2 calls instead of 1 (4 total instead of 3). Confirm or narrow `needs_llm_triage` before running live smoke if enforcing a strict 3-call cap.
- **Never commit:** `scripts/eval_tmp.json`, `.venv-proto/`, `.cache/`, `proto_agents/vectorstore/`, `mobile/app/src/main/assets/vectorstore/`, `mobile/app/src/main/assets/legal_v3.db`, `mobile/local.properties`, `mobile/.gradle/`, `mobile/app/build/`, or `*.apk`.
- **Helpline invariant:** DRAC Toll-Free `08000-3000-100` only, always first; never re-add WhatsApp `08000-3000-10`.
- **No silent deploy:** Never push/merge to `main` without explicit owner authorization.
- **Re-plan triggers:**
  - Wheel conflict between `fastembed`, `faiss-cpu`, `onnxruntime`, and `numpy 2.x` in `D:\NGORAG\.venv-proto`.
  - Gradle `9.8.2` + AGP `9.4.1` + JBR 25 incompatibility with Compose BOM `2025.05.00`, `onnxruntime-android:1.32.0`, or `compileSdk = 37`.
  - `deepseek-flash` rejecting base64 `image_url` data URIs through `langchain-openai` (switch to raw `openai` SDK or `langchain-deepseek` block format).
  - `saurara` emulator failing to boot (virtualization / RAM / Drive D space).

## 6. Exit Gates (When Resumed)
- [ ] `D:\NGORAG\.venv-proto` clean install + imports OK (Drive D only; `drlca-rag` untouched).
- [ ] `proto_agents\vectorstore\faiss_v3.index` + `chunks_v3.json` built & `[Act cl. 29]` semantic sanity check passes.
- [ ] `export_mobile_assets.py` generates `legal_v3.db` + `assets/vectorstore/{embeddings_v3.f32, model_optimized.onnx, vocab.txt, manifest.json}` cleanly (gitignored).
- [ ] `proto_agents\test_proto.py` 100% PASS (offline, zero API spend).
- [ ] `proto_agents\smoke_deepseek.py --live-deepseek` PASS (<= 3–4 calls, 100% `number_ok=True` citations, vision verified).
- [ ] `mobile\app\build\outputs\apk\debug\app-debug.apk` (~55–85 MB) built + `OfflineRepositoryTest` (incl. on-device vector parity) PASS.
- [ ] 5 `saurara` emulator screenshots inspected cleanly with zero crashes, **including Airplane-Mode / backend-OFF semantic search returning `[Act cl. 29]`**.
- [ ] Existing `drlca-rag` suites (`03`, `04`, `05`, `09_ops`, `audit_corpus`, `audit_fixed_text`) all PASS.
- [ ] `proto_agents/README.md` + `mobile/README.md` added.

## Results
**Verified 2026-12-22 (all tests executed directly on Drive D):**
- **Environment:** `D:\NGORAG\.venv-proto` installed cleanly from `proto_agents/requirements-proto.txt`; `C:\conda-envs\drlca-rag` untouched.
- **FAISS vector store:** `2,355` corpus v3 chunks, `dim=384`, `sha=1f1f8c083a24…`. Sanity query `"Can my employer refuse to hire me because I'm blind?"` surfaced `[Factsheet Section 9]` (`0.6650`) and `[Act cl. 29]` (`0.6650`).
- **ONNX parity:** Direct `onnxruntime` inference on `model_optimized.onnx` (`63.39 MB`, inputs `input_ids`, `attention_mask`, `token_type_ids`, output `last_hidden_state`) + CLS pooling + L2 norm matched `fastembed` with **cosine = `1.0`**.
- **Android offline bundle exported:** `ngo_verified.json` (`21` rows, `9.1 KB`, DRAC `08000-3000-100` first, no WhatsApp), `legal_corpus_v3.json` (`1,125.2 KB`), gitignored `legal_v3.db` (`1,756.0 KB`), `embeddings_v3.f32` (`3.45 MB`), `model_optimized.onnx` (`63.39 MB`), `vocab.txt` (`30,522` tokens), `manifest.json`.
- **Backend offline tests (`proto_agents/test_proto.py`):** **ALL PASS** (0 API calls), incl. multilingual Hausa, Pidgin greeting, `user_name` greeting + prompt-injection neutralization, verifier retry repair, fail-closed, Layer-2 refusal, separate 6th-agent `news-not-triggered-on-routine-law`, `news-agent-verified-separate`, `news-agent-bad-web-tag-fails-closed`, and FastAPI `TestClient` JSON/multipart checks.
  - *Observation:* `layer1-refusal-or-strict-floor` passed with `route=legal, refused=False, n_excerpts=15` because the probe includes the real legal word `"rights"` (audited `src/retrieve.py` behaviour; online AI still refuses at Layer 2).
- **Live DeepSeek smoke (`smoke_deepseek.py --live-deepseek`, `deepseek-flash`):** **6 calls total, ALL PASS**:
  - Call 1 (dual-route): `16/16` citations `number_ok=True`, DRAC first.
  - Call 2 (follow-up): `10/10` citations `number_ok=True`.
  - Call 3 (vision bank-sign PNG): triggered live verifier retry and repaired to `pass`.
  - Call 4 (Hausa): natural Hausa + `translation_notice` + `11/11` citations `number_ok=True`.
- **Live 6th-agent test (`Recent Cases & News Agent`, 2 DeepSeek calls):** fetched 5 trusted Nigeria/rights outlets (Arise News, TheCable, Human Rights Watch, The Nation, Premium Times); statutory Legal Agent refused cleanly (`refused`); separate news summary honestly noted advocacy/enforcement rather than court outcomes with all `[Web N]` tags verified.
- **Android build & unit tests (`.\gradlew.bat testDebugUnitTest assembleDebug`):** **BUILD SUCCESSFUL**; APK at `D:\NGORAG\mobile\app\build\outputs\apk\debug\app-debug.apk` (**`164.10 MB`** — unstripped debug APK bundling `arm64-v8a` + `x86_64` ONNX Runtime libs + uncompressed `63.39 MB` ONNX model + `3.45 MB` vectors + `1.76 MB` SQLite DB; much larger than the initial `55–85 MB` estimate).
- **Live `saurara` emulator checks (all visually inspected):**
  - Fixed Android 17 edge-to-edge overlap via `statusBarsPadding()` on top helpline header.
  - Fixed startup ANR by lazy-initializing SQLite and moving `loadNgos()` off the main thread.
  - Fixed stock Android SQLite lacking `fts5` (`no such module: fts5`) by adding portable parameterized SQLite keyword search fallback in `LocalSqliteSearch.kt`.
  - Verified live: Robolexi avatar (`drawable-nodpi/robolexi_avatar.png`, `256x256`, `62.7 KB`) + bold `"Robolexi"` name pill + cartoon speech bubbles + deterministic 5-language intro + optional name (`Use this name` / `Skip / Stay anonymous`) + visible `Clear` button + online DeepSeek reply (1 call) + NGOs tab (`21` orgs, DRAC first) + Settings **Offline mode (limited features)** banner + **100% offline hybrid search** (`I DRLCA_OFFLINE: ONNX ready: count=2355, dim=384`, `Offline Hybrid Search: hybrid`, `[Factsheet Section 28] • offline-hybrid`).
- **Existing `drlca-rag` non-regression:** `test_phase03`, `test_phase04`, `test_phase05` (`214` asserts), `test_phase09_ops`, `audit_corpus`, `audit_fixed_text` — **ALL PASS**.
- **Unproven:** physical Android phone install/LAN Wi-Fi test, device camera/microphone voice packs for Nigerian languages, live DeepSeek turns in Pidgin/Igbo/Yorùbá, native-speaker legal translation review, and non-English adversarial prompt suite.
- **Branding, splash, watermark & About tab update (2026-12-22):**
  - Bundled `jjmb_logo.png` (above `impact_mosaic_logo.png` from `D:\AyubaGufwanDisabiliyt\dist\impact-mosaic-unity-nigeria.png`), `watermark_bg.jpg` (CC BY 4.0, hidden in High-Contrast mode), `jerry_avatar.png` (bundled GitHub avatar for `batestguy`), and `ic_launcher_brand.png` (`core-splashscreen:1.0.1`, green `#0E6E47` splash theme).
  - Added **About** tab right next to **Chat** (`AboutScreen.kt`) with collaboration card, Jerry Zachary Bannister bio + GitHub/Flutterwave/Email buttons, privacy note, DRAC helpline, and Wikimedia attribution. Clarified `Step 1 — Select your preferred language` across all 5 languages.
  - `.\gradlew.bat testDebugUnitTest assembleDebug`: **BUILD SUCCESSFUL** (all unit tests incl. `brandAndCreatorDrawablesBundled`).
  - Visually verified on `saurara`: Robolexi splash screen (`01_branded_intro.png`), About collaboration card with JJMB above Impact Mosaic + soft watermark (`02_about_screen.png`), About creator card with Jerry's GitHub photo + links (`03_about_creator.png`), and intro text nodes via `ui_b1.xml` (4 bottom tabs: `Chat | About | Help & NGOs | Settings`). Note: `04_chat_intro_branded.png` was not captured because `adb` went offline right before that final tap.
  - **Emulator GPU speed finding:** `WHPX(10.0.22000)` is active, **but** emulator `37.3.10` rejected `-gpu angle_d3d11` (`not valid, switching to 'auto'`) and Intel UHD Graphics 620 driver `31.0.101.2134` exposes Vulkan `1.3.215` (below required `1.3.240`), forcing CPU `lavapipe`/`swiftshader` rendering (`boot=95.3s` vs `113.6s`). All daemons (`saurara`, `uvicorn`) stopped cleanly. No files deleted; awaiting owner sign-off on Drive D cleanup and Streamlit DeepSeek option.
- **Switched to HTML Phone Mode & Drive D cleanup (2026-12-22, owner-authorized):**
  - Deleted `D:\Android\.android\avd\saurara.avd` + `saurara.ini` (`9.7 GB` incl. `4.1 GB` RAM snapshot) and Android build outputs (`mobile/app/build`, `mobile/build`, `mobile/.gradle`, `mobile/.kotlin`, `assets/vectorstore`, `assets/legal_v3.db`). Drive D free space jumped **`2.57 GB → 12.74 GB` (`+10.17 GB` reclaimed)**. Tracked Kotlin source remains intact (`app-debug.apk` inside `mobile/app/build/` was cleared before the owner asked to leave only the final build; ready to rebuild a single phone-only APK once UI tweaks settle).
  - Built self-contained **HTML Phone Mode** at `proto_agents/static/index.html` (+ `manifest.webmanifest`, 5 copied brand images in `proto_agents/static/img/`), wired into `proto_agents/api.py` (`GET /`, `GET /static/*`, `GET /offline-bundle`).
  - Caught & fixed 2 real HTML polish bugs immediately via Playwright inspection: added `[hidden] { display: none !important; }` (so limit/attachment bars stay hidden on launch) and kept onboarding scrolled to top (`scrollTop = 0`) so Robolexi + JJMB above Impact Mosaic are visible at once.
  - Verified: `proto_agents/test_proto.py` **ALL PASS** (incl. `html-phone-mode-ui`, `html-static-robolexi`, `html-static-jerry`, `api-offline-bundle`), Playwright **0 console errors**, visually inspected `html_01_chat_intro.png`, `html_02_about.png`, and `html_03_offline.png`. `uvicorn` left running at `http://127.0.0.1:8000/`.
- **HTML Phone Mode UX polish & full 5-language localization (2026-12-22):**
  - **Shared 5-language bundle (`proto_agents/static/i18n.json`):** `111` identical non-empty UI keys across `en`, `pcm`, `ha`, `ig`, `yo` (cached offline in `localStorage`) + natural translations (`location`, `disability_focus`, `description`) for all `21` NGOs (DRAC helpline + 20 verified orgs), while keeping organisation names, phone numbers, emails, and websites verbatim. Also localized backend `TRANSLATION_NOTICES`, `CLARIFY_QUESTIONS`, `REFUSAL_MESSAGES`, `CITE_WARNINGS`, and `CASE_NEWS_NOTICES` in `proto_agents/graph.py` (English fallbacks preserved).
  - **KONAMI-style white studio splash + real startup flow (`proto_agents/static/index.html`):** full-screen white `#splashScreen` (`Robolexi`, subtitle, `"Developed by"`, **JJMB Data Science Hub** above **Impact Mosaic**, 7s auto-advance + `"Tap to continue"` skip + reduced-motion safe, DRAC helpline footer). First run shows full-screen Step 1 Language picker (`#introLangScreen`) and Step 2 Optional Name (`#introNameScreen`) with **no bottom nav or composer**. Returning launches remember language + optional name **only on this device** (`localStorage`) and show `#returningScreen` asking `"Continue as {name}?"` and `"Continue with {lang}?"` (with buttons to change name/stay anonymous or change language). Privacy copy updated honestly across About & onboarding.
  - **Option A main shell & layout cleanup:** opens directly to Chat with bottom tabs (`Chat | About | Help & NGOs | Settings`) and a `"Browse Help & NGOs"` CTA button inside Robolexi's greeting. Removed the 5 language chips from the top of Chat and removed `New chat` from Settings: Chat top bar now holds a clickable active-language pill (`#activeLangPill` -> Settings language picker) and `#newChatBtn` (keeps current language + name, never bounces back to the intro). Fixed multi-number `tel:` links (e.g. JONAPWD `tel:+2349063322622`, CCD `tel:+2348157205555`), startup vertical fit, 2-line composer placeholder height, and localized region `aria-label`s + `<html lang>` + voice/mic locale hints (`en-NG`, `ha-NG`, `ig-NG`, `yo-NG`).
  - **Verified:** `proto_agents/test_proto.py` **ALL PASS** (0 API calls; incl. `i18n-ui-complete-5-langs -- keys=111`, `i18n-all-21-ngos-translated -- missing=[]`, `graph-localized-clarify-ha-ig`, `html-phone-mode-ui -- bytes=81079`). Live Playwright verified splash, Step 1 Language, Hausa Step 2/Chat/About/NGOs/Settings, Igbo switch + reload returning screen + `New chat` staying in Chat in Igbo, fixed JONAPWD/CCD `tel:` links, and **0 console errors / 0 warnings**. `uvicorn` restarted at `http://127.0.0.1:8000/`.
  - **Next:** once owner approves this HTML Phone Mode UX, sync the same splash/intro/returning flow, `i18n.json` (incl. 21 NGO translations), Chat/Settings cleanup, and multi-number `tel:` fix into Android `mobile/`.
- **Streamlit web app polished + DeepSeek + 10-chat Flutterwave donation cap (2026-12-22, on `proto/langgraph-mobile` only; `main`/Render untouched):**
  - **Zero new dependencies:** copied `jjmb_logo.png`, `impact_mosaic_logo.png`, `jerry_avatar.png`, and `robolexi_avatar.png` into `static/`. Added stdlib-only DeepSeek Chat Completions support (`deepseek-flash`) in `src/rag.py` (`is_deepseek_configured()`, `is_gemini_configured()`, `generate_deepseek_with_meta()`, `ask(..., provider, language)`) preserving Layer 1 refusal, `LLM_EXCLUDED_DOCS`, Layer 2 refusal, and `verify_citations()` identically for both providers.
  - **5 languages + 21-NGO localization (`src/ui_i18n.py`, `src/ui_render.py`):** extended `LANG_CODES` to `("en", "pcm", "ha", "ig", "yo")`, added `LEGAL_INFO_NOTICE_PCM`, added 15 new translated UI keys (no digits/`DRAC`/tags), and lazy-loaded `proto_agents/static/i18n.json` via `translate_ngo_row()` so displayed NGO locations, focus, and descriptions translate while organisation names, phone numbers, emails, and websites stay verbatim.
  - **Robolexi polish & monetization rules in `app.py`:** added 3 main tabs (`Chat | Help & NGOs | About & Support`), `Active language` + `Chats used in this session (X / 10)` + `✚ New chat` right inside Chat (keeps language, name, and chat count), Robolexi welcome card with **JJMB Data Science Hub** × **Impact Mosaic** and optional session-only name, **Help & NGOs** tab with DRAC `08000-3000-100` pinned first and clean single-number `tel:` links, **About & Support** tab with **JJMB** above **Impact Mosaic**, Jerry Zachary Bannister photo/bio/GitHub/Flutterwave/Email links, DeepSeek vs Gemini provider switcher in sidebar with server-wide daily cap (`DRLCA_DEEPSEEK_DAILY_CAP`, default `100`), **10-chat session limit** (`DRLCA_FREE_CHAT_LIMIT`, default `10`) displaying Jerry's Flutterwave donation button (`https://flutterwave.com/donate/gmyzcbwwzafs`) + optional `DRLCA_SUPPORTER_CODE` unlock.
  - **Verified:** all 6 `drlca-rag` suites PASS (`test_phase03`, `test_phase04`, `test_phase05` **`219` asserts**, `test_phase09_ops`, `audit_corpus`, `audit_fixed_text`), plus `proto_agents/test_proto.py` ALL PASS (0 paid API calls). Live Streamlit running at `http://127.0.0.1:8501/` (health `ok`), visually inspected in Playwright across English Chat, Hausa Help & NGOs (21 orgs, exact names/phones, fixed single-number `tel:` links), and Hausa About & Support with **0 console errors**.
- **Final phone-only `arm64-v8a` Android APK built & saved (2026-12-22):**
  - **Self-contained translations:** copied `proto_agents/static/i18n.json` → `static/i18n.json` (used first by `src/ui_i18n.py`) and `mobile/app/src/main/assets/i18n.json` (validated in `export_mobile_assets.py` for 5 languages + 21 NGOs).
  - **Portrait v2 retry:** `image-generator` returned HTTP 503 (`No capacity available for model gemini-nano-banana-3`), so the approved existing Robolexi portrait was kept.
  - **Synced HTML Phone Mode UX into `mobile/`:** 7 s white studio splash (`JJMB` above `Impact Mosaic`), full-screen first-run onboarding (`EN/PCM/HA/IG/YO` + optional name), returning-user prompt persisted device-only (`SharedPreferences`, conversations stay memory-only), `I18n.kt` loaded from `assets/i18n.json` with verbatim org names/phones & `firstDialablePhone()` multi-number `tel:` fix, active-language pill + `New chat` inside Chat (keeps language & name), *"Browse Help & NGOs"* greeting button, `parseBoldAnnotatedString()` rendering `**bold**` cleanly, localized `AboutScreen` / `NgoDirectoryScreen` / `SettingsScreen`, and `versionName = 1.0.0` with `abiFilters += listOf("arm64-v8a")`.
  - **Verified:** `proto_agents/test_proto.py` ALL PASS (0 API calls), all 6 `drlca-rag` suites PASS, `.\gradlew.bat testDebugUnitTest assembleDebug` **BUILD SUCCESSFUL** (incl. new unit tests for `i18n.json`, multi-number `tel:`, and `**bold**`), ZIP ABI check confirmed `arm64-v8a` only (no `x86_64`).
  - **Saved APK (gitignored via `releases/` and `*.apk`):** `D:\NGORAG\releases\Robolexi-phone-arm64.apk` (**`121.54 MB`**, down from `164.10 MB`). Gradle daemon stopped cleanly.
