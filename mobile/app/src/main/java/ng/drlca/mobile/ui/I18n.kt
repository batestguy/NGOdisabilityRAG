package ng.drlca.mobile.ui

import android.content.Context
import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.NgoItem
import org.json.JSONObject
import java.io.InputStream

data class UiStrings(
    val assistantName: String,
    val splashSubtitle: String,
    val splashDevBy: String,
    val splashContinue: String,
    val helplineLabel: String,
    val callNow: String,
    val notLegalAdvice: String,
    val onlineBanner: String,
    val checkingBanner: String,
    val offlineManualBanner: String,
    val offlineUnreachableBanner: String,
    val retry: String,
    val tabChat: String,
    val tabAbout: String,
    val tabNgos: String,
    val tabSettings: String,
    val collabLabel: String,
    val selectLanguageStep: String,
    val step2Label: String,
    val welcomeTitle: String,
    val welcomeBody: String,
    val pickLanguageTitle: String,
    val pickLanguageSubtitle: String,
    val pickNameTitle: String,
    val pickNameHint: String,
    val privacyNameNote: String,
    val useThisName: String,
    val skipAnonymous: String,
    val changeLanguage: String,
    val welcomeBackTitle: String,
    val continueAsQ: String,
    val continueAnonQ: String,
    val continueLangQ: String,
    val continueNamedBtn: String,
    val continueAnonBtn: String,
    val switchNameBtn: String,
    val changeLangBtn: String,
    val rememberedLangLabel: String,
    val rememberedNameLabel: String,
    val anonymousLabel: String,
    val openNgosCta: String,
    val clearChat: String,
    val softLimitText: String,
    val startFresh: String,
    val keepGoing: String,
    val hardLimitTitle: String,
    val hardLimitBody: String,
    val copyLastAnswer: String,
    val copiedToast: String,
    val inputHint: String,
    val send: String,
    val readAloud: String,
    val stopReading: String,
    val showExcerpts: String,
    val hideExcerpts: String,
    val languageNote: String,
    val attachOnlineOnly: String,
    val ngoSearchHint: String,
    val ngoCountFmt: String,
    val ngoNoMatches: String,
    val ngoTransBanner: String,
    val phoneLabel: String,
    val emailLabel: String,
    val websiteLabel: String,
    val settingsTitle: String,
    val highContrast: String,
    val textSize: String,
    val appLanguage: String,
    val offlineOnlyToggle: String,
    val backendUrlLabel: String,
    val testConnection: String,
    val replayIntroBtn: String,
    val newChat: String,
    val verifiedAnswer: String,
    val offlineExcerptsTitle: String,
    val recentCasesHeader: String,
    val readyWithName: String,
    val readyAnonymous: String,
    val aboutCollabTitle: String,
    val aboutCreatorTitle: String,
    val aboutCreatorRole: String,
    val aboutCreatorMission: String,
    val aboutGithubBtn: String,
    val aboutDonateBtn: String,
    val aboutEmailBtn: String,
    val aboutAppTitle: String,
    val aboutAppBody: String,
    val aboutPrivacyLabel: String,
    val aboutPrivacyBody: String,
    val aboutPhotoCredit: String
) {
    fun personalizedReady(name: String?): String {
        val clean = name?.trim().orEmpty()
        return if (clean.isNotEmpty()) readyWithName.replace("{name}", clean) else readyAnonymous
    }

    fun ngoCountText(count: Int): String = ngoCountFmt.replace("{n}", count.toString())

    fun continuePromptName(name: String?): String {
        val clean = name?.trim().orEmpty()
        return if (clean.isNotEmpty()) continueAsQ.replace("{name}", clean) else continueAnonQ
    }

    fun continuePromptLang(langLabel: String): String = continueLangQ.replace("{lang}", langLabel)

    fun continuePrimaryBtn(name: String?, langLabel: String): String {
        val clean = name?.trim().orEmpty()
        return if (clean.isNotEmpty()) {
            continueNamedBtn.replace("{name}", clean).replace("{lang}", langLabel)
        } else {
            continueAnonBtn.replace("{lang}", langLabel)
        }
    }
}

object I18n {
    @Volatile
    private var uiJson: Map<String, JSONObject> = emptyMap()

    @Volatile
    private var ngoJson: Map<String, JSONObject> = emptyMap()

    fun init(context: Context) {
        if (uiJson.isNotEmpty()) return
        try {
            context.assets.open("i18n.json").use { loadFromStream(it) }
        } catch (_: Exception) {
            // Keep built-in defaults if asset is missing
        }
    }

    fun loadFromStream(stream: InputStream) {
        val raw = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)
        val uiObj = root.optJSONObject("ui")
        val uiMap = HashMap<String, JSONObject>()
        if (uiObj != null) {
            val keys = uiObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                uiObj.optJSONObject(k)?.let { uiMap[k] = it }
            }
        }
        val ngosObj = root.optJSONObject("ngos")
        val ngoMap = HashMap<String, JSONObject>()
        if (ngosObj != null) {
            val keys = ngosObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                ngosObj.optJSONObject(k)?.let { ngoMap[k] = it }
            }
        }
        uiJson = uiMap
        ngoJson = ngoMap
    }

    /**
     * Localize ONLY location, disabilityFocus, and description.
     * Organisation name, phone, email, and website ALWAYS stay verbatim.
     */
    fun localizeNgo(ngo: NgoItem, lang: AppLanguage): NgoItem {
        if (lang == AppLanguage.EN) return ngo
        val entry = ngoJson[ngo.name] ?: return ngo
        val tr = entry.optJSONObject(lang.code) ?: return ngo
        return ngo.copy(
            location = tr.optString("location").ifBlank { ngo.location },
            disabilityFocus = tr.optString("disability_focus").ifBlank { ngo.disabilityFocus },
            description = tr.optString("description").ifBlank { ngo.description }
        )
    }

    /**
     * Return the first dialable phone number from single or multi-number strings
     * (e.g. JONAPWD "0906-332-2622, 0803-..." or CCD "0815-720-5555 / ...").
     */
    fun firstDialablePhone(raw: String): String {
        val first = raw.split(Regex("\\s*(?:,|/|;|\\bor\\b)\\s*", RegexOption.IGNORE_CASE))
            .firstOrNull { it.any(Char::isDigit) }
            .orEmpty()
        val cleaned = first.replace(Regex("[^0-9+]"), "")
        return if (cleaned.any(Char::isDigit)) cleaned else ""
    }

    fun voiceLocale(lang: AppLanguage): String = when (lang) {
        AppLanguage.HA -> "ha-NG"
        AppLanguage.IG -> "ig-NG"
        AppLanguage.YO -> "yo-NG"
        else -> "en-NG"
    }

    private fun s(lang: AppLanguage, key: String, fallback: String): String {
        val obj = uiJson[lang.code]
        val v = obj?.optString(key, "").orEmpty()
        if (v.isNotBlank()) return v
        val enV = uiJson["en"]?.optString(key, "").orEmpty()
        return enV.ifBlank { fallback }
    }

    private fun tab(lang: AppLanguage, index: Int, fallback: String): String {
        val arr = uiJson[lang.code]?.optJSONArray("tabs")
        val v = if (arr != null && index < arr.length()) arr.optString(index, "") else ""
        return v.ifBlank { fallback }
    }

    fun get(lang: AppLanguage): UiStrings {
        val base = defaults(lang)
        if (uiJson.isEmpty()) return base
        return base.copy(
            splashSubtitle = s(lang, "splashSubtitle", base.splashSubtitle),
            splashDevBy = s(lang, "splashDevBy", base.splashDevBy),
            splashContinue = s(lang, "splashContinue", base.splashContinue),
            helplineLabel = s(lang, "helpline", base.helplineLabel),
            callNow = s(lang, "call", base.callNow),
            notLegalAdvice = s(lang, "notLegal", base.notLegalAdvice),
            onlineBanner = s(lang, "online", base.onlineBanner),
            checkingBanner = s(lang, "checking", base.checkingBanner),
            offlineManualBanner = s(lang, "offlineManual", base.offlineManualBanner),
            offlineUnreachableBanner = s(lang, "offlineErr", base.offlineUnreachableBanner),
            retry = s(lang, "retry", base.retry),
            tabChat = tab(lang, 0, base.tabChat),
            tabAbout = tab(lang, 1, base.tabAbout),
            tabNgos = tab(lang, 2, base.tabNgos),
            tabSettings = tab(lang, 3, base.tabSettings),
            selectLanguageStep = s(lang, "step1", base.selectLanguageStep),
            step2Label = s(lang, "step2", base.step2Label),
            pickLanguageTitle = s(lang, "pickLang", base.pickLanguageTitle),
            pickLanguageSubtitle = s(lang, "pickLangSub", base.pickLanguageSubtitle),
            pickNameTitle = s(lang, "pickName", base.pickNameTitle),
            pickNameHint = s(lang, "nameHint", base.pickNameHint),
            privacyNameNote = s(lang, "privacyDeviceOnly", base.privacyNameNote),
            useThisName = s(lang, "useName", base.useThisName),
            skipAnonymous = s(lang, "skip", base.skipAnonymous),
            changeLanguage = s(lang, "changeLang", base.changeLanguage),
            welcomeBackTitle = s(lang, "welcomeBackTitle", base.welcomeBackTitle),
            continueAsQ = s(lang, "continueAsQ", base.continueAsQ),
            continueAnonQ = s(lang, "continueAnonQ", base.continueAnonQ),
            continueLangQ = s(lang, "continueLangQ", base.continueLangQ),
            continueNamedBtn = s(lang, "continueNamedBtn", base.continueNamedBtn),
            continueAnonBtn = s(lang, "continueAnonBtn", base.continueAnonBtn),
            switchNameBtn = s(lang, "switchNameBtn", base.switchNameBtn),
            changeLangBtn = s(lang, "changeLangBtn", base.changeLangBtn),
            rememberedLangLabel = s(lang, "rememberedLangLabel", base.rememberedLangLabel),
            rememberedNameLabel = s(lang, "rememberedNameLabel", base.rememberedNameLabel),
            anonymousLabel = s(lang, "anonymousLabel", base.anonymousLabel),
            openNgosCta = s(lang, "openNgosCta", base.openNgosCta),
            clearChat = s(lang, "newChat", base.clearChat),
            newChat = s(lang, "newChat", base.newChat),
            softLimitText = s(lang, "softLimit", base.softLimitText),
            startFresh = s(lang, "startFresh", base.startFresh),
            keepGoing = s(lang, "keepGoing", base.keepGoing),
            hardLimitTitle = s(lang, "hardTitle", base.hardLimitTitle),
            hardLimitBody = s(lang, "hardBody", base.hardLimitBody),
            copyLastAnswer = s(lang, "copyLast", base.copyLastAnswer),
            copiedToast = s(lang, "copied", base.copiedToast),
            inputHint = s(lang, "inputHint", base.inputHint),
            readAloud = s(lang, "readAloud", base.readAloud),
            stopReading = s(lang, "stopReading", base.stopReading),
            languageNote = s(lang, "langLawNote", base.languageNote),
            attachOnlineOnly = s(lang, "attachOffline", base.attachOnlineOnly),
            ngoSearchHint = s(lang, "ngoSearchHint", base.ngoSearchHint),
            ngoCountFmt = s(lang, "ngoCount", base.ngoCountFmt),
            ngoNoMatches = s(lang, "ngoNoMatches", base.ngoNoMatches),
            ngoTransBanner = s(lang, "ngoTransBanner", base.ngoTransBanner),
            phoneLabel = s(lang, "phoneLabel", base.phoneLabel),
            emailLabel = s(lang, "emailLabel", base.emailLabel),
            websiteLabel = s(lang, "websiteLabel", base.websiteLabel),
            settingsTitle = s(lang, "settingsTitle", base.settingsTitle),
            highContrast = s(lang, "highContrast", base.highContrast),
            offlineOnlyToggle = s(lang, "offlineOnly", base.offlineOnlyToggle),
            appLanguage = s(lang, "preferredLang", base.appLanguage),
            testConnection = s(lang, "testConn", base.testConnection),
            replayIntroBtn = s(lang, "replayIntroBtn", base.replayIntroBtn),
            verifiedAnswer = s(lang, "verified", base.verifiedAnswer),
            recentCasesHeader = s(lang, "recentCases", base.recentCasesHeader),
            readyWithName = s(lang, "readyNamed", base.readyWithName),
            readyAnonymous = s(lang, "readyAnon", base.readyAnonymous),
            aboutCollabTitle = s(lang, "aboutCollabTitle", base.aboutCollabTitle),
            aboutCreatorTitle = s(lang, "aboutCreatorTitle", base.aboutCreatorTitle),
            aboutCreatorRole = s(lang, "aboutCreatorRole", base.aboutCreatorRole),
            aboutCreatorMission = s(lang, "aboutCreatorMission", base.aboutCreatorMission),
            aboutGithubBtn = s(lang, "aboutGithubBtn", base.aboutGithubBtn),
            aboutDonateBtn = s(lang, "aboutDonateBtn", base.aboutDonateBtn),
            aboutEmailBtn = s(lang, "aboutEmailBtn", base.aboutEmailBtn),
            aboutAppTitle = s(lang, "aboutAppTitle", base.aboutAppTitle),
            aboutAppBody = s(lang, "aboutAppBody", base.aboutAppBody),
            aboutPrivacyLabel = s(lang, "aboutPrivacyLabel", base.aboutPrivacyLabel),
            aboutPrivacyBody = s(lang, "aboutPrivacyBody", base.aboutPrivacyBody),
            aboutPhotoCredit = s(lang, "aboutPhotoCredit", base.aboutPhotoCredit)
        )
    }

    private fun defaults(lang: AppLanguage): UiStrings = when (lang) {
        AppLanguage.EN -> UiStrings(
            assistantName = "Robolexi",
            splashSubtitle = "Nigerian Disability Rights Law App",
            splashDevBy = "Developed by",
            splashContinue = "Tap to continue",
            helplineLabel = "National helpline: DRAC Toll-Free 08000-3000-100",
            callNow = "Call",
            notLegalAdvice = "General information from Nigerian law — not legal advice, not yet checked by a lawyer.",
            onlineBanner = "Online — Full AI assistant ready (all 5 languages & photo reading)",
            checkingBanner = "Checking assistant server…",
            offlineManualBanner = "Offline mode (limited features): Searching saved English Nigerian laws & support groups only. Turn off Offline Mode for AI chat, other languages & photo reading.",
            offlineUnreachableBanner = "Offline mode (limited features): Assistant server unreachable. Searching saved English Nigerian laws & support groups only.",
            retry = "Retry",
            tabChat = "Chat",
            tabAbout = "About",
            tabNgos = "Help & NGOs",
            tabSettings = "Settings",
            collabLabel = "Designed by JJMB Data Science Hub & Impact Mosaic",
            selectLanguageStep = "Step 1 of 2 — Choose your language",
            step2Label = "Step 2 of 2 — Optional name",
            welcomeTitle = "Robolexi — Nigerian Disability Rights AI Guide",
            welcomeBody = "Ask a question about your rights under Nigerian law, attach a photo/PDF when online, or find verified support organisations.",
            pickLanguageTitle = "Hello! I'm Robolexi, your guide for Nigerian disability rights.\n\nWhich language would you like to use?",
            pickLanguageSubtitle = "All screens will switch to your chosen language. Official Nigerian law quotes always stay in English.",
            pickNameTitle = "What should I call you?",
            pickNameHint = "First name or nickname (optional)",
            privacyNameNote = "Saved only on this device so we can ask \"Continue as [Name]?\" next time — never shared. Tap Skip to stay anonymous.",
            useThisName = "Continue",
            skipAnonymous = "Skip / Stay anonymous",
            changeLanguage = "Change language",
            welcomeBackTitle = "Welcome back!",
            continueAsQ = "Continue as {name}?",
            continueAnonQ = "Continue anonymously?",
            continueLangQ = "Continue with {lang}?",
            continueNamedBtn = "Continue as {name} ({lang})",
            continueAnonBtn = "Continue with {lang}",
            switchNameBtn = "Change name / Stay anonymous",
            changeLangBtn = "Change language",
            rememberedLangLabel = "Saved language",
            rememberedNameLabel = "Saved name",
            anonymousLabel = "Anonymous",
            openNgosCta = "Browse Help & NGOs",
            clearChat = "New chat",
            softLimitText = "This chat is getting long (25+ replies). Starting fresh keeps the app fast and private.",
            startFresh = "Start fresh",
            keepGoing = "Keep going",
            hardLimitTitle = "50-reply chat limit reached",
            hardLimitBody = "Start a new chat to keep answers sharp and private.",
            copyLastAnswer = "Copy last answer",
            copiedToast = "Copied!",
            inputHint = "Ask about your rights or support groups…",
            send = "Send",
            readAloud = "Read aloud",
            stopReading = "Stop",
            showExcerpts = "Show cited law text",
            hideExcerpts = "Hide cited law text",
            languageNote = "Changes every screen immediately. Official Nigerian law quotes always stay in English. Nigerian-language translations have not yet been checked by a native speaker.",
            attachOnlineOnly = "Photo & PDF AI reading needs internet",
            ngoSearchHint = "Search by city, state, or disability…",
            ngoCountFmt = "{n} organisation(s) — DRAC helpline pinned first",
            ngoNoMatches = "No matching organisations found. Call the DRAC Toll-Free helpline at 08000-3000-100 for help.",
            ngoTransBanner = "Organisation names and phone numbers stay exact. Descriptions are translated for easier reading and have not yet been reviewed by a native speaker.",
            phoneLabel = "Phone:",
            emailLabel = "Email:",
            websiteLabel = "Website:",
            settingsTitle = "Accessibility, Language & Connection",
            highContrast = "High-contrast mode (black & white, hides watermark)",
            textSize = "Text size",
            appLanguage = "Preferred language",
            offlineOnlyToggle = "Offline-only mode (limited features)",
            backendUrlLabel = "Assistant server address",
            testConnection = "Test connection",
            replayIntroBtn = "Switch person / replay welcome",
            newChat = "New chat",
            verifiedAnswer = "Verified AI explanation",
            offlineExcerptsTitle = "Saved law excerpts (offline search)",
            recentCasesHeader = "Recent Cases & News (Unverified Web Context)",
            readyWithName = "Hello {name}! I'm Robolexi. Ask me about your disability rights in Nigeria or find verified support groups. I'm ready whenever you are.",
            readyAnonymous = "Hello! I'm Robolexi. No problem at all — we'll keep this chat anonymous. Ask me about your disability rights in Nigeria or find verified support groups.",
            aboutCollabTitle = "Designed & Built in Collaboration",
            aboutCreatorTitle = "About the Creator",
            aboutCreatorRole = "Wheelchair user • Statistician, Data Scientist & ML Builder",
            aboutCreatorMission = "Built to assist disabled Nigerians — making Nigerian disability-rights law and verified support organisations free, accessible, and usable even without internet.",
            aboutGithubBtn = "GitHub — @batestguy",
            aboutDonateBtn = "Support / Reach via Flutterwave",
            aboutEmailBtn = "Email — batesthommie@gmail.com",
            aboutAppTitle = "About Robolexi & DRLCA",
            aboutAppBody = "Checks Nigerian disability-rights law (Disability Act 2018, 1999 Constitution, Accessibility Regulations 2023) and connects you with 20 verified Nigerian support organisations. Offline mode searches saved English laws and all 20 organisations with zero internet.",
            aboutPrivacyLabel = "Privacy:",
            aboutPrivacyBody = "Conversations stay temporary in memory only and are never saved to disk. Your language choice and optional first name stay only on this device so the app can greet you next time — you can change or clear them anytime.",
            aboutPhotoCredit = "Background photo: Onwuka Glory, Wikimedia Commons (CC BY 4.0) • Version 1.0.0"
        )
        AppLanguage.PCM -> defaults(AppLanguage.EN).copy(
            pickLanguageTitle = "How far! Na me be Robolexi, your guide for Nigerian disability rights.\n\nWhich language you want make we use?",
            readyWithName = "How far {name}! Na me be Robolexi. Ask me about your disability rights for Nigeria or verified help groups. I ready.",
            readyAnonymous = "How far! Na me be Robolexi. No wahala — we go keep this chat anonymous. Ask me about your disability rights for Nigeria or help groups.",
            tabNgos = "Help & NGOs"
        )
        AppLanguage.HA -> defaults(AppLanguage.EN).copy(
            pickLanguageTitle = "Sannu! Sunana Robolexi, jagorarki kan haƙƙin nakasassu a Najeriya.\n\nWane harshe kake so mu yi amfani da shi?",
            readyWithName = "Sannu {name}! Sunana Robolexi. Tambaye ni game da haƙƙinka a Najeriya ko ƙungiyoyin tallafi.",
            readyAnonymous = "Sannu! Sunana Robolexi. Ba matsala — za mu kiyaye wannan tattaunawa a ɓoye. Tambaye ni game da haƙƙinka.",
            tabChat = "Tattaunawa",
            tabAbout = "Game da Mu",
            tabNgos = "Taimako",
            tabSettings = "Saituna"
        )
        AppLanguage.IG -> defaults(AppLanguage.EN).copy(
            pickLanguageTitle = "Ndewo! Aha m bụ Robolexi, onye nduzi gị maka ikike ndị nwere nkwarụ na Naịjirịa.\n\nAsụsụ dị aṅaa ka ị chọrọ ka anyị jiri?",
            readyWithName = "Ndewo {name}! Aha m bụ Robolexi. Jụọ m maka ikike gị na Naịjirịa ma ọ bụ otu enyemaka.",
            readyAnonymous = "Ndewo! Aha m bụ Robolexi. Nsogbu adịghị — nkata a ga-abụ na nzuzo. Jụọ maka ikike gị.",
            tabChat = "Nkata",
            tabAbout = "Gbasara Anyị",
            tabNgos = "Enyemaka",
            tabSettings = "Ntọala"
        )
        AppLanguage.YO -> defaults(AppLanguage.EN).copy(
            pickLanguageTitle = "Ẹ n lẹ́! Orúkọ mi ni Robolexi, olùtọ́sọ́nà rẹ fún ẹ̀tọ́ àwọn alábàákùsọ̀ ní Nàìjíríà.\n\nÈdè wo ni o fẹ́ kí á lò?",
            readyWithName = "Ẹ n lẹ́ {name}! Orúkọ mi ni Robolexi. Béèrè nípa ẹ̀tọ́ rẹ ní Nàìjíríà tàbí àjọ ìrànlọ́wọ́.",
            readyAnonymous = "Ẹ n lẹ́! Orúkọ mi ni Robolexi. Kò sí wàhálà — ìfọ̀rọ̀wérọ̀ yìí yóò wà ní àṣírí. Béèrè nípa ẹ̀tọ́ rẹ.",
            tabChat = "Ìfọ̀rọ̀wérọ̀",
            tabAbout = "Nípa Wa",
            tabNgos = "Ìrànlọ́wọ́",
            tabSettings = "Ètò"
        )
    }
}
