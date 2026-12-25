package com.vishesh.jarvis

import android.app.Activity
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var output: TextView
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.rgb(3, 10, 28))
        }

        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 32f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        output = TextView(this).apply {
            text = "Hello! I am JARVIS."
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(12, 48, 12, 48)
        }

        val button = Button(this).apply {
            text = "SPEAK TO JARVIS"
            setOnClickListener { listen() }
        }

        root.addView(title)
        root.addView(output)
        root.addView(button)

        setContentView(root)
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            respond("Speech recognition is not available.")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        }

        startActivityForResult(intent, 101)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 101 && resultCode == RESULT_OK) {
            val spoken = data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()

            if (!spoken.isNullOrBlank()) {
                respond(answer(spoken))
            }
        }
    }

    private fun answer(message: String): String {
        val q = message.lowercase(Locale.ROOT)

        return when {
            "time" in q || "समय" in q || "kitne baje" in q ->
                "Abhi samay hai " +
                SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

            "date" in q || "tarikh" in q ->
                "Aaj ki date hai " +
                SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())

            "your name" in q || "tumhara naam" in q ->
                "I am JARVIS, your personal assistant."

            "hello" in q || "hi" in q || "namaste" in q ->
                "Hello! Main JARVIS hoon. Bataiye kya help karun?"

            else -> "Aapne kaha: $message"
        }
    }

    private fun respond(message: String) {
        output.text = message
        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "jarvis_reply"
        )
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "IN")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
