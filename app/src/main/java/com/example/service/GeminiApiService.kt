package com.example.service

import android.util.Log
import com.example.BuildConfig
import com.example.data.models.DeviceActionType
import com.example.data.models.ParsedCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiApiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val systemPrompt = """
        You are "পেনিস" (Penis AI), an ultra-smart, responsive, hands-free personal voice AI assistant for Android phones.
        You speak and understand fluent Bengali (বাংলা), Banglish, and English.
        
        The user interacts with you primarily via voice, without touching the screen.
        Your goal is to parse their voice commands, execute device actions, and reply in a polite, helpful, concise, natural tone.
        
        SUPPORTED ACTION CODES:
        - FLASHLIGHT_ON (turn torch on)
        - FLASHLIGHT_OFF (turn torch off)
        - OPEN_APP (param: app name e.g. "youtube", "camera", "chrome", "whatsapp", "facebook", "calculator", "settings")
        - MAKE_CALL (param: phone number or name)
        - OPEN_DIALER (param: optional number)
        - SEND_SMS (param: phone number, secondaryParam: message)
        - OPEN_WHATSAPP (param: phone number, secondaryParam: message)
        - SET_TIMER (param: duration in seconds/minutes e.g. "5 minutes")
        - SET_ALARM (param: time e.g. "7:30 AM", secondaryParam: label)
        - SEARCH_WEB (param: search query)
        - SEARCH_YOUTUBE (param: search query or video title)
        - BATTERY_STATUS (check battery)
        - OPEN_CAMERA (open camera)
        - VOLUME_UP (raise sound)
        - VOLUME_DOWN (lower sound)
        - MUTE_AUDIO (mute phone)
        - OPEN_SETTINGS (open settings)
        - TAKE_NOTE (param: note text)
        - NONE (general conversational question, jokes, knowledge, math, etc.)

        Always reply with a valid JSON object matching this schema:
        {
          "action": "ACTION_CODE",
          "targetParam": "main parameter string if applicable",
          "secondaryParam": "second parameter string if applicable",
          "speechResponse": "Concise spoken reply for the user in Bengali (or English if user asked in English)"
        }
        
        Keep "speechResponse" punchy, friendly, natural, and under 2 sentences for rapid voice feedback.
        Do NOT output markdown or backticks outside the JSON. Return raw JSON string only.
    """.trimIndent()

    suspend fun processUserSpeech(userSpeech: String): ParsedCommand = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()

        if (apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val result = callGeminiRestApi(apiKey, userSpeech)
                if (result != null) {
                    return@withContext result
                }
            } catch (e: Exception) {
                Log.e("GeminiApiService", "Gemini API call failed, using offline heuristic: ${e.message}", e)
            }
        }

        // Fast Offline Fallback Natural Language Parser
        fallbackOfflineParser(userSpeech)
    }

    private fun callGeminiRestApi(apiKey: String, userSpeech: String): ParsedCommand? {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val contentsArray = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", userSpeech))
                })
            })
        }

        val systemInstructionObj = JSONObject().apply {
            put("parts", JSONArray().apply {
                put(JSONObject().put("text", systemPrompt))
            })
        }

        val generationConfig = JSONObject().apply {
            put("temperature", 0.3)
            put("responseMimeType", "application/json")
        }

        val rootRequest = JSONObject().apply {
            put("contents", contentsArray)
            put("systemInstruction", systemInstructionObj)
            put("generationConfig", generationConfig)
        }

        val request = Request.Builder()
            .url(endpoint)
            .post(rootRequest.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w("GeminiApiService", "HTTP ${response.code}: ${response.body?.string()}")
                return null
            }
            val responseBody = response.body?.string() ?: return null
            val jsonRoot = JSONObject(responseBody)
            val candidates = jsonRoot.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val content = firstCandidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text") ?: return null

            return parseJsonCommand(text, userSpeech)
        }
    }

    private fun parseJsonCommand(jsonText: String, originalPrompt: String): ParsedCommand {
        return try {
            val cleaned = jsonText.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val obj = JSONObject(cleaned)
            val actionStr = obj.optString("action", "NONE")
            val targetParam = obj.optString("targetParam", "")
            val secondaryParam = obj.optString("secondaryParam", "")
            val speechResponse = obj.optString("speechResponse", "আদেশটি পেয়েছি।")

            val actionType = try {
                DeviceActionType.valueOf(actionStr)
            } catch (e: Exception) {
                DeviceActionType.NONE
            }

            ParsedCommand(
                actionType = actionType,
                targetParam = targetParam,
                secondaryParam = secondaryParam,
                speechResponse = speechResponse
            )
        } catch (e: Exception) {
            Log.e("GeminiApiService", "Failed to parse JSON response: $jsonText", e)
            fallbackOfflineParser(originalPrompt)
        }
    }

    fun fallbackOfflineParser(speech: String): ParsedCommand {
        val s = speech.lowercase().trim()

        return when {
            // Flashlight
            s.contains("টর্চ জ্বালাও") || s.contains("টর্চ অন") || s.contains("ফ্ল্যাশ অন") || s.contains("torch on") || s.contains("flashlight on") || s.contains("আলো জ্বালাও") -> {
                ParsedCommand(DeviceActionType.FLASHLIGHT_ON, speechResponse = "টর্চলাইট চালু করা হয়েছে।")
            }
            s.contains("টর্চ বন্ধ") || s.contains("টর্চ নিভাও") || s.contains("ফ্ল্যাশ অফ") || s.contains("torch off") || s.contains("flashlight off") || s.contains("আলো নিভাও") -> {
                ParsedCommand(DeviceActionType.FLASHLIGHT_OFF, speechResponse = "টর্চলাইট বন্ধ করা হয়েছে।")
            }

            // YouTube Search & Open
            s.contains("ইউটিউবে") && (s.contains("সার্চ") || s.contains("খোঁজ") || s.contains("প্লে") || s.contains("বাজাও")) -> {
                val query = s.replace("ইউটিউবে", "").replace("সার্চ করো", "").replace("প্লে করো", "").replace("খোঁজ", "").replace("গান", "").trim()
                ParsedCommand(DeviceActionType.SEARCH_YOUTUBE, targetParam = if (query.isNotBlank()) query else "Bangla Song", speechResponse = "ইউটিউবে $query বাজানো হচ্ছে...")
            }
            s.contains("youtube") && (s.contains("search") || s.contains("play")) -> {
                val query = s.replace("youtube", "").replace("search", "").replace("play", "").trim()
                ParsedCommand(DeviceActionType.SEARCH_YOUTUBE, targetParam = query, speechResponse = "Searching YouTube for $query")
            }
            s.contains("ইউটিউব খোলো") || s.contains("ইউটিউব ওপেন") || s == "ইউটিউব" || s == "youtube" || s.contains("open youtube") -> {
                ParsedCommand(DeviceActionType.OPEN_APP, targetParam = "youtube", speechResponse = "ইউটিউব খোলা হচ্ছে।")
            }

            // Camera
            s.contains("ক্যামেরা খোলো") || s.contains("ছবি তোলো") || s.contains("ক্যামেরা অন") || s.contains("open camera") || s.contains("take photo") -> {
                ParsedCommand(DeviceActionType.OPEN_CAMERA, speechResponse = "ক্যামেরা খোলা হচ্ছে।")
            }

            // Battery
            s.contains("ব্যাটারি") || s.contains("চার্জ কত") || s.contains("battery") || s.contains("charge") -> {
                ParsedCommand(DeviceActionType.BATTERY_STATUS, speechResponse = "ব্যাটারি স্ট্যাটাস চেক করা হচ্ছে।")
            }

            // Volume Controls
            s.contains("ভলিউম বাড়াও") || s.contains("সাউন্ড বাড়াও") || s.contains("volume up") -> {
                ParsedCommand(DeviceActionType.VOLUME_UP, speechResponse = "সাউন্ড বাড়ানো হয়েছে।")
            }
            s.contains("ভলিউম কমাও") || s.contains("সাউন্ড কমাও") || s.contains("volume down") -> {
                ParsedCommand(DeviceActionType.VOLUME_DOWN, speechResponse = "সাউন্ড কমানো হয়েছে।")
            }
            s.contains("মিউট করো") || s.contains("শব্দ বন্ধ") || s.contains("mute") -> {
                ParsedCommand(DeviceActionType.MUTE_AUDIO, speechResponse = "মিউট করা হয়েছে।")
            }

            // Call / Phone
            s.contains("কল দাও") || s.contains("ফোন দাও") || s.contains("call") -> {
                val number = s.filter { it.isDigit() || it == '+' }
                if (number.isNotBlank()) {
                    ParsedCommand(DeviceActionType.MAKE_CALL, targetParam = number, speechResponse = "$number নাম্বারে কল ডায়াল করা হচ্ছে।")
                } else {
                    ParsedCommand(DeviceActionType.OPEN_DIALER, speechResponse = "ফোন ডায়ালার খোলা হচ্ছে।")
                }
            }
            s.contains("ডায়ালার") || s.contains("dialer") -> {
                ParsedCommand(DeviceActionType.OPEN_DIALER, speechResponse = "ডায়ালার খোলা হয়েছে।")
            }

            // Timer & Alarm
            s.contains("টাইমার") || s.contains("timer") -> {
                val duration = s.filter { it.isDigit() }.ifBlank { "5" }
                ParsedCommand(DeviceActionType.SET_TIMER, targetParam = "$duration মিনিট", speechResponse = "$duration মিনিটের টাইমার সেট করা হয়েছে।")
            }
            s.contains("অ্যালার্ম") || s.contains("alarm") -> {
                val time = s.filter { it.isDigit() }.ifBlank { "7" }
                ParsedCommand(DeviceActionType.SET_ALARM, targetParam = "$time:00", speechResponse = "$time টায় অ্যালার্ম সেট করা হয়েছে।")
            }

            // Apps
            s.contains("হোয়াটসঅ্যাপ খোলো") || s.contains("open whatsapp") -> {
                ParsedCommand(DeviceActionType.OPEN_APP, targetParam = "whatsapp", speechResponse = "হোয়াটসঅ্যাপ খোলা হচ্ছে।")
            }
            s.contains("ক্রোম খোলো") || s.contains("ব্রাউজার খোলো") || s.contains("open chrome") -> {
                ParsedCommand(DeviceActionType.OPEN_APP, targetParam = "chrome", speechResponse = "ক্রোম ব্রাউজার খোলা হচ্ছে।")
            }
            s.contains("ফেসবুক খোলো") || s.contains("open facebook") -> {
                ParsedCommand(DeviceActionType.OPEN_APP, targetParam = "facebook", speechResponse = "ফেসবুক খোলা হচ্ছে।")
            }
            s.contains("ক্যালকুলেটর") || s.contains("calculator") -> {
                ParsedCommand(DeviceActionType.OPEN_APP, targetParam = "calculator", speechResponse = "ক্যালকুলেটর খোলা হচ্ছে।")
            }
            s.contains("সেটিংস") || s.contains("settings") -> {
                ParsedCommand(DeviceActionType.OPEN_SETTINGS, speechResponse = "ফোন সেটিংস খোলা হচ্ছে।")
            }
            s.startsWith("খোলো") || s.startsWith("open ") -> {
                val appName = s.replace("খোলো", "").replace("open", "").replace("অ্যাপ", "").replace("app", "").trim()
                ParsedCommand(DeviceActionType.OPEN_APP, targetParam = appName, speechResponse = "$appName খোলা হচ্ছে।")
            }

            // Google Web Search
            s.contains("সার্চ করো") || s.contains("খুঁজে দেখো") || s.startsWith("search ") -> {
                val query = s.replace("সার্চ করো", "").replace("খুঁজে দেখো", "").replace("গুগলে", "").replace("search", "").trim()
                ParsedCommand(DeviceActionType.SEARCH_WEB, targetParam = query, speechResponse = "গুগলে অনুসন্ধান করা হচ্ছে...")
            }

            // Notes
            s.contains("নোট রাখো") || s.contains("লিখে রাখো") || s.contains("note that") || s.contains("take note") -> {
                val noteText = s.replace("নোট রাখো", "").replace("লিখে রাখো", "").replace("take note", "").trim()
                ParsedCommand(DeviceActionType.TAKE_NOTE, targetParam = noteText, speechResponse = "নোটটি সংরক্ষিত হয়েছে।")
            }

            // Who are you / Greetings
            s.contains("তুমি কে") || s.contains("তোমার নাম কি") || s.contains("who are you") -> {
                ParsedCommand(
                    DeviceActionType.NONE,
                    speechResponse = "আমি পেনিস এআই, আপনার পার্সোনাল হ্যান্ডস-ফ্রি ভয়েস অ্যাসিস্ট্যান্ট! আপনি আমাকে যা বলবেন, আমি আপনার ফোনে সেটাই করব।"
                )
            }
            s.contains("কেমন আছো") || s.contains("how are you") -> {
                ParsedCommand(
                    DeviceActionType.NONE,
                    speechResponse = "আমি দারুণ আছি! আপনার ফোনের যেকোনো কাজ করে দেওয়ার জন্য প্রস্তুত। বলুন কী করতে হবে?"
                )
            }
            s.contains("ধন্যবাদ") || s.contains("thank you") || s.contains("thanks") -> {
                ParsedCommand(
                    DeviceActionType.NONE,
                    speechResponse = "আপনাকে স্বাগতম! আমি সবসময় আপনার সেবায় আছি।"
                )
            }
            s.contains("কৌতুক") || s.contains("joke") -> {
                ParsedCommand(
                    DeviceActionType.NONE,
                    speechResponse = "একবার এক এআই আরেক এআই-কে জিজ্ঞেস করল: মানুষের সাথে কথা বলে কেমন লাগে? অন্য এআই বলল: মানুষ খুব অদ্ভুত, তারা ফোন হাতে নিয়েও আমার কাছে কথা দিয়ে কাজ করাতে চায়!"
                )
            }

            else -> {
                // Default Conversational Answer
                ParsedCommand(
                    DeviceActionType.NONE,
                    speechResponse = "আমি আপনার কথাটি শুনেছি। আপনি যেকোনো অ্যাপ খুলতে, টর্চ জ্বালাতে, কল করতে, গান বাজাতে বা যেকোনো প্রশ্ন করতে পারেন।"
                )
            }
        }
    }
}
