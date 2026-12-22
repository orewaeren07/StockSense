package com.example.data

import com.google.firebase.Timestamp
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    private val currencyDecimal = DecimalFormat("#,##0.00")
    private val currencyWhole = DecimalFormat("#,##0")
    private val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val shortDayFormat = SimpleDateFormat("EEE", Locale.getDefault())
    private val displayDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    private val displayTimeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val displayDateTimeFormat = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())

    fun formatCurrency(amount: Double, symbol: String, compactWhole: Boolean = false): String {
        val sign = if (amount < -0.004) "-" else ""
        val value = abs(amount)
        val formatted = if (compactWhole && abs(value - value.toLong()) < 0.005) {
            currencyWhole.format(value)
        } else {
            currencyDecimal.format(value)
        }
        return "$sign$symbol$formatted"
    }

    fun formatShortMoney(amount: Double, symbol: String): String {
        val value = abs(amount)
        return when {
            value >= 1000.0 -> "$symbol${String.format(Locale.US, "%.1fk", value / 1000.0)}"
            else -> "$symbol${currencyWhole.format(value)}"
        }
    }

    fun todayKey(): String = dateKeyFormat.format(Date())

    fun yesterdayKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return dateKeyFormat.format(cal.time)
    }

    fun lastNDays(count: Int): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(count - 1))
        repeat(count) {
            val d = cal.time
            result.add(dateKeyFormat.format(d) to shortDayFormat.format(d))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }

    fun formatDisplayDateKey(dateKey: String): String {
        return when (dateKey) {
            todayKey() -> "Today"
            yesterdayKey() -> "Yesterday"
            else -> try {
                val parsed = dateKeyFormat.parse(dateKey)
                if (parsed != null) displayDateFormat.format(parsed) else dateKey
            } catch (_: Exception) {
                dateKey
            }
        }
    }

    fun formatTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return displayTimeFormat.format(date)
    }

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return displayDateTimeFormat.format(date)
    }
}
