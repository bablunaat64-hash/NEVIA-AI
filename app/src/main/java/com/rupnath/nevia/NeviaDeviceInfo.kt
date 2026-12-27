package com.rupnath.nevia

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.Build

// फ़ोन की जानकारी: मॉडल, RAM, battery % और installed ऐप्स
object NeviaDeviceInfo {

    fun model(): String {
        val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        return "$maker ${Build.MODEL}"
    }

    fun battery(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    fun ramText(context: Context): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val total = info.totalMem / 1073741824.0
        val free = info.availMem / 1073741824.0
        return "कुल RAM ${"%.1f".format(total)} GB, खाली ${"%.1f".format(free)} GB"
    }

    // सिर्फ़ user के installed ऐप्स (system ऐप्स छोड़कर)
    fun apps(context: Context): List<String> {
        val pm = context.packageManager
        return pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .map { pm.getApplicationLabel(it).toString() }
            .sorted()
    }

    // Live में बोलने लायक छोटा जवाब
    fun summary(context: Context): String {
        val list = apps(context)
        val names = list.take(10).joinToString(", ")
        return "फ़ोन: ${model()}. ${ramText(context)}. बैटरी ${battery(context)}%. " +
            "इंस्टॉल ऐप्स: ${list.size}. कुछ नाम: $names"
    }
}
