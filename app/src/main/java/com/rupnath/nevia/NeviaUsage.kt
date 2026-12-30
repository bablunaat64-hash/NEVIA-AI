package com.rupnath.nevia

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import java.util.Calendar

// सबसे ज़्यादा इस्तेमाल हुआ ऐप: आज का और इस हफ़्ते का
object NeviaUsage {

    // Usage access चालू है या नहीं
    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    // फ़ोन में Usage access वाली Settings screen खोलने के लिए
    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun todayTop(context: Context): String {
        if (!hasAccess(context)) return "Usage access चालू नहीं है"
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return topApp(context, start) ?: "आज अभी कोई ऐप इस्तेमाल नहीं हुआ"
    }

    fun weekTop(context: Context): String {
        if (!hasAccess(context)) return "Usage access चालू नहीं है"
        val start = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        return topApp(context, start) ?: "इस हफ़्ते अभी कोई ऐप इस्तेमाल नहीं हुआ"
    }

    private fun topApp(context: Context, startMillis: Long): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val stats = usm.queryAndAggregateUsageStats(startMillis, System.currentTimeMillis())
        val pm = context.packageManager

        // home screen और system वाली चीज़ें नहीं गिननीं, सिर्फ़ खुलने वाले ऐप
        val homes = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        ).map { it.activityInfo.packageName }.toSet()

        val top = stats.values
            .filter {
                it.totalTimeInForeground >= 60000 &&
                    it.packageName != context.packageName &&
                    it.packageName !in homes &&
                    pm.getLaunchIntentForPackage(it.packageName) != null
            }
            .sortedByDescending { it.totalTimeInForeground }
            .take(3)
        if (top.isEmpty()) return null

        return top.joinToString("; ") {
            val name = try {
                pm.getApplicationLabel(pm.getApplicationInfo(it.packageName, 0)).toString()
            } catch (e: Exception) {
                it.packageName
            }
            "$name, लगभग ${it.totalTimeInForeground / 60000} मिनट"
        }
    }
}
