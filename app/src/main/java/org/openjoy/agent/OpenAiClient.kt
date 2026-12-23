package org.openjoy.agent

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AgentAction(val type: String, val x: Int = 0, val y: Int = 0, val x2: Int = 0, val y2: Int = 0, val text: String = "")
data class AgentReply(val say: String, val actions: List<AgentAction>, val done: Boolean)

object OpenAiClient {
    private const val SYSTEM = """You control an Android phone for the user through accessibility actions.
Reply with ONLY valid JSON, no markdown:
{"say":"short spoken update","done":false,"actions":[{"type":"tap","x":0,"y":0}]}
Allowed action types: tap(x,y), swipe(x,y,x2,y2), text(text), back, home, wait, done.
Use coordinates from the screen summary bounds. Take at most 3 actions per reply, then you will see the updated screen.
Never enter passwords, OTPs, payment details, or confirm purchases/sending messages unless the user explicitly asked for that exact step in the task.
If the task is complete or impossible, set done=true and explain in say."""

    fun nextStep(apiKey: String, model: String, task: String, screen: String, history: String): AgentReply {
        val body = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", SYSTEM))
                .put(JSONObject().put("role", "user").put("content",
                    "Task: $task\n\nProgress so far:\n$history\n\nCurrent screen elements (text [left,top-right,bottom]):\n$screen")))
            put("response_format", JSONObject().put("type", "json_object"))
            put("temperature", 0.2)
        }
        val conn = URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.connectTimeout = 30000; conn.readTimeout = 60000
        conn.setRequestProperty("Authorization", "Bearer $apiKey")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val raw = stream.bufferedReader().use { it.readText() }
        if (conn.responseCode !in 200..299) throw RuntimeException("OpenAI API ${conn.responseCode}: ${raw.take(300)}")
        val content = JSONObject(raw).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        val json = JSONObject(content)
        val actions = mutableListOf<AgentAction>()
        val arr = json.optJSONArray("actions") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val a = arr.getJSONObject(i)
            actions += AgentAction(a.optString("type"), a.optInt("x"), a.optInt("y"),
                a.optInt("x2"), a.optInt("y2"), a.optString("text"))
        }
        return AgentReply(json.optString("say"), actions, json.optBoolean("done"))
    }
}
