package com.example.vani.commands

import android.content.Context

/** What the user wants. [name] is null when nobody was mentioned. */
data class CallRequest(val name: String?, val whatsApp: Boolean, val video: Boolean = false, val refused: Boolean = false)

/** Understands the many ways people ask for a call in Hinglish or English. */
object CallParser {

    private const val V = """(?:call|phone|fone|ring|dial)"""
    private const val DO = """(?:karo|kar do|kar|karna|karni|lagao|laga do|laga|lagana|milao|mila do|mila|milana|maro|maar do|maar)"""
    private const val HAI = """(?: (?:hai|he|tha|chahiye))?"""

    // tried in this order; group 1 is always the name
    private val PATTERNS = listOf(
        // "call karo mayur ko", "phone lagao papa ko", "call karo mayur"
        Regex("""^$V $DO (.+?)(?: (?:ko|par|pe))?$"""),
        // "mayur ko call", "mayur ko phone lagana hai"
        Regex("""^(.+?) (?:ko|par|pe) (?:ek )?$V(?: $DO)?$HAI$"""),
        // "mayur call karo", "mummy se phone milao"
        Regex("""^(.+?) (?:se )?(?:ek )?$V $DO$HAI$"""),
        // "mayur se baat karni hai", "papa se baat karao"
        Regex("""^(.+?) (?:se|ko) baat (?:karni|karna|karao|karwao|kara do|karwa do|karo|kar do)$HAI$"""),
        // "give mayur a call"
        Regex("""^give (.+?) a (?:call|ring)$"""),
        // "call mayur", "i want to call mom", "make a call to dad"
        Regex("""^(?:i want to |i need to |make a )?(?:call|ring|dial)(?: up| to)? (.+?)(?: ko)?$"""),
    )

    private val NO_NAME = Regex("""^(?:(?:ek )?$V $DO|$V $DO hai|call)$""")

    // sentences that belong to other features
    private val OTHER = Regex("""\b(?:bolo|bol do|kaho|likho|message|msg|bhejo|send|saying|text|search|youtube|spotify|play|alarm|timer|remind|reminder|yaad)\b""")

    // words that show the "name" is not a person
    private val NOT_A_NAME = Regex("""\b(?:lock|silent|vibrate|airplane|flight|band|off|on|open|kholo|normal|mode|restart|wifi|torch|recent|last|missed|log|history|recording|settings|conference|karo|lagao)\b""")

    fun parse(raw: String): CallRequest? {
        var t = TextNormalizer.soften(TextNormalizer.canonicalVerbs(TextNormalizer.clean(raw)))

        val whatsApp = "whatsapp" in t
        t = t.replace(Regex("""\bwhatsapp(?: (?:par|per|pe|mein|me|se))?\b"""), " ")
            .replace(Regex("""\b(?:on|using) (?=$|\s)"""), " ")
            .replace(Regex("""\b(?:abhi|jaldi se|jaldi|right now|now)\b"""), " ")
            .replace(Regex("""^(?:mujhe|mere ko|mereko) """), "")
            .replace(Regex("""\s+"""), " ").trim()
            .removeSuffix(" on").removeSuffix(" using")

        if (!Regex("""\b(?:$V|baat)\b""").containsMatchIn(t) || OTHER.containsMatchIn(t)) return null

        val video = Regex("""\bvideo (?:call|phone)\b""").containsMatchIn(t)
        t = t.replace(Regex("""\b(?:video|voice) (?=call|phone)"""), "")

        if (Regex("""\b(?:mat|nahi|nahin|dont|don t)\b""").containsMatchIn(t)) {
            return CallRequest(null, whatsApp, refused = true)
        }
        if (NO_NAME.matches(t)) return CallRequest(null, whatsApp, video)

        for (pattern in PATTERNS) {
            val found = pattern.matchEntire(t) ?: continue
            val name = found.groupValues[1]
                .replace(Regex("""^(?:mere|mera|meri|apne|apni|apna|my) """), "")
                .replace(Regex(""" (?:ko|se)$"""), "")
                .trim()
            if (name.isBlank() || NOT_A_NAME.containsMatchIn(name)) return null
            return CallRequest(name, whatsApp, video)
        }
        return null
    }
}

object CallCommands {

    fun handle(context: Context, raw: String): CommandResult? {
        val request = CallParser.parse(raw) ?: return null
        val name = request.name
        return when {
            request.refused -> ok("Okay, I won't call.")
            request.video -> fail("I can't make video calls yet. Say “${name ?: "Karan"} ko call karo” for a voice call.")
            name == null -> fail("Who should I call? Say “Karan ko call karo”.")
            request.whatsApp -> WhatsAppActions.call(context, name)
            else -> PhoneActions.call(context, name)
        }
    }
}