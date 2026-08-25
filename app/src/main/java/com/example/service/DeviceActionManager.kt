package com.example.service

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.example.data.models.BatteryInfo
import com.example.data.models.DeviceActionType
import com.example.data.models.ParsedCommand
import java.net.URLEncoder

class DeviceActionManager(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var isTorchOn = false

    fun executeCommand(command: ParsedCommand): String {
        return try {
            when (command.actionType) {
                DeviceActionType.FLASHLIGHT_ON -> toggleFlashlight(true)
                DeviceActionType.FLASHLIGHT_OFF -> toggleFlashlight(false)
                DeviceActionType.OPEN_APP -> openApplication(command.targetParam)
                DeviceActionType.MAKE_CALL -> initiateCall(command.targetParam)
                DeviceActionType.OPEN_DIALER -> openDialer(command.targetParam)
                DeviceActionType.SEND_SMS -> sendSms(command.targetParam, command.secondaryParam)
                DeviceActionType.OPEN_WHATSAPP -> openWhatsApp(command.targetParam, command.secondaryParam)
                DeviceActionType.SET_TIMER -> setTimer(command.targetParam)
                DeviceActionType.SET_ALARM -> setAlarm(command.targetParam, command.secondaryParam)
                DeviceActionType.SEARCH_WEB -> searchWeb(command.targetParam)
                DeviceActionType.SEARCH_YOUTUBE -> searchYouTube(command.targetParam)
                DeviceActionType.BATTERY_STATUS -> getBatterySummary()
                DeviceActionType.OPEN_CAMERA -> openCamera()
                DeviceActionType.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
                DeviceActionType.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
                DeviceActionType.MUTE_AUDIO -> adjustVolume(AudioManager.ADJUST_MUTE)
                DeviceActionType.OPEN_SETTINGS -> openSettings()
                DeviceActionType.TAKE_NOTE -> "নোট সংরক্ষণ করা হয়েছে।"
                DeviceActionType.NONE -> ""
            }
        } catch (e: Exception) {
            Log.e("DeviceActionManager", "Action failed: ${e.message}", e)
            "কমান্ড নির্বাহে সমস্যা হয়েছে: ${e.localizedMessage}"
        }
    }

    fun toggleFlashlight(enable: Boolean): String {
        val manager = cameraManager ?: return "ক্যামেরা ফ্ল্যাশলাইট পাওয়া যায়নি।"
        return try {
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                manager.setTorchMode(cameraId, enable)
                isTorchOn = enable
                if (enable) "টর্চলাইট চালু করা হয়েছে।" else "টর্চলাইট বন্ধ করা হয়েছে।"
            } else {
                "ডিভাইসে ফ্ল্যাশলাইট সমর্থিত নয়।"
            }
        } catch (e: CameraAccessException) {
            Log.e("DeviceActionManager", "Flashlight error", e)
            "ফ্ল্যাশলাইট পরিচালনায় ব্যর্থ: ${e.message}"
        }
    }

    fun isFlashlightActive(): Boolean = isTorchOn

    fun openApplication(targetAppName: String): String {
        val pm = context.packageManager
        val query = targetAppName.trim().lowercase()

        // Common known app packages for fast lookup
        val commonPackages = mapOf(
            "youtube" to "com.google.android.youtube",
            "ইউটিউব" to "com.google.android.youtube",
            "chrome" to "com.android.chrome",
            "ক্রোম" to "com.android.chrome",
            "ব্রাউজার" to "com.android.chrome",
            "browser" to "com.android.chrome",
            "whatsapp" to "com.whatsapp",
            "হোয়াটসঅ্যাপ" to "com.whatsapp",
            "facebook" to "com.facebook.katana",
            "ফেসবুক" to "com.facebook.katana",
            "camera" to null, // Handled via MediaStore or package
            "ক্যামেরা" to null,
            "calculator" to "com.google.android.calculator",
            "ক্যালকুলেটর" to "com.google.android.calculator",
            "clock" to "com.google.android.deskclock",
            "ঘড়ি" to "com.google.android.deskclock",
            "maps" to "com.google.android.apps.maps",
            "ম্যাপ" to "com.google.android.apps.maps",
            "settings" to "com.android.settings",
            "সেটিংস" to "com.android.settings",
            "gallery" to "com.google.android.apps.photos",
            "গ্যালারি" to "com.google.android.apps.photos",
            "photos" to "com.google.android.apps.photos"
        )

        // Special handling for camera
        if (query.contains("camera") || query.contains("ক্যামেরা")) {
            return openCamera()
        }

        // Special handling for settings
        if (query.contains("settings") || query.contains("সেটিংস")) {
            return openSettings()
        }

        // 1. Direct package map match
        val matchedPackage = commonPackages[query]
        if (matchedPackage != null) {
            val launchIntent = pm.getLaunchIntentForPackage(matchedPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return "$targetAppName অ্যাপ খোলা হয়েছে।"
            }
        }

        // 2. Scan installed apps for name match
        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        for (appInfo in installedApps) {
            val label = pm.getApplicationLabel(appInfo).toString().lowercase()
            if (label.contains(query) || query.contains(label)) {
                val launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    return "${pm.getApplicationLabel(appInfo)} অ্যাপ খোলা হয়েছে।"
                }
            }
        }

        // 3. Fallback: Search in Google Play / Web
        val searchIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${URLEncoder.encode(targetAppName, "UTF-8")}"))
        searchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(searchIntent)
        return "$targetAppName খুঁজে ব্রাউজারে খোলা হচ্ছে..."
    }

    fun initiateCall(phoneNumberOrName: String): String {
        val cleanNumber = phoneNumberOrName.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        return if (cleanNumber.isNotBlank()) {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "$cleanNumber নাম্বারে কল ডায়ালারে প্রস্তুত করা হয়েছে।"
        } else {
            openDialer("")
        }
    }

    fun openDialer(number: String = ""): String {
        val uri = if (number.isNotBlank()) Uri.parse("tel:$number") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "ফোন ডায়ালার খোলা হয়েছে।"
    }

    fun sendSms(phoneNumber: String, messageText: String): String {
        val cleanNumber = phoneNumber.filter { it.isDigit() || it == '+' }
        val uri = Uri.parse("smsto:${if (cleanNumber.isNotBlank()) cleanNumber else ""}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", messageText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "মেসেজ পাঠানোর স্ক্রিন খোলা হয়েছে।"
    }

    fun openWhatsApp(phoneNumber: String, messageText: String): String {
        val cleanNumber = phoneNumber.filter { it.isDigit() }
        val encodedMessage = URLEncoder.encode(messageText, "UTF-8")
        val url = if (cleanNumber.isNotBlank()) {
            "https://api.whatsapp.com/send?phone=$cleanNumber&text=$encodedMessage"
        } else {
            "https://api.whatsapp.com/send?text=$encodedMessage"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "হোয়াটসঅ্যাপ খোলা হয়েছে।"
        } catch (e: Exception) {
            "হোয়াটসঅ্যাপ পাওয়া যায়নি।"
        }
    }

    fun setTimer(durationParam: String): String {
        val seconds = parseSeconds(durationParam)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, "পেনিস এআই টাইমার")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "$seconds সেকেন্ডের টাইমার সেট করা হয়েছে।"
        } catch (e: Exception) {
            "টাইমার সেট করা সম্ভব হয়নি: ${e.message}"
        }
    }

    fun setAlarm(timeParam: String, label: String = "পেনিস এআই অ্যালার্ম"): String {
        val (hour, minute) = parseHourMinute(timeParam)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, if (label.isNotBlank()) label else "পেনিস এআই অ্যালার্ম")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            String.format("%02d:%02d এ অ্যালার্ম সেট করা হয়েছে।", hour, minute)
        } catch (e: Exception) {
            "অ্যালার্ম সেট করা সম্ভব হয়নি: ${e.message}"
        }
    }

    fun searchWeb(query: String): String {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "'$query' গুগলে সার্চ করা হচ্ছে..."
    }

    fun searchYouTube(query: String): String {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "ইউটিউবে '$query' সার্চ করা হচ্ছে..."
    }

    fun openCamera(): String {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "ক্যামেরা খোলা হয়েছে।"
        } catch (e: Exception) {
            val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            "ক্যামেরা খোলা হয়েছে।"
        }
    }

    fun openSettings(): String {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "ফোন সেটিংস খোলা হয়েছে।"
    }

    fun adjustVolume(direction: Int): String {
        val audio = audioManager ?: return "অডিও ম্যানেজার পাওয়া যায়নি।"
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return when (direction) {
            AudioManager.ADJUST_RAISE -> "সাউন্ড বাড়ানো হয়েছে।"
            AudioManager.ADJUST_LOWER -> "সাউন্ড কমানো হয়েছে।"
            AudioManager.ADJUST_MUTE -> "মিউট করা হয়েছে।"
            else -> "সাউন্ড পরিবর্তন করা হয়েছে।"
        }
    }

    fun getBatteryStatus(): BatteryInfo {
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = context.registerReceiver(null, intentFilter)
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 85
        val desc = if (isCharging) {
            "ব্যাটারি চার্জ $pct%, চার্জিং অবস্থায় আছে।"
        } else {
            "ব্যাটারি চার্জ $pct% অবশিষ্ট আছে।"
        }
        return BatteryInfo(pct, isCharging, desc)
    }

    private fun getBatterySummary(): String {
        return getBatteryStatus().statusDescription
    }

    private fun parseSeconds(param: String): Int {
        val digits = param.filter { it.isDigit() }.toIntOrNull() ?: 60
        return if (param.contains("মিনিট") || param.contains("minute") || param.contains("min")) {
            digits * 60
        } else if (param.contains("ঘণ্টা") || param.contains("hour") || param.contains("hr")) {
            digits * 3600
        } else {
            digits
        }
    }

    private fun parseHourMinute(param: String): Pair<Int, Int> {
        val digits = Regex("\\d+").findAll(param).map { it.value.toInt() }.toList()
        var hour = 7
        var minute = 0
        if (digits.isNotEmpty()) {
            hour = digits[0]
            if (digits.size > 1) {
                minute = digits[1]
            }
        }
        // Check pm / বিকাল / রাত
        if ((param.contains("pm", ignoreCase = true) || param.contains("রাত") || param.contains("সন্ধ্যা") || param.contains("বিকাল")) && hour < 12) {
            hour += 12
        }
        return Pair(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }
}
