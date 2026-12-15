package app.dadsdiary.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DictationState(
    val listening: Boolean = false,
    /** Microphone level 0..1 for the on-screen meter. */
    val level: Float = 0f,
    val error: DictationError? = null,
    /** True when listening stopped by itself after a long silence. */
    val stoppedForSilence: Boolean = false,
)

/**
 * Keeps dictation going until Dad taps stop. Android's recogniser stops after
 * each pause, so this restarts it, adding each finished stretch of speech to the
 * text. Words still being recognised are shown live and replaced when final.
 *
 * Plain Kotlin, driven through [SpeechEngine], so it can be unit tested.
 */
class DictationSession(
    private val engine: SpeechEngine,
    private val scope: CoroutineScope,
    /** Called with the whole entry text every time it changes. */
    private val onText: (String) -> Unit,
    /** Stop by itself after this many silent listening rounds in a row (each is ~5–10 s). */
    private val maxSilentRounds: Int = 3,
    private val busyRetryMillis: Long = 400,
    private val maxBusyRetries: Int = 5,
) : SpeechListener {
    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state.asStateFlow()

    private var text = ""     // entry text including every finished stretch of speech
    private var partial = ""  // words still being recognised
    private var silentRounds = 0
    private var busyRetries = 0
    private var retryJob: Job? = null

    init {
        engine.setListener(this)
    }

    fun start(currentText: String) {
        if (_state.value.listening) return
        if (!engine.isAvailable) {
            _state.value = DictationState(error = DictationError.NotAvailable)
            return
        }
        text = currentText
        partial = ""
        silentRounds = 0
        busyRetries = 0
        _state.value = DictationState(listening = true)
        engine.start()
    }

    /** Stops listening, keeping any words already heard. */
    fun stop() {
        if (!_state.value.listening) return
        retryJob?.cancel()
        engine.cancel()
        commitPartial()
        _state.value = DictationState()
    }

    fun clearError() = _state.update { it.copy(error = null, stoppedForSilence = false) }

    fun destroy() {
        stop()
        engine.destroy()
    }

    override fun onReady() {
        busyRetries = 0
    }

    override fun onSpeechStarted() {
        silentRounds = 0
    }

    override fun onLevel(level: Float) {
        if (_state.value.listening) _state.update { it.copy(level = level.coerceIn(0f, 1f)) }
    }

    override fun onPartial(text: String) {
        if (!_state.value.listening) return
        partial = text
        emit()
    }

    override fun onFinal(text: String) {
        if (!_state.value.listening) return
        if (text.isBlank() && partial.isBlank()) {
            // Some recognisers report silence as an empty result.
            onError(SpeechEngine.Failure.NoSpeech)
            return
        }
        if (text.isNotBlank()) partial = text
        commitPartial()
        silentRounds = 0
        engine.start() // keep listening for the next sentence
    }

    override fun onError(error: SpeechEngine.Failure) {
        if (!_state.value.listening) return
        commitPartial()
        when (error) {
            SpeechEngine.Failure.NoSpeech -> {
                silentRounds++
                if (silentRounds >= maxSilentRounds) {
                    _state.value = DictationState(stoppedForSilence = true)
                } else {
                    engine.start()
                }
            }
            SpeechEngine.Failure.Busy -> {
                engine.cancel()
                if (++busyRetries > maxBusyRetries) {
                    _state.value = DictationState(error = DictationError.Other)
                    return
                }
                retryJob = scope.launch {
                    delay(busyRetryMillis)
                    if (_state.value.listening) engine.start()
                }
            }
            else -> {
                engine.cancel()
                _state.value = DictationState(error = error.toDictationError())
            }
        }
    }

    private fun commitPartial() {
        if (partial.isNotBlank()) {
            text = VoiceText.join(text, VoiceText.format(partial))
        }
        partial = ""
        onText(text)
    }

    private fun emit() {
        val live = if (partial.isBlank()) text else VoiceText.join(text, VoiceText.format(partial))
        onText(live)
    }

    private fun SpeechEngine.Failure.toDictationError() = when (this) {
        SpeechEngine.Failure.Network -> DictationError.Network
        SpeechEngine.Failure.NoPermission -> DictationError.NoPermission
        SpeechEngine.Failure.LanguageUnavailable -> DictationError.LanguageUnavailable
        SpeechEngine.Failure.NotAvailable -> DictationError.NotAvailable
        else -> DictationError.Other
    }
}
