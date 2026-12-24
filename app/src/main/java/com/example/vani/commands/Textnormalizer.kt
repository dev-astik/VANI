package com.example.vani.commands

import java.text.Normalizer

/**
 * One place that cleans up what the speech recognizer heard.
 */
object TextNormalizer {

    private val WAKE_PREFIX =
        Regex("^(?:(?:hey|hi|hello|ok|okay)\\s+)?(?:vani|vaani|controller|assistant)\\b\\s*")

    private val POLITE_PREFIX =
        Regex("^(?:please|kindly|kripya|zara|can you|could you|would you|will you)\\s+")

    private val POLITE_SUFFIX = Regex("\\s+(?:please|kripya|plz)$")

    /**
     * "Hey controller, turn on Wi-Fi!" -> "turn on wifi"
     * Lowercase, removes punctuation, fixes common speech mistakes,
     * and removes the wake word.
     */
    fun clean(raw: String): String {
        var text = raw.lowercase()
            .replace("%", " percent ")
            .replace("what's app", "whatsapp")
            .replace("wi-fi", "wifi")

        // \p{M} keeps Devanagari vowel signs (matras) intact.
        text = text.replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        text = text
            .replace("wi fi", "wifi")
            .replace("what s app", "whatsapp")
            .replace("whats app", "whatsapp")
            .replace("you tube", "youtube")
            .replace("insta gram", "instagram")
            .replace("flash light", "flashlight")
            .replace("blue tooth", "bluetooth")
            .replace("air plane", "airplane")
            .replace("screen shot", "screenshot")
            .replace("spot ify", "spotify")

        text = text.replace(WAKE_PREFIX, "").trim()
        text = text.replace(POLITE_PREFIX, "")
            .replace(POLITE_SUFFIX, "")
            .trim()

        return text
    }

    /**
     * How many single-letter edits turn a into b.
     * Used to forgive small speech mistakes.
     */
    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0

        val row = IntArray(b.length + 1) { it }

        for (i in 1..a.length) {
            var diagonal = row[0]
            row[0] = i

            for (j in 1..b.length) {
                val above = row[j]

                row[j] = minOf(
                    row[j] + 1,
                    row[j - 1] + 1,
                    diagonal + if (a[i - 1] == b[j - 1]) 0 else 1
                )

                diagonal = above
            }
        }

        return row[b.length]
    }

    // ------------------------------------------------------------------
    //  Hinglish -> English routing
    // ------------------------------------------------------------------

    /**
     * Unifies the many ways a recognizer spells the same Hinglish verb
     * ("kardo" / "kar do", "dhoondo" / "dhundo", "chaalu" / "chalu" ...).
     * Safe to use on WhatsApp text too: it only touches verbs.
     */
    fun canonicalVerbs(input: String): String {
        var t = input
        t = t.replace(
            Regex("""\b(kar|khol|bhej|laga|baja|chala|hata|ghata|badha|bujha|jala|rok|jod|nikal|dikha|bata|bol|suna)do\b"""),
            "$1 do"
        )
        t = t.replace(Regex("""\bdh(?:oo|u)ndh?o\b"""), "dhundo")
        t = t.replace(Regex("""\bchaa?lu\b"""), "chalu")
        t = t.replace(Regex("""\bchaa?laa?o\b"""), "chalao")
        t = t.replace(Regex("""\bbandh?\b"""), "band")
        t = t.replace(Regex("""\bkhol(?:iye|na)\b"""), "kholo")
        t = t.replace(Regex("""\bbad(?:h)?aa?o\b"""), "badhao")
        t = t.replace(Regex("""\bhataa?o\b"""), "hatao")
        t = t.replace(Regex("""\bghataa?o\b"""), "ghatao")
        t = t.replace(Regex("""\blagaa?o\b"""), "lagao")
        t = t.replace(Regex("""\bbajaa?o\b"""), "bajao")
        t = t.replace(Regex("""\bkro\b"""), "karo")
        return t.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Makes casual or polite Hinglish look like the standard form:
     * "arre torch chalu kar de na" -> "torch chalu kar do".
     * Do not use it on WhatsApp message text.
     */
    fun soften(input: String): String = input
        .replace(Regex("""^(?:(?:arre|are|yaar|suno|acha|accha|zara|jara|ek baar|please)\s+)+"""), "")
        .replace(Regex("""\b(?:kr|kar)\s*(?:de|dena|dijiye|dijiyega|dijie)\b"""), "kar do")
        .replace(Regex("""\b(?:krdo|kr do)\b"""), "kar do")
        .replace(Regex("""\b(?:kijiye|kijie|kijiyega|karen|karein|kariye|krna)\b"""), "karo")
        .replace(Regex("""\b(laga|chala|bata|dikha|bhej|khol|mila)\s+(?:de|dena|dijiye)\b"""), "$1 do")
        .replace(Regex("""\b(karo|do|kholo|chalao|lagao|milao|jao)(?:\s+(?:na|yaar|please|plz|jaldi|abhi|zara))+$"""), "$1")
        .replace(Regex("""\s+"""), " ")
        .trim()

    // Devanagari words -> the Latin Hinglish words the rules below understand.
    private fun norm(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace("\u093C", "")

    private val DEVANAGARI: Map<String, String> = listOf(
        "खोलो" to "kholo", "खोल" to "khol", "दो" to "do", "करो" to "karo", "कर" to "kar",
        "चालू" to "chalu", "चलाओ" to "chalao", "बंद" to "band", "बन्द" to "band",
        "ऑन" to "on", "ऑफ" to "off", "को" to "ko", "का" to "ka", "की" to "ki", "के" to "ke",
        "में" to "mein", "मे" to "mein", "पर" to "par", "पे" to "pe", "से" to "se", "और" to "aur",
        "भेजो" to "bhejo", "ढूंढो" to "dhundo", "ढूँढो" to "dhundo", "खोजो" to "khojo",
        "लगाओ" to "lagao", "बजाओ" to "bajao", "सुनाओ" to "sunao", "जाओ" to "jao",
        "दिखाओ" to "dikhao", "बताओ" to "batao", "हटाओ" to "hatao", "बढ़ाओ" to "badhao",
        "कम" to "kam", "घटाओ" to "ghatao", "रखो" to "rakho", "लो" to "lo", "रोको" to "roko",
        "वाईफाई" to "wifi", "वाइफाई" to "wifi", "वाई" to "wi", "फाई" to "fi",
        "ब्लूटूथ" to "bluetooth", "टॉर्च" to "torch", "फ्लैशलाइट" to "flashlight",
        "यूट्यूब" to "youtube", "इंस्टाग्राम" to "instagram", "क्रोम" to "chrome",
        "जीमेल" to "gmail", "मैप्स" to "maps", "फेसबुक" to "facebook",
        "टेलीग्राम" to "telegram", "स्पॉटिफाई" to "spotify", "सेटिंग्स" to "settings",
        "कैमरा" to "camera", "फोन" to "phone", "कॉन्टैक्ट्स" to "contacts",
        "कैलकुलेटर" to "calculator", "गैलरी" to "gallery", "वॉल्यूम" to "volume",
        "आवाज" to "awaaz", "आवाज़" to "awaaz", "ब्राइटनेस" to "brightness", "चमक" to "brightness",
        "स्क्रीन" to "screen", "स्क्रीनशॉट" to "screenshot", "लॉक" to "lock", "होम" to "home",
        "बैक" to "back", "वापस" to "wapas", "पीछे" to "peeche", "नीचे" to "neeche",
        "ऊपर" to "upar", "गाना" to "gaana", "गाने" to "gaana", "म्यूजिक" to "music",
        "वीडियो" to "video", "अगला" to "agla", "पिछला" to "pichhla", "बैटरी" to "battery",
        "नोटिफिकेशन" to "notifications", "नोटिफिकेशंस" to "notifications",
        "हवाई" to "airplane", "जहाज" to "", "मोड" to "mode", "साइलेंट" to "silent",
        "वाइब्रेट" to "vibrate", "पहला" to "pehla", "दूसरा" to "dusra", "तीसरा" to "teesra",
        "चौथा" to "chautha", "पांचवा" to "paanchva", "सर्च" to "search", "कॉल" to "call",
        "प्ले" to "play", "पॉज" to "pause", "नेक्स्ट" to "next", "स्किप" to "skip"
    ).associate { norm(it.first) to it.second }

    private fun latinize(text: String): String {
        if (text.none { it in '\u0900'..'\u097F' }) return text
        return text.split(" ")
            .map { DEVANAGARI[norm(it)] ?: it }
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .replace("wi fi", "wifi")
    }

    // Words that tell us the sentence is Hinglish (English commands skip the rules).
    private val HINGLISH = Regex(
        """\b(?:karo|kar|kholo|khol|chalu|chalao|chala|band|bhejo|bhej|dhundo|khojo|khoj|lagao|laga|bajao|baja|sunao|suna|jao|dikhao|dikha|batao|bata|hatao|hata|badhao|badha|ghatao|ghata|rakho|daalo|dalo|lo|nikalo|jalao|jala|bujhao|bujha|bolo|dekho|ko|ka|ki|ke|mein|me|par|pe|se|aur|wapas|agla|agli|pichhla|pichhli|pehla|pahla|dusra|doosra|teesra|chautha|paanchva|awaaz|neeche|upar|peeche|rok|roko|dobara|mera|mere|meri|do|jodo|guna|bhaag)\b"""
    )

    private const val SEARCHV =
        """(?:search\s+karke\s+dikhao|search\s+kar\s+do|search\s+karo|search\s+kar|dhundo|khojo|khoj\s+karo|khoj\s+do|find\s+karo|find\s+kar\s+do)"""
    private const val PLAYV =
        """(?:play\s+karo|play\s+kar\s+do|chalao|chala\s+do|chalu\s+karo|chalu\s+kar\s+do|start\s+karo|start\s+kar\s+do|bajao|baja\s+do|laga\s+do|lagao|sunao|suna\s+do)"""
    private const val CALLV =
        """(?:call|phone|ring|dial)\s+(?:karo|kar\s+do|lagao|laga\s+do)"""
    private const val OPENV =
        """(?:kholo|khol\s+do|khol\s+de|open\s+karo|open\s+kar\s+do|launch\s+karo|launch\s+kar\s+do|chalu\s+karo|chalu\s+kar\s+do|start\s+karo|shuru\s+karo)"""
    private const val APPS =
        """(youtube|yt|google\s+maps|googlemaps|maps|google|chrome|browser|spotify)"""

    private val APP_PREFIX = Regex(
        """^$APPS\s+(?:(?:par|pe|mein|me|se)\s+|(?:kholo|khol\s+do|open\s+karo|launch\s+karo|chalu\s+karo)\s+(?:aur|and)\s+)(.+)$"""
    )
    private val SEARCH_TAIL = Regex("""^(.+?)\s+(?:ko\s+)?$SEARCHV$""")
    private val PLAY_TAIL = Regex("""^(.+?)\s+$PLAYV$""")
    private val APP_MIDDLE = Regex("""^(.+?)\s+(youtube|yt|spotify)\s+(?:par|pe|mein|me)\s+$PLAYV$""")
    private val GENERIC_MUSIC = Regex("""(?:music|ga+n+[ae]|songs?)""")

    private val OPEN_CONTACTS = Regex(
        """^(?:mere\s+)?contacts?\s+(?:kholo|khol\s+do|open\s+karo|dikhao|dikha\s+do|chalu\s+karo)$"""
    )
    private val CONTACT_A = Regex(
        """^(.+?)\s+(?:ko\s+)?(?:mere\s+)?contacts?\s+(?:mein|me)\s+(?:$SEARCHV|dekho|dikhao)$"""
    )
    private val CONTACT_B = Regex(
        """^(?:mere\s+)?contacts?\s+(?:mein|me)\s+(.+?)\s+(?:ko\s+)?(?:$SEARCHV|dekho|dikhao)$"""
    )
    private val CONTACT_C = Regex(
        """^(.+?)\s+ka\s+(?:contact|number)\s+(?:(?:mere\s+)?contacts?\s+(?:mein|me)\s+)?(?:dikhao|dikha\s+do|dekho|batao)$"""
    )

    private val VOICE_CALL = Regex("""^(.+?)\s+ko\s+voice\s+call\s+(?:karo|kar\s+do)$""")
    private val CALL_RE = Regex("""^(.+?)\s+(?:(?:ko|par|pe)\s+)?$CALLV$""")

    private val SEARCH_GOOGLE_KARO = Regex("""^(.+?)\s+google\s+karo$""")
    private val SEARCH_ABOUT = Regex(
        """^(.+?)\s+ke\s+(?:baare|bare)\s+(?:mein|me)\s+(?:google\s+(?:par|pe)\s+)?$SEARCHV$"""
    )
    private val SEARCH_WEB = Regex(
        """^(.+?)\s+(?:ko\s+)?(?:(?:(?:internet|online|net)\s+(?:par|pe)|online)\s+)?$SEARCHV$"""
    )

    private val ORDINALS = mapOf(
        "pehla" to "first", "pahla" to "first", "pehle" to "first", "first" to "first", "1st" to "first",
        "dusra" to "second", "doosra" to "second", "second" to "second", "2nd" to "second",
        "teesra" to "third", "tisra" to "third", "third" to "third", "3rd" to "third",
        "chautha" to "fourth", "chauthi" to "fourth", "fourth" to "fourth", "4th" to "fourth",
        "paanchva" to "fifth", "panchva" to "fifth", "paanchwa" to "fifth", "fifth" to "fifth", "5th" to "fifth"
    )
    private val VIDEO_PICK = Regex(
        """^(${ORDINALS.keys.joinToString("|")})\s+(?:video|result|one)\s+(?:play\s+karo|play\s+kar\s+do|chalao|chala\s+do|kholo|khol\s+do|open\s+karo|dekho|watch\s+karo|select\s+karo|click\s+karo|lagao)$"""
    )

    private val MUTE_CMD = Regex("""^(?:(.+?)\s+)?(un)?mute\s+(?:karo|kar\s+do)$""")
    private val MUTE_OFF = Regex("""^(?:(?:phone|awaaz)\s+)?mute\s+(?:hata\s+do|hatao|off\s+karo)$""")
    private val SOUND_BACK = Regex(
        """^(awaaz|volume|sound)\s+(?:wapas\s+)?(?:lao|chalu\s+karo|chalu\s+kar\s+do|on\s+karo|on\s+kar\s+do)$"""
    )
    private val SOUND_OFF = Regex("""^(?:awaaz|volume|sound)\s+(?:band\s+karo|band\s+kar\s+do|off\s+karo)$""")
    private val RINGTONE = Regex(
        """^ringtone(?:\s+mode)?\s+(band\s+karo|band\s+kar\s+do|off\s+karo|chalu\s+karo|chalu\s+kar\s+do|on\s+karo|on\s+kar\s+do|enable\s+karo)$"""
    )
    private val NORMAL_KARO = Regex("""^(?:phone\s+|mobile\s+)?normal\s+(?:mode\s+)?(?:mein\s+)?(?:karo|kar\s+do)$""")
    private val SILENT_ON = Regex(
        """^(?:phone\s+|mobile\s+)?silent\s+(?:karo|kar\s+do|(?:par|pe)\s+(?:rakho|daalo|dalo|karo|kar\s+do))$"""
    )
    private val SILENT_OFF = Regex(
        """^(?:phone\s+|mobile\s+)?silent\s+(?:mode\s+)?(?:se\s+)?(?:hata\s+do|hatao)$"""
    )

    private val MEDIA_NEXT = Regex(
        """^(?:(?:is|ye)\s+(?:ga+n[ae]|video|song|track)\s+(?:ko\s+)?)?(?:next|agla|agli|skip)(?:\s+(?:song|ga+n[ae]|track|video|one))?(?:\s+(?:karo|kar\s+do|chalao|chala\s+do|lagao|laga\s+do|play\s+karo))?$"""
    )
    private val MEDIA_PREV = Regex(
        """^(?:wapas\s+)?(?:previous|pich+l[ae]|last|pehle\s+wala)(?:\s+(?:song|ga+n[ae]|track|video|one))?(?:\s+wapas)?(?:\s+(?:karo|kar\s+do|chalao|chala\s+do|lagao|laga\s+do|play\s+karo))?$"""
    )
    private val MEDIA_PAUSE = Regex(
        """^(?:(?:music|ga+n[ae]|video|playback|song)\s+(?:pause|stop|rok\s+do|roko|band)(?:\s+(?:karo|kar\s+do))?|(?:pause|stop)(?:\s+(?:karo|kar\s+do))?)$"""
    )
    private val MEDIA_PLAY = Regex(
        """^(?:(?:music|ga+n[ae]|video|playback|song)\s+(?:chalao|chala\s+do|play\s+karo|play\s+kar\s+do|resume\s+karo|continue\s+karo|chalu\s+karo|chalu\s+kar\s+do|resume|play)|play\s+karo|dobara\s+chalao|dobara\s+chala\s+do|wapas\s+play\s+karo|resume\s+karo|continue\s+karo)$"""
    )

    private val NUM3 = Regex("""\b(\d{1,3})\b""")
    private val MAX_RE = Regex("""\b(?:maximum|max|full)\b""")
    private val MIN_RE = Regex("""\b(?:minimum|min)\b""")
    private val BRIGHT_RE = Regex(
        """\bbrightness\b|\b(?:screen|display)\b.*\b(?:bright|dim|dark)\b"""
    )
    private val VOLUME_RE = Regex("""\b(?:volume|awaaz)\b|\bsound\b(?!\s+mode)""")
    private val B_UP = Regex("""\b(?:badhao|badha\s+do|increase|upar|zyada|jyada|tez|bright|brighter)\b""")
    private val B_DOWN = Regex("""\b(?:kam|ghatao|ghata\s+do|decrease|neeche|dim|dark|dheema|halki|halka|low)\b""")
    private val V_UP = Regex("""\b(?:badhao|badha\s+do|increase|up|tez|loud|louder|zyada|jyada)\b""")
    private val V_DOWN = Regex("""\b(?:kam|ghatao|ghata\s+do|decrease|down|dheema|dheemi|halki|halka|low|quieter)\b""")

    private val OFF_PHRASE = Regex(
        """\b(?:band(?:\s+karo|\s+kar\s+do)?|off(?:\s+karo|\s+kar\s+do)?|disable(?:\s+karo|\s+kar\s+do)?|deactivate(?:\s+karo|\s+kar\s+do)?|stop(?:\s+karo|\s+kar\s+do)?|bujhao|bujha\s+do|hatao|hata\s+do)\b"""
    )
    private val ON_PHRASE = Regex(
        """\b(?:chalu(?:\s+karo|\s+kar\s+do)?|on(?:\s+karo|\s+kar\s+do)?|enable(?:\s+karo|\s+kar\s+do)?|activate(?:\s+karo|\s+kar\s+do)?|start(?:\s+karo|\s+kar\s+do)?|connect(?:\s+karo|\s+kar\s+do)?|jalao|jala\s+do|(?:mein|me)\s+(?:daalo|dalo|karo|daal\s+do))\b"""
    )
    private val DEVICE_NOUNS = listOf(
        Regex("""\b(?:wifi|wireless)\b""") to "wifi",
        Regex("""\bbluetooth\b""") to "bluetooth",
        Regex("""\b(?:flashlight|torch|flash)\b""") to "flashlight",
        Regex("""\b(?:airplane(?:\s+mode)?|flight\s+mode)\b""") to "airplane mode",
        Regex("""\bbattery\s+(?:saver|saving(?:\s+mode)?|bachane\s+wala(?:\s+mode)?)\b|\bpower\s+saving(?:\s+mode)?\b""") to "battery saver",
        Regex("""\b(?:auto\s+rotat(?:e|ion)|(?:screen\s+)?rotation)\b""") to "auto rotate",
        Regex("""\bvibrat(?:e|ion)(?:\s+mode)?\b""") to "vibration",
        Regex("""\b(?:dnd|do\s+not\s+disturb)(?:\s+mode)?\b""") to "dnd",
        Regex("""\bsilent\s+mode\b""") to "silent mode",
        Regex("""\b(?:normal|ring|sound|ringtone)\s+mode\b""") to "normal mode"
    )

    private val SETTINGS_JAO = Regex("""^settings\s+(?:mein|me)\s+jao$""")
    private val OPEN_APP = Regex("""^(.+?)\s+$OPENV$""")
    private val OWNER = Regex("""^(?:mere|mera|meri|apne|apna|apni)\s+""")

    private fun person(name: String) = name.trim().replace(OWNER, "")

    /**
     * Converts supported Hindi/Hinglish command phrases into the
     * English phrases already understood by CommandProcessor.
     *
     * IMPORTANT:
     * Use this only for command routing.
     * Do not use it for WhatsApp message extraction or contact names.
     */
    fun normalizeForRouting(raw: String): String {
        var t = soften(canonicalVerbs(latinize(clean(raw))))

        // "phone ka wifi band karo" -> "wifi band karo"
        t = t.replace(Regex("""\b(?:phone|mobile)\s+(?:ka|ki|ke|ko)\s+"""), "")
        t = t.replace(Regex("""\b(?:a|aa)[wv]a+[zj]\b"""), "awaaz")
        t = t.replace(Regex("""\bn(?:ee?|i)che?y?\b"""), "neeche")
        t = t.replace(Regex("""\b(?:oo?|u)par\b"""), "upar")
        t = t.replace(Regex("""\b(?:pee|pi)ch+e\b"""), "peeche")
        t = t.replace(Regex("""\bpich+l[ae]\b"""), "pichhla")
        t = t.replace(Regex("""\bpich+li\b"""), "pichhli")
        t = t.replace(Regex("\\s+"), " ").trim()

        // speech-to-text often writes "par" as "per"
        t = t.replace(Regex("""\b(youtube|yt|spotify|whatsapp) per\b"""), "$1 par")

        // already English: don't let words inside a song name trigger other rules
        if (Regex("""^play .+ (?:on|in) (?:youtube|yt|spotify)$""").matches(t)) return t

        if (!HINGLISH.containsMatchIn(t)) return t

        return route(NumberWords.toDigits(t)) ?: t
    }

    private fun route(t: String): String? {

        // ---- 1. "<app> par <query> search karo" / "spotify par <song> chalao" ----
        APP_PREFIX.matchEntire(t)?.let { m ->
            val app = m.groupValues[1].replace(Regex("\\s+"), " ")
            val rest = m.groupValues[2]

            SEARCH_TAIL.matchEntire(rest)?.let {
                return "search ${it.groupValues[1].trim()} on $app"
            }

            if (app == "spotify" || app == "youtube" || app == "yt") {
                PLAY_TAIL.matchEntire(rest)?.let {
                    val song = it.groupValues[1].trim()
                    val what = if (app == "spotify" && GENERIC_MUSIC.matches(song)) "music" else song
                    return "play $what on $app"
                }
            }
        }

        // "man mera youtube par chalao"
        APP_MIDDLE.matchEntire(t)?.let {
            return "play ${it.groupValues[1]} on ${it.groupValues[2]}"
        }

        // ---- 2. Contacts ----
        if (OPEN_CONTACTS.matches(t)) return "open contacts"

        CONTACT_B.matchEntire(t)?.let { return "find ${person(it.groupValues[1])} in contacts" }
        CONTACT_A.matchEntire(t)?.let { return "find ${person(it.groupValues[1])} in contacts" }
        CONTACT_C.matchEntire(t)?.let { return "find ${person(it.groupValues[1])} in contacts" }

        // ---- 3. Calls ----
        VOICE_CALL.matchEntire(t)?.let { return "call ${person(it.groupValues[1])} on whatsapp" }
        CALL_RE.matchEntire(t)?.let { return "call ${person(it.groupValues[1])}" }

        // ---- 4. General web search ----
        SEARCH_GOOGLE_KARO.matchEntire(t)?.let { return "search ${it.groupValues[1].trim()}" }
        SEARCH_ABOUT.matchEntire(t)?.let { return "search ${it.groupValues[1].trim()}" }
        SEARCH_WEB.matchEntire(t)?.let { return "search ${it.groupValues[1].trim()}" }

        // ---- 5. YouTube result selection ----
        VIDEO_PICK.matchEntire(t)?.let {
            return "play ${ORDINALS.getValue(it.groupValues[1])} video"
        }

        // ---- 6. Mute, ringtone, silent, normal ----
        MUTE_OFF.matchEntire(t)?.let { return "unmute" }

        MUTE_CMD.matchEntire(t)?.let { m ->
            val target = m.groupValues[1].trim()
            val word = if (m.groupValues[2].isNotEmpty()) "unmute" else "mute"
            val silentTargets = setOf(
                "phone", "ringer", "notification", "notifications", "call", "calls", "everything"
            )
            return if (target in silentTargets) "$word $target" else word
        }

        SOUND_BACK.matchEntire(t)?.let {
            return if (it.groupValues[1] == "sound" && "wapas" !in t) "normal mode" else "unmute"
        }
        if (SOUND_OFF.matches(t)) return "mute"

        RINGTONE.matchEntire(t)?.let {
            val first = it.groupValues[1]
            return if (first.startsWith("band") || first.startsWith("off")) {
                "turn on silent mode"
            } else {
                "normal mode"
            }
        }

        if (NORMAL_KARO.matches(t)) return "normal mode"
        if (SILENT_OFF.matches(t)) return "turn off silent mode"
        if (SILENT_ON.matches(t)) return "turn on silent mode"

        // ---- 7. Music / video buttons ----
        if (MEDIA_NEXT.matches(t)) return "next"
        if (MEDIA_PREV.matches(t)) return "previous"
        if (MEDIA_PAUSE.matches(t)) return "pause"
        if (MEDIA_PLAY.matches(t)) return "play"

        // ---- 8. Brightness ----
        if (BRIGHT_RE.containsMatchIn(t)) {
            val n = NUM3.find(t)?.groupValues?.get(1)
            return when {
                n != null -> "set brightness $n percent"
                MAX_RE.containsMatchIn(t) -> "set brightness 100 percent"
                MIN_RE.containsMatchIn(t) -> "set brightness 1 percent"
                B_UP.containsMatchIn(t) -> "increase brightness"
                B_DOWN.containsMatchIn(t) -> "decrease brightness"
                else -> null
            }
        }

        // ---- 9. Volume ----
        if (VOLUME_RE.containsMatchIn(t)) {
            val n = NUM3.find(t)?.groupValues?.get(1)
            return when {
                n != null -> "set volume $n percent"
                MAX_RE.containsMatchIn(t) -> "set volume 100 percent"
                MIN_RE.containsMatchIn(t) -> "set volume 0 percent"
                V_UP.containsMatchIn(t) -> "increase volume"
                V_DOWN.containsMatchIn(t) -> "decrease volume"
                else -> null
            }
        }

        // ---- 10. On/off switches: wifi, bluetooth, torch, airplane, saver, rotation ... ----
        for ((noun, name) in DEVICE_NOUNS) {
            if (!noun.containsMatchIn(t)) continue

            val off = OFF_PHRASE.containsMatchIn(t)
            val on = !off && ON_PHRASE.containsMatchIn(t)

            return when {
                name == "normal mode" && off -> "turn on silent mode"
                name == "normal mode" -> "normal mode"
                off -> "turn off $name"
                on -> "turn on $name"
                name == "vibration" -> "vibrate"
                else -> name
            }
        }

        // ---- 11. Battery, screenshot, lock ----
        if (Regex("""\bbattery\b""").containsMatchIn(t)) return "battery status"
        if (Regex("""\bscreenshot\b|\bscreen\s+capture\b""").containsMatchIn(t)) return "take screenshot"
        if (Regex("""\block\b""").containsMatchIn(t) &&
            Regex("""\b(?:karo|kar\s+do)\b""").containsMatchIn(t)
        ) {
            return "lock phone"
        }

        // ---- 12. Navigation ----
        if (Regex("""\bhome\b""").containsMatchIn(t)) return "go home"
        if (Regex("""\bquick\s+(?:settings|panel)\b""").containsMatchIn(t)) return "quick settings"
        if (Regex("""\brecents?\b|\brecent\s+(?:apps?|applications?)\b|\bapp\s+switcher\b|\bmultitasking\b|\b(?:background|open)\s+apps\b""")
                .containsMatchIn(t)
        ) {
            return "recent apps"
        }
        if (Regex("""\bnotifications?\b""").containsMatchIn(t)) return "show notifications"

        if (Regex("""\b(?:scroll|swipe)\b|\bpage\s+(?:upar|neeche)\b|^(?:upar|neeche)\s+jao$""")
                .containsMatchIn(t)
        ) {
            val up = Regex("""\b(?:upar|up)\b""").containsMatchIn(t)
            return if (up) "scroll up" else "scroll down"
        }

        if (Regex("""\bback\b|\bpeeche\b|^wapas\s+jao$|\bpichhli\s+screen\b|\bprevious\s+screen\b""")
                .containsMatchIn(t)
        ) {
            return "go back"
        }

        // ---- 13. Open an app ----
        if (SETTINGS_JAO.matches(t)) return "open settings"

        OPEN_APP.matchEntire(t)?.let {
            var name = person(it.groupValues[1])
            if (Regex("""^(?:phone|mobile)\s+settings$""").matches(name)) name = "settings"
            return "open $name"
        }

        return null
    }
}

/**
 * Turns spoken numbers into digits:
 * "set brightness to fifty percent" -> "... 50 percent".
 *
 * Existing number conversion logic is unchanged.
 */
object NumberWords {

    private val UNITS = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16,
        "seventeen" to 17, "eighteen" to 18, "nineteen" to 19
    )

    private val TENS = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )

    fun toDigits(text: String): String {
        val tokens = text.split(" ")
        val out = ArrayList<String>()
        var i = 0

        while (i < tokens.size) {
            val parsed = parseNumber(tokens, i)

            if (parsed != null) {
                out.add(parsed.first)
                i = parsed.second
            } else {
                out.add(tokens[i])
                i++
            }
        }

        return out.joinToString(" ")
    }

    private fun isNumberWord(word: String) =
        word in UNITS || word in TENS || word == "hundred" || word == "thousand"

    private fun parseNumber(
        tokens: List<String>,
        start: Int
    ): Pair<String, Int>? {

        var index = start
        var total = 0
        var current = 0
        var any = false
        var previous = ""

        while (index < tokens.size) {
            val word = tokens[index]

            when {
                word in UNITS -> {
                    current += UNITS.getValue(word)
                    any = true
                }

                word in TENS -> {
                    current += TENS.getValue(word)
                    any = true
                }

                word == "hundred" && any -> {
                    current = (if (current == 0) 1 else current) * 100
                }

                word == "thousand" && any -> {
                    total += (if (current == 0) 1 else current) * 1000
                    current = 0
                }

                word == "and" && any &&
                        (previous == "hundred" || previous == "thousand") &&
                        index + 1 < tokens.size &&
                        isNumberWord(tokens[index + 1]) -> {
                    // Supports "one hundred and five".
                }

                else -> break
            }

            previous = word
            index++
        }

        if (!any) return null

        var result = (total + current).toString()

        // Decimals: "three point five"
        if (
            index + 1 < tokens.size &&
            tokens[index] == "point" &&
            tokens[index + 1] in UNITS
        ) {
            val digits = StringBuilder()
            var j = index + 1

            while (
                j < tokens.size &&
                tokens[j] in UNITS &&
                UNITS.getValue(tokens[j]) < 10
            ) {
                digits.append(UNITS.getValue(tokens[j]))
                j++
            }

            if (digits.isNotEmpty()) {
                result = "$result.$digits"
                index = j
            }
        }

        return result to index
    }

    /**
     * "first" -> 1, "3rd" -> 3, "top most" -> 1, "pehla" -> 1, "teesra" -> 3.
     */
    fun ordinal(word: String): Int? = when (word.trim()) {
        "first", "1st", "1", "one", "top", "topmost", "top most",
        "pehla", "pahla", "pehli", "pehle", "ek" -> 1

        "second", "2nd", "2", "two",
        "dusra", "doosra", "dusri", "dusre", "doosre", "do" -> 2

        "third", "3rd", "3", "three",
        "teesra", "tisra", "tisri", "teesre", "teen" -> 3

        "fourth", "4th", "4", "four",
        "chautha", "chauthi", "char", "chaar" -> 4

        "fifth", "5th", "5", "five",
        "paanchva", "panchva", "paanchwa", "paanch", "panch" -> 5

        else -> null
    }
}