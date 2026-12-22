# DRLCA Native Android App (`mobile/`)

Native **Kotlin + Jetpack Compose + Material 3** prototype (`ng.drlca.mobile`) for Nigerian disability-rights legal Q&A and verified support organisations.

## Key Features
- **Always-on-top helpline:** DRAC Toll-Free `08000-3000-100` with one-tap dial (`ACTION_DIAL`).
- **Explicit connection banner:** clearly shows **Online — Full AI assistant ready** or **Offline mode (limited features)** (with Retry when the server is unreachable).
- **Branding & About tab (next to Chat):** branded Robolexi launcher/splash screen (`core-splashscreen:1.0.1`), **JJMB Data Science Hub** logo above **Impact Mosaic** disability unity emblem, soft Streamlit wheelchair-basketball watermark (`watermark_bg.jpg`, automatically hidden in High-Contrast mode, CC BY 4.0 credited), and **About** tab with Jerry Zachary Bannister's bundled GitHub profile picture, bio, GitHub, Flutterwave, and email links.
- **Robolexi persona & cartoon speech bubbles:** female Nigerian lawyer caricature (`res/drawable-nodpi/robolexi_avatar.png`) with her name below her image, deterministic language-first self-intro (`EN/PCM/HA/IG/YO`), optional privacy-safe name with Skip, and cartoon speech bubbles pointing toward her mouth.
- **Chat memory guardrails:** visible **Clear** button at the top of chat, gentle optional reminder at **25 replies**, and a **50-reply** restart prompt with **Copy last answer**.
- **Separate Recent Cases & News card:** unverified Nigeria/Africa web headlines appear strictly below the verified Nigerian law excerpts with tappable source links.
- **100% offline hybrid search bundled inside the APK:**
  - `assets/legal_v3.db` (SQLite chunks + FTS5 with automatic portable parameterized SQLite keyword fallback on Android builds without `fts5`, gitignored)
  - `assets/vectorstore/` (`embeddings_v3.f32`, `model_optimized.onnx`, `vocab.txt`, `manifest.json` via `onnxruntime-android:1.32.0`, gitignored)
  - `assets/ngo_verified.json` (DRAC + 20 verified Nigerian NGOs)
- **Multilingual online chat:** English, Nigerian Pidgin, Hausa, Igbo, and Yorùbá (AI-translated via the FastAPI + LangGraph + DeepSeek server, with verbatim English citation tags and official English law excerpts).
- **Accessibility:** High-contrast black/white mode, text-size slider (`1.0x–1.6x`), TalkBack-friendly controls (>= 48dp), Read Aloud (`TextToSpeech`), voice input (`SpeechRecognizer`), and photo/PDF attachment picker (online mode).

## Build & Install (Windows PowerShell 5.1)

Always generate offline assets first via `proto_agents/export_mobile_assets.py`.

```powershell
$env:JAVA_HOME = "D:\Android\android-studio\jbr"
$env:ANDROID_HOME = "D:\Android\Sdk"
Set-Location D:\NGORAG\mobile
.\gradlew.bat testDebugUnitTest assembleDebug
```

Output APK: `D:\NGORAG\mobile\app\build\outputs\apk\debug\app-debug.apk`.

## Rebuilding After Changes
- **Android UI / screen changes:** run `.\gradlew.bat assembleDebug` and reinstall (incremental builds usually take ~10–25 seconds after the first build).
- **AI wording / language / server logic changes:** no phone rebuild needed — just restart `proto_agents.api`.
- Emulator backend URL: `http://10.0.2.2:8000` (default).
- Physical phone on same Wi-Fi: set **Settings → Assistant server address** to `http://<PC-LAN-IP>:8000`.
