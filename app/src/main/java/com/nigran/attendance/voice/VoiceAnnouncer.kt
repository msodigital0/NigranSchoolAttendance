package com.nigran.attendance.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import com.nigran.attendance.ui.AppLanguage
import java.util.Locale

class VoiceAnnouncer(context: Context) {

    @Volatile
    private var isReady: Boolean = false
    private val tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
            }
        }
    }

    fun announceAttendance(language: AppLanguage, wordToSpeak: String) {
        if (!isReady) return

        when (language) {
            AppLanguage.URDU -> {
                val urduLocale = Locale("ur", "PK")
                val availability = tts.isLanguageAvailable(urduLocale)
                if (availability >= TextToSpeech.LANG_AVAILABLE) {
                    tts.language = urduLocale
                    tts.speak(wordToSpeak, TextToSpeech.QUEUE_FLUSH, null, "nigran_present_ur")
                } else {
                    // اردو آواز فون میں نہ ہو تو انگریزی "Present"
                    tts.language = Locale.ENGLISH
                    tts.speak("Present", TextToSpeech.QUEUE_FLUSH, null, "nigran_present_fallback")
                }
            }

            AppLanguage.ENGLISH -> {
                tts.language = Locale.ENGLISH
                tts.speak(wordToSpeak, TextToSpeech.QUEUE_FLUSH, null, "nigran_present_en")
            }
        }
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
