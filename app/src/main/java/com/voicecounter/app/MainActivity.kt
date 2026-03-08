package com.voicecounter.app

import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.voicecounter.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var speechRecognizer: SpeechRecognizer

    private var total: Int = 0
    private val history = mutableListOf<Int>()
    private var isListening = false

    // ── Permiso de micrófono ─────────────────────────────────────────────────

    private val requestMicPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startListening()
            else showStatus("Se necesita permiso de micrófono para usar la app", isError = true)
        }

    // ── Ciclo de vida ────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupSpeechRecognizer()
        setupButtons()
        updateUI()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::speechRecognizer.isInitialized) speechRecognizer.destroy()
    }

    // ── SpeechRecognizer ─────────────────────────────────────────────────────

    private fun setupSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showStatus("Reconocimiento de voz no disponible en este dispositivo", isError = true)
            binding.btnMic.isEnabled = false
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = setListeningState(true)
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) = updateMicPulse(rmsdB)
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech()  = setListeningState(false)

            override fun onError(error: Int) {
                setListeningState(false)
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH      -> "No reconocí ningún número, intenta de nuevo"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No detecté voz, presiona el micrófono"
                    SpeechRecognizer.ERROR_AUDIO         -> "Error de audio"
                    SpeechRecognizer.ERROR_NETWORK       -> "Sin conexión (necesaria la primera vez)"
                    else -> "Error al escuchar (código $error)"
                }
                showStatus(msg, isError = true)
            }

            override fun onResults(results: Bundle?) {
                setListeningState(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val recognized = matches?.firstOrNull() ?: return
                processRecognizedText(recognized)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull() ?: return
                binding.tvStatus.text = "\"$partial\""
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun processRecognizedText(text: String) {
        val number = SpanishNumberParser.parse(text)
        if (number != null && number > 0) {
            history.add(number)
            total += number
            updateUI()
            animateTotal()
            showStatus("+$number  →  escuché: \"$text\"")
        } else {
            showStatus("No entendí un número en: \"$text\"", isError = true)
        }
    }

    // ── Botones ──────────────────────────────────────────────────────────────

    private fun setupButtons() {
        binding.btnMic.setOnClickListener {
            if (!isListening) {
                if (hasMicPermission()) startListening()
                else requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        binding.btnUndo.setOnClickListener {
            if (history.isNotEmpty()) {
                val last = history.removeLast()
                total -= last
                updateUI()
                showStatus("↩ Deshecho: -$last")
            }
        }

        binding.btnReset.setOnClickListener {
            total = 0
            history.clear()
            updateUI()
            showStatus("✓ Contador reiniciado")
        }
    }

    // ── Reconocimiento de voz ────────────────────────────────────────────────

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CL")         // Español Chile
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }
        speechRecognizer.startListening(intent)
    }

    // ── UI ───────────────────────────────────────────────────────────────────

    private fun updateUI() {
        binding.tvTotal.text = total.toString()

        // Historial: últimos 8 números en columna, más reciente arriba
        val lines = history.takeLast(8).reversed().mapIndexed { idx, n ->
            if (idx == 0) "+ $n" else "+$n"
        }
        binding.tvHistory.text = if (lines.isEmpty()) "—" else lines.joinToString("  ·  ")

        binding.btnUndo.isEnabled = history.isNotEmpty()
        binding.btnUndo.alpha     = if (history.isNotEmpty()) 1f else 0.4f

        // Contador de ítems
        val count = history.size
        binding.tvCount.text = "$count ${if (count == 1) "ítem" else "ítems"}"
    }

    private fun setListeningState(listening: Boolean) {
        isListening = listening
        binding.btnMic.isSelected = listening
        binding.btnMic.text = if (listening) "🔴  Escuchando…" else "🎙  Hablar"
        binding.micWave.visibility = if (listening) View.VISIBLE else View.INVISIBLE
    }

    private fun showStatus(msg: String, isError: Boolean = false) {
        binding.tvStatus.text = msg
        binding.tvStatus.setTextColor(
            if (isError) getColor(R.color.error) else getColor(R.color.success)
        )
    }

    private fun updateMicPulse(rms: Float) {
        val scale = 1f + (rms.coerceIn(0f, 10f) / 10f) * 0.3f
        binding.micWave.animate().scaleX(scale).scaleY(scale).setDuration(80).start()
    }

    private fun animateTotal() {
        val scaleX = ObjectAnimator.ofFloat(binding.tvTotal, "scaleX", 1f, 1.15f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.tvTotal, "scaleY", 1f, 1.15f, 1f)
        AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            duration = 300
            interpolator = OvershootInterpolator()
            start()
        }
    }

    private fun hasMicPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
}
