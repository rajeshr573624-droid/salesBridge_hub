package com.rbit.apps.salesbridgehub.core

import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

// The API sends money as numbers and times as "YYYY-MM-DD HH:mm:ss" in IST.

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val indian = Locale.Builder().setLanguage("en").setRegion("IN").build()

/** "₹1,250" for whole rupees, "₹1,250.50" otherwise (Indian digit grouping). */
fun inr(value: Double?): String {
    val v = ((value ?: 0.0) * 100).roundToLong() / 100.0
    val whole = v == Math.floor(v)
    val nf = NumberFormat.getNumberInstance(indian).apply {
        minimumFractionDigits = if (whole) 0 else 2
        maximumFractionDigits = if (whole) 0 else 2
    }
    return (if (v < 0) "−₹" else "₹") + nf.format(abs(v))
}

/** "12 Dec 2026" */
fun date(s: String?): String {
    if (s == null || s.length < 10) return "—"
    val (y, m, d) = s.substring(0, 10).split("-").map { it.toIntOrNull() ?: 0 }
    return "$d ${MONTHS.getOrElse(m - 1) { "" }} $y"
}

/** "12 Dec, 3:45 pm" */
fun dateTime(s: String?): String {
    if (s == null || s.length < 10) return "—"
    val (_, m, d) = s.substring(0, 10).split("-").map { it.toIntOrNull() ?: 0 }
    return "$d ${MONTHS.getOrElse(m - 1) { "" }}, ${time(s)}"
}

/** "3:45 pm" */
fun time(s: String?): String {
    if (s == null || s.length < 16) return ""
    val h = s.substring(11, 13).toIntOrNull() ?: 0
    return "${if (h % 12 == 0) 12 else h % 12}:${s.substring(14, 16)} ${if (h < 12) "am" else "pm"}"
}

/** Whole days from an API date to today. */
fun daysSince(s: String?): Long? {
    if (s == null || s.length < 10) return null
    return runCatching { ChronoUnit.DAYS.between(LocalDate.parse(s.substring(0, 10)), LocalDate.now()) }.getOrNull()
}

/** "YYYY-MM-DD" */
fun dayKey(d: LocalDate = LocalDate.now()): String = d.toString()

fun plural(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"

fun round2(v: Double) = (v * 100).roundToLong() / 100.0
