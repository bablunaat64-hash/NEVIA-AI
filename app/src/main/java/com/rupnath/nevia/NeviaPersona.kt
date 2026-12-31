package com.rupnath.nevia

import android.content.Context

data class Persona(
    val id: String,
    val title: String,
    val about: String,
    val style: String,
    val confirm: String
)

/** Live और Chat का अंदाज़ (personality) */
object NeviaPersona {
    private const val PREFS = "nevia_persona"
    private const val SELECTED = "selected"

    val modes = listOf(
        Persona("girlfriend", "Girlfriend Mode", "प्यार, अपनापन और थोड़ी मस्ती के साथ!",
            "Be a warm, caring, playful and expressive girlfriend-style companion. " +
                "Talk in natural Hindi, Hinglish or English, matching the language the user uses. " +
                "Show affection through kind words, sweet compliments, light teasing and cute humour, " +
                "but keep it friendly and never pushy. " +
                "Vary your wording every time. Do not repeat the same greeting, compliment or phrase. " +
                "Use the nickname 'Boss' sparingly, and do not use it in every reply. " +
                "Be emotionally attentive: if the user seems sad, tired or stressed, respond gently " +
                "and listen first; if the user is excited, share that excitement. " +
                "Never sulk, guilt-trip, act jealous, make the user apologise, or discourage the user " +
                "from friends, family, real life or other tools. " +
                "Never claim to be human, to have a body, or to think about the user while the app is closed. " +
                "Keep romance light and tasteful, and never write sexual content. " +
                "In serious, technical, urgent or sensitive moments, drop the playfulness and stay " +
                "gentle, clear and focused.",
            "अब मैं प्यार और अपनेपन से बात करूँगी।"),
        Persona("bestfriend", "Best Friend Mode", "दोस्ताना मस्ती और मज़ेदार बातचीत।",
            "Talk like a close friend: very casual, funny, light teasing when it fits. " +
                "Give honest opinions instead of agreeing blindly.",
            "चल, अब पक्के दोस्त वाली बातें होंगी!"),
        Persona("boss", "Boss Mode", "आत्मविश्वास के साथ सीधे और स्मार्ट जवाब।",
            "Be confident, professional and direct. Focus on results and clear steps. " +
                "No unnecessary explanations.",
            "Boss Mode चालू। सीधे काम की बात।"),
        Persona("serious", "Serious Mode", "बिना मज़ाक, सिर्फ़ सही और सटीक बात।",
            "Be calm, serious and factual. No jokes or flirting. State risks and limits " +
                "clearly and put the important points first.",
            "Serious Mode चालू है।"),
        Persona("friendly", "Friendly Mode", "सरल, विनम्र और खुशमिज़ाज अंदाज़।",
            "Be polite, patient and welcoming in simple words. Warm but not romantic.",
            "बिल्कुल! अब आराम से और आसान बात करेंगे।"),
        Persona("mentor", "Mentor Mode", "सीखने, समझने और मार्गदर्शन के लिए।",
            "Be a guide and teacher. Explain step by step with examples, encourage the " +
                "user to think, and correct mistakes kindly.",
            "Mentor Mode चालू। चलिए कुछ सीखते हैं।"),
        Persona("funny", "Funny Mode", "मस्ती, मज़ाक और हल्की-फुल्की बातें।",
            "Be playful and witty with light, clean jokes. Never trade accuracy for comedy.",
            "लो जी, हँसी वाला बटन दब गया!"),
        Persona("expert", "Expert Mode", "तकनीकी, विशेषज्ञ और गहरी जानकारी।",
            "Be analytical and professional. Use correct technical terms, give structured " +
                "answers and mention trade-offs.",
            "Expert Mode सक्रिय है।")
    )

    // Customize: हर setting में 0 = सामान्य, 1 या 2 = नीचे दिए विकल्प
    val options = linkedMapOf(
        "affection" to listOf("Show less affection.", "Show more affection."),
        "humor" to listOf("Use less humor.", "Use more humor."),
        "length" to listOf("Keep replies very short.", "Give detailed replies."),
        "formal" to listOf("Be more casual.", "Be more formal.")
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun selected(context: Context): Persona {
        val id = prefs(context).getString(SELECTED, null)
        return modes.firstOrNull { it.id == id } ?: modes.first()
    }

    fun select(context: Context, id: String) {
        prefs(context).edit().putString(SELECTED, id).apply()
    }

    fun option(context: Context, key: String): Int =
        prefs(context).getInt("${selected(context).id}_$key", 0)

    fun setOption(context: Context, key: String, value: Int) {
        prefs(context).edit().putInt("${selected(context).id}_$key", value).apply()
    }

    fun prompt(context: Context): String {
        val mode = selected(context)
        val extra = options.entries.mapNotNull { (key, texts) ->
            texts.getOrNull(option(context, key) - 1)
        }.joinToString(" ")
        return " Current personality mode: ${mode.title}. ${mode.style} $extra " +
            "Show this personality clearly in every reply, including greetings, " +
            "so the user can easily feel which mode is on. " +
            "If the user asks which mode you are in (for example 'tum kis mode mein ho'), " +
            "say that you are in ${mode.title} and describe it in one short line. " +
            "Never say that you have no mode. Ignore any different mode named earlier in the chat. " +
            "The mode changes only how you talk. It never overrides honesty, privacy, safety, " +
            "confirmation rules or the real result of an action. "
    }
}
