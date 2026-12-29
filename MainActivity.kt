package com.halo.hud

import android.app.Activity
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject

class MainActivity : Activity() {
    @Volatile private var line = ""
    @Volatile private var lineAt = 0L
    private var logcat: Process? = null
    private var app = "--"
    private var screen = ""
    private var since = System.currentTimeMillis() - 6 * 3600_000L

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(this, "Q")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    override fun onResume() {
        super.onResume()
        val allowed = checkSelfPermission("android.permission.READ_LOGS") == PackageManager.PERMISSION_GRANTED
        if (logcat == null && allowed) readLogs()
    }

    // The Quest runtime logs one VrApi stats line per second for the running VR app
    private fun readLogs() {
        val p = ProcessBuilder("logcat", "-T", "1", "-s", "VrApi").start()
        logcat = p
        Thread {
            try {
                p.inputStream.bufferedReader().forEachLine {
                    if ("FPS=" in it) { line = it; lineAt = System.currentTimeMillis() }
                }
            } catch (_: Exception) {}
        }.start()
    }

    private fun currentApp(): String {
        val now = System.currentTimeMillis()
        val events = getSystemService(UsageStatsManager::class.java).queryEvents(since, now)
        val e = UsageEvents.Event()
        val skip = listOf("com.oculus.", "com.meta.", "com.android.")
        while (events.getNextEvent(e)) {
            val pkg = e.packageName
            if (pkg == packageName || skip.any { pkg.startsWith(it) }) continue
            val id = "$pkg/${e.className}"
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                screen = id
                app = try {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                } catch (_: Exception) { pkg }
            } else if (e.eventType == UsageEvents.Event.ACTIVITY_STOPPED && id == screen) app = "--"
        }
        since = now
        return app
    }

    @JavascriptInterface
    fun stats(): String {
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))!!
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 /
                b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = when {
            b.getIntExtra(BatteryManager.EXTRA_STATUS, 0) == BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0 -> "Plugged in"
            else -> "On battery"
        }
        val s = if (System.currentTimeMillis() - lineAt < 3000) line else ""
        fun find(re: String) = Regex(re).find(s)?.groupValues?.get(1)
        val perf = listOfNotNull(
            find("GPU%=([\\d.]+)")?.toFloatOrNull()?.let { "GPU ${(it * 100).toInt()}%" },
            find("CPU%=([\\d.]+)")?.toFloatOrNull()?.let { "CPU ${(it * 100).toInt()}%" },
            find("Stale=(\\d+)")?.let { "$it stale" },
            "${b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10}°C"
        ).joinToString("  ")
        return JSONObject()
            .put("battery", "$level%")
            .put("status", status)
            .put("app", currentApp())
            .put("fps", find("FPS=(\\d+)") ?: "--")
            .put("perf", perf)
            .put("hint", if (logcat == null) "FPS needs the one-time setup in the README." else "")
            .toString()
    }

    override fun onDestroy() {
        logcat?.destroy()
        super.onDestroy()
    }
}
