package app.dadsdiary.voice

/** Why listening stopped with a problem. */
enum class DictationError { NotAvailable, NoPermission, Network, LanguageUnavailable, Other }

/** What the speech engine reports back. Calls arrive on the main thread. */
interface SpeechListener {
    fun onReady() {}
    fun onSpeechStarted() {}
    fun onLevel(level: Float) {}
    fun onPartial(text: String)
    fun onFinal(text: String)
    fun onError(error: SpeechEngine.Failure)
}

/** A speech recogniser that listens for one stretch of speech at a time. */
interface SpeechEngine {
    enum class Failure { NoSpeech, Busy, Network, NoPermission, LanguageUnavailable, NotAvailable, Other }

    val isAvailable: Boolean
    fun setListener(listener: SpeechListener)
    fun start()
    fun cancel()
    fun destroy()
}
