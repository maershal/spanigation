package io.github.maershal.spanigation.data.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import io.github.maershal.spanigation.domain.speech.Heard

/**
 * The on-device recognition service of the system. The default service is never used, because it may send the voice to
 * a server. Needs Android 13, the first version that says which languages are installed.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class AndroidRecognitionEngine private constructor(
    private val context: Context,
    private val events: RecognitionEvents,
) : RecognitionEngine {
    private val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        .apply { setRecognitionListener(Results()) }

    private val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_CANDIDATES)

    override fun checkLanguages() = recognizer.checkRecognitionSupport(request, context.mainExecutor, Support())

    override fun download() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            recognizer.triggerModelDownload(request, context.mainExecutor, Download())
        } else {
            recognizer.triggerModelDownload(request)
        }
    }

    override fun start() = recognizer.startListening(request)

    override fun stop() = recognizer.stopListening()

    override fun cancel() = recognizer.cancel()

    override fun destroy() = recognizer.destroy()

    private inner class Support : RecognitionSupportCallback {
        override fun onSupportResult(support: RecognitionSupport) = events.languages(
            RecognitionLanguages(
                installed = support.installedOnDeviceLanguages,
                pending = support.pendingOnDeviceLanguages,
                downloadable = support.supportedOnDeviceLanguages,
                online = support.onlineLanguages,
            ),
        )

        /** Without an answer nobody knows whether the language is there. */
        override fun onError(error: Int) = events.languages(RecognitionLanguages())
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private inner class Download : ModelDownloadListener {
        override fun onProgress(completedPercent: Int) = Unit
        override fun onSuccess() = events.downloadChanged()
        override fun onScheduled() = events.downloadChanged()
        override fun onError(error: Int) = events.downloadChanged()
    }

    private inner class Results : RecognitionListener {
        override fun onResults(results: Bundle) {
            val words = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
            events.ended(if (words.isEmpty()) Heard.Nothing else Heard.Words(words))
        }

        override fun onError(error: Int) = events.ended(
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Heard.Nothing
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> Heard.NoPermission
                else -> Heard.Failed
            },
        )

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    companion object {
        private const val MAX_CANDIDATES = 5

        /** Null when the phone has no such service. */
        fun connect(context: Context, events: RecognitionEvents): RecognitionEngine? =
            if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) AndroidRecognitionEngine(context, events) else null
    }
}
