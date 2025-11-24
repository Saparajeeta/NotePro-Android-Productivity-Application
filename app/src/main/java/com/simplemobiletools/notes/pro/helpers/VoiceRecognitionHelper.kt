package com.simplemobiletools.notes.pro.helpers

import com.simplemobiletools.notes.pro.helpers.VoskSpeechService

object VoiceRecognitionHelper {

    val supportedLanguages = mapOf(
        "English" to VoskSpeechService.MODEL_ENGLISH,
        "हिंदी (Hindi)" to VoskSpeechService.MODEL_HINDI,
        "ગુજરાતી (Gujarati)" to VoskSpeechService.MODEL_GUJARATI,
        "తెలుగు (Telugu)" to VoskSpeechService.MODEL_TELUGU
    )

    const val LANG_ENGLISH = VoskSpeechService.MODEL_ENGLISH
    const val LANG_HINDI = VoskSpeechService.MODEL_HINDI
}
