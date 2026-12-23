package org.openjoy.agent

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.widget.*
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var keyField: EditText
    private lateinit var modelField: EditText
    private lateinit var taskField: EditText
    private lateinit var log: TextView
    private lateinit var askFirst: CheckBox
    private var tts: TextToSpeech? = null
    @Volatile private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        root.addView(col)
        fun label(s: String) = TextView(this).apply { text = s; textSize = 16f }
        fun button(s: String, fn: () -> Unit) = Button(this).apply { text = s; setOnClickListener { fn() } }

        col.addView(label("OpenJoy Agent (open-source)\n\nChatGPT Free/Plus is a subscription for chatgpt.com — it is NOT an API key. " +
            "Phone control here uses your own OpenAI API key (separate pay-as-you-go billing), or tap 'Open ChatGPT' to use your Free/Plus account in the browser (no phone control there)."))
        keyField = EditText(this).apply {
            hint = "Your OpenAI API key (sk-...)"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(SecureKeyStore.load(this@MainActivity))
        }
        col.addView(keyField)
        col.addView(button("Save API key (encrypted on this phone)") {
            SecureKeyStore.save(this, keyField.text.toString().trim()); say("API key saved.")
        })
        modelField = EditText(this).apply { hint = "Model"; setText("gpt-4o-mini") }
        col.addView(modelField)
        col.addView(button("1. Enable Accessibility (phone control)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        col.addView(button("2. Allow overlay bubble") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        col.addView(button("Start / stop bubble") {
            if (Settings.canDrawOverlays(this)) startService(Intent(this, BubbleService::class.java))
            else toast("Allow overlay first")
        })
        col.addView(button("Open ChatGPT (Free / Plus account)") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com")))
        })
        taskField = EditText(this).apply { hint = "Task, e.g. Open Settings and turn on Wi-Fi"; minLines = 2 }
        col.addView(taskField)
        col.addView(button("Speak task") {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            try { startActivityForResult(i, 7) } catch (e: Exception) { toast("No speech recognizer") }
        })
        askFirst = CheckBox(this).apply { text = "Ask me before each action batch"; isChecked = true }
        col.addView(askFirst)
        col.addView(button("Run task") { runTask() })
        col.addView(button("Stop") { running = false; say("Stopped.") })
        log = TextView(this).apply { textSize = 14f }
        col.addView(log)
        setContentView(root)
    }

    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault() }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7 && resultCode == RESULT_OK) {
            taskField.setText(data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty())
        }
    }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun say(s: String) {
        runOnUiThread { log.text = s + "\n\n" + log.text }
        tts?.speak(s, TextToSpeech.QUEUE_ADD, null, "openjoy")
    }

    private fun runTask() {
        val key = keyField.text.toString().trim()
        val task = taskField.text.toString().trim()
        if (key.isEmpty()) { toast("Save your OpenAI API key first"); return }
        if (task.isEmpty()) { toast("Type or speak a task"); return }
        if (AgentAccessibilityService.instance == null) { toast("Enable Accessibility first"); return }
        if (running) return
        running = true
        thread {
            var history = ""
            try {
                for (step in 1..12) {
                    if (!running) break
                    val svc = AgentAccessibilityService.instance ?: break
                    val reply = OpenAiClient.nextStep(key, modelField.text.toString().trim().ifEmpty { "gpt-4o-mini" },
                        task, svc.screenSummary(), history)
                    if (reply.say.isNotEmpty()) say(reply.say)
                    history += "Step $step: ${reply.say} actions=${reply.actions.map { it.type }}\n"
                    if (reply.done || reply.actions.isEmpty()) break
                    if (askFirst.isChecked && !confirm(reply)) { say("Cancelled by you."); break }
                    for (a in reply.actions) {
                        if (!running) break
                        when (a.type) {
                            "tap" -> svc.tap(a.x, a.y)
                            "swipe" -> svc.swipe(a.x, a.y, a.x2, a.y2)
                            "text" -> svc.typeText(a.text)
                            "back" -> svc.global(AccessibilityService.GLOBAL_ACTION_BACK)
                            "home" -> svc.global(AccessibilityService.GLOBAL_ACTION_HOME)
                            "wait" -> Thread.sleep(1200)
                            "done" -> { running = false }
                        }
                        Thread.sleep(900)
                    }
                }
            } catch (e: Exception) { say("Error: ${e.message}") }
            running = false
        }
    }

    private fun confirm(reply: AgentReply): Boolean {
        var result = false; val latch = java.util.concurrent.CountDownLatch(1)
        runOnUiThread {
            AlertDialog.Builder(this).setTitle("Allow these actions?")
                .setMessage(reply.say + "\n\n" + reply.actions.joinToString("\n") {
                    "${it.type} (${it.x},${it.y}) ${it.text}" })
                .setPositiveButton("Allow") { _, _ -> result = true; latch.countDown() }
                .setNegativeButton("Stop") { _, _ -> latch.countDown() }
                .setOnCancelListener { latch.countDown() }.show()
        }
        latch.await(); return result
    }
}
