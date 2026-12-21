        package ai.androidassistant.core.voice
        interface SpeechInput { fun isAvailable(): Boolean }
interface SpeechOutput { fun speak(text: String) }
