package com.friday.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private lateinit var tts: TextToSpeech
    private var speech: SpeechRecognizer? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("friday", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()
        requestPermissionsIfNeeded()
    }

    private fun buildUi() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 24)
            setBackgroundColor(0xFF101827.toInt())
        }
        val heading = TextView(this).apply {
            text = "F R I D A Y"
            textSize = 30f; gravity = Gravity.CENTER
            setTextColor(0xFF8EDBFF.toInt())
        }
        status = TextView(this).apply {
            text = "Your personal Android assistant"
            textSize = 14f; gravity = Gravity.CENTER
            setTextColor(0xFFCAD5E2.toInt())
        }
        transcript = TextView(this).apply {
            text = "Tap the microphone and speak a command."
            textSize = 17f; gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(12, 32, 12, 32)
        }
        layout.addView(heading)
        layout.addView(status)
        layout.addView(transcript)
        addButton(layout, "🎙  Speak to FRIDAY") { listen() }
        addButton(layout, "Notification access") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        addButton(layout, "Set Gemini API key") { setGeminiKey() }
        addButton(layout, "Stop recording") {
            startService(Intent(this, RecordingService::class.java).setAction("STOP"))
            say("Recording stopped.")
        }
        addButton(layout, "Help / commands") {
            show("Try: open YouTube; search YouTube for lo-fi music; read messages; start recording; stop recording; search the web for ...; ask Gemini ...")
        }
        setContentView(layout)
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this).apply { text = label; isAllCaps = false }
        parent.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 })
        b.setOnClickListener { action() }
    }

    private fun requestPermissionsIfNeeded() {
        val needed = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), 10)
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts.language = Locale.getDefault()
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            show("Speech recognition is unavailable on this device."); return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionsIfNeeded(); show("Please grant microphone permission."); return
        }
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { show("Listening…") }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                show("You: $words")
                handleCommand(words)
            }
            override fun onError(error: Int) { show("Didn't catch that. Tap Speak and try again.") }
            override fun onBeginningOfSpeech() {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onRmsChanged(rmsdB: Float) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to FRIDAY")
        }
        speech?.startListening(intent)
    }

    private fun handleCommand(raw: String) {
        val c = raw.trim()
        val lower = c.lowercase(Locale.getDefault())
        when {
            lower.startsWith("open ") -> launchApp(c.substringAfter(" ", "").trim())
            lower.startsWith("search youtube for ") ->
                youtube(c.substringAfter("search youtube for ", ""))
            lower.startsWith("play youtube ") ->
                youtube(c.substringAfter("play youtube ", ""))
            lower == "read messages" || lower == "read my messages" -> readMessages()
            lower.startsWith("reply ") -> replyToLatest(c.substringAfter("reply ", ""))
            lower == "start recording" || lower == "record audio" -> startRecording()
            lower == "stop recording" -> {
                startService(Intent(this, RecordingService::class.java).setAction("STOP")); say("Recording stopped.")
            }
            lower.startsWith("search the web for ") ->
                webSearch(c.substringAfter("search the web for ", ""))
            lower.startsWith("ask gemini ") || lower.startsWith("gemini ") ->
                askGemini(c.substringAfter(" ", "").removePrefix(" ").let {
                    if (it.startsWith("gemini ", true)) it.substringAfter(" ", "") else it
                })
            else -> askGemini(c)
        }
    }

    private fun launchApp(name: String) {
        val pm = packageManager
        val matches = pm.getInstalledApplications(0).filter {
            pm.getApplicationLabel(it).toString().contains(name, true) ||
                it.packageName.contains(name.replace(" ", ""), true)
        }
        val app = matches.firstOrNull()
        if (app == null) { say("I couldn't find $name installed."); return }
        val launch = pm.getLaunchIntentForPackage(app.packageName)
        if (launch != null) { startActivity(launch); say("Opening ${pm.getApplicationLabel(app)}.") }
        else say("That app cannot be launched.")
    }

    private fun youtube(query: String) {
        val uri = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))
        startActivity(Intent(Intent.ACTION_VIEW, uri))
        say("Here are YouTube results for $query.")
    }

    private fun webSearch(query: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
        say("Searching the web for $query.")
    }

    private fun readMessages() {
        val message = prefs.getString("latest_message", null)
        if (message.isNullOrBlank()) say("No recent notification message is available. Enable FRIDAY notification access.")
        else say("Latest notification: $message")
    }

    private fun replyToLatest(text: String) {
        if (text.isBlank()) { say("Tell me what to reply."); return }
        val sent = FridayNotificationListener.sendReply(text)
        say(if (sent) "Reply action submitted." else "I don't have a reply action for the latest notification.")
    }

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionsIfNeeded(); say("Microphone permission is required."); return
        }
        ContextCompat.startForegroundService(this, Intent(this, RecordingService::class.java).setAction("START"))
        say("Audio recording started. Say stop recording when finished.")
    }

    private fun askGemini(prompt: String) {
        val key = prefs.getString("gemini_key", "").orEmpty()
        if (key.isBlank()) { say("Add your Gemini API key using the Set Gemini API key button."); return }
        show("FRIDAY is thinking…")
        worker.execute {
            val answer = try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${Uri.encode(key)}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }
                val body = JSONObject().put("contents",
                    org.json.JSONArray().put(JSONObject().put("parts",
                        org.json.JSONArray().put(JSONObject().put("text", prompt)))))
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(response).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            } catch (e: Exception) { "Gemini request failed: ${e.message ?: "check connection and API key"}" }
            runOnUiThread { show(answer); say(answer) }
        }
    }

    private fun setGeminiKey() {
        val edit = EditText(this).apply { hint = "Paste Gemini API key"; inputType = 1 }
        android.app.AlertDialog.Builder(this).setTitle("Gemini API key")
            .setMessage("Stored locally in app preferences. Do not share your APK with a key embedded.")
            .setView(edit).setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("gemini_key", edit.text.toString().trim()).apply()
                say("Gemini key saved on this device.")
            }.setNegativeButton("Cancel", null).show()
    }

    private fun show(text: String) {
        runOnUiThread { status.text = text; transcript.text = text }
    }
    private fun say(text: String) {
        show(text)
        if (::tts.isInitialized) tts.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "friday_reply")
    }

    override fun onDestroy() {
        speech?.destroy()
        if (::tts.isInitialized) tts.shutdown()
        worker.shutdownNow()
        super.onDestroy()
    }
}
