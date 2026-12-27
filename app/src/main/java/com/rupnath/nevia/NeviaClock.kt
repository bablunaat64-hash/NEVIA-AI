package com.rupnath.nevia

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// फ़ोन की अपनी घड़ी से सही समय, तारीख, वार, महीना और साल
object NeviaClock {

    private val weekdaysHi = listOf(
        "रविवार", "सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार"
    )
    private val monthsHi = listOf(
        "जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
    )

    fun now(): Calendar = Calendar.getInstance()

    // सही समय, जैसे "3 बजकर 24 मिनट"
    fun timeText(): String {
        val c = now()
        val hour = c.get(Calendar.HOUR)
        val h = if (hour == 0) 12 else hour
        val ampm = if (c.get(Calendar.AM_PM) == Calendar.AM) "सुबह" else "शाम"
        val min = c.get(Calendar.MINUTE)
        return "अभी $ampm के ${h} बजकर ${min.toString().padStart(2, '0')} मिनट हुए हैं, Boss"
    }

    // पूरा जवाब: समय, तारीख, वार, महीना और साल एक साथ
    fun fullText(): String {
        val c = now()
        val day = c.get(Calendar.DAY_OF_MONTH)
        val month = monthsHi[c.get(Calendar.MONTH)]
        val year = c.get(Calendar.YEAR)
        val weekday = weekdaysHi[c.get(Calendar.DAY_OF_WEEK) - 1]
        return "${timeText()}। आज $weekday है, तारीख $day $month $year है, Boss"
    }

    fun dateText(): String {
        val c = now()
        return "आज ${c.get(Calendar.DAY_OF_MONTH)} ${monthsHi[c.get(Calendar.MONTH)]} " +
            "${c.get(Calendar.YEAR)} है, Boss"
    }

    fun weekdayText(): String =
        "आज ${weekdaysHi[now().get(Calendar.DAY_OF_WEEK) - 1]} है, Boss"

    fun monthText(): String = "अभी ${monthsHi[now().get(Calendar.MONTH)]} महीना चल रहा है, Boss"

    fun yearText(): String = "अभी ${now().get(Calendar.YEAR)} साल है, Boss"

    // "आधे घंटे बाद", "1 घंटे बाद", "10 मिनट बाद" जैसे शब्दों से कितने मिलीसेकंड बाद
    fun millisFromNow(text: String): Long? {
        val t = text.lowercase()
        if (t.contains("आधे घंटे") || t.contains("aadhe ghante") || t.contains("half hour")) {
            return 30L * 60 * 1000
        }
        val number = Regex("(\\d+)").find(t)?.value?.toLongOrNull() ?: return null
        return when {
            t.contains("घंटे") || t.contains("घंटा") || t.contains("ghante") ||
                t.contains("ghanta") || t.contains("hour") -> number * 60 * 60 * 1000
            t.contains("मिनट") || t.contains("minute") || t.contains("min") -> number * 60 * 1000
            t.contains("सेकंड") || t.contains("second") -> number * 1000
            else -> null
        }
    }

    // "10:21" या "10 बजकर 21 मिनट" जैसे समय को अगले आने वाले उसी समय में बदलना
    fun nextClockTime(text: String): Long? {
        val match = Regex("(\\d{1,2})\\s*[:बजकर]\\s*(\\d{1,2})?").find(text) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        if (hour > 23 || minute > 59) return null
        val target = now().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= System.currentTimeMillis()) {
            target.add(Calendar.DAY_OF_MONTH, 1)
        }
        return target.timeInMillis
    }

    fun clockLabel(millis: Long): String =
        SimpleDateFormat("hh:mm a", Locale("en", "IN")).format(millis)
}
