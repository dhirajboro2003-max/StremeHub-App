package com.example.stremehube

import java.util.*
import kotlin.math.ln
import kotlin.math.pow

object Utils {
    fun formatNumber(count: Long): String {
        if (count < 1000) return count.toString()
        val exp = (ln(count.toDouble()) / ln(1000.0)).toInt()
        val format = String.format(Locale.US, "%.1f", count / 1000.0.pow(exp.toDouble()))
        return String.format("%s%c", format.replace(".0", ""), "kMGTPE"[exp - 1])
    }
}
