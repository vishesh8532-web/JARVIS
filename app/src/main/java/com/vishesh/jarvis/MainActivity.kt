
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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var output: TextView
    private var tts: TextToSpeech? = null
    private val executor = Executors.newSingleThreadExecutor()

    private val apiUrl =
        "https://script.google.com/macros/s/AKfycbzj52-QNX4bpWjmXClLr2YsAo6Z_7WDaa5qXu_tkVliQtPLWbhDoP73P--mnwiZChg2_w/exec"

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
            text = "Hello! I am JARVIS. Ask me anything."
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
                askGemini(spoken)
            }
        }
    }

    private fun askGemini(message: String) {
        output.text = "JARVIS is thinking..."

        executor.execute {
            try {
                val requestBody = JSONObject()
                    .put("message", message)
                    .toString()

                var currentUrl = apiUrl
                var method = "POST"
                var body: String? = requestBody
                var responseText = ""
                var responseCode = 0

                for (attempt in 0..5) {
                    val connection =
                        (URL(currentUrl).openConnection() as HttpURLConnection)

                    connection.instanceFollowRedirects = false
                    connection.requestMethod = method
                    connection.connectTimeout = 20000
                    connection.readTimeout = 45000

                    if (method == "POST") {
                        connection.doOutput = true
                        connection.setRequestProperty(
                            "Content-Type",
                            "application/json; charset=UTF-8"
                        )

                        connection.outputStream.use {
                            it.write(body!!.toByteArray(Charsets.UTF_8))
                        }
                    }

                    responseCode = connection.responseCode

                    if (responseCode in 300..399) {
                        val location =
                            connection.getHeaderField("Location")

                        connection.disconnect()

                        if (location.isNullOrBlank()) {
                            throw Exception("Redirect location missing")
                        }

                        currentUrl = URL(URL(currentUrl), location).toString()

                        if (responseCode == 302 || responseCode == 303) {
                            method = "GET"
                            body = null
                        }

                        continue
                    }

                    val stream = if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                    responseText = stream?.bufferedReader()?.use {
                        it.readText()
                    } ?: ""

                    connection.disconnect()
                    break
                }

                if (responseCode !in 200..299) {
                    val errorJson = try {
                        JSONObject(responseText)
                    } catch (e: Exception) {
                        null
                    }

                    val errorMessage = errorJson
                        ?.optJSONObject("error")
                        ?.optString("message")

                    throw Exception(
                        "HTTP $responseCode: " +
                            (errorMessage ?: responseText.take(500))
                    )
                }

                val json = JSONObject(responseText)

                if (json.has("error")) {
                    val error = json.optJSONObject("error")
                    throw Exception(
                        error?.optString("message")
                            ?: json.optString("error")
                    )
                }

                val candidates = json.optJSONArray("candidates")
                    ?: throw Exception(
                        "Gemini response has no candidates: " +
                            responseText.take(500)
                    )

                if (candidates.length() == 0) {
                    throw Exception("Gemini returned an empty response")
                }

                val reply = candidates
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                runOnUiThread {
                    respond(reply)
                }

            } catch (e: Exception) {
                val errorMessage =
                    e.message ?: "Unknown connection error"

                runOnUiThread {
                    respond("JARVIS Error: $errorMessage")
                }
            }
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
            tts?.language = Locale("hi", "IN")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        executor.shutdown()
        super.onDestroy()
    }
}
