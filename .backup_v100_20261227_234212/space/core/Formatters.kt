package com.markali.space.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return String.format(Locale.US, "%.2f GB", gb)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) return String.format(Locale.US, "%.1f MB", mb)
        return "${bytes / 1024L} KB"
    }

    fun formatDuration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0L)
        val h = s / 3600
        val m = (s % 3600) / 60
        val r = s % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, r)
    }

    fun formatTime(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        val sdf = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun isValidHost(host: String): Boolean {
        val h = host.trim()
        if (h.isEmpty() || h.contains(" ")) return false
        return h.matches(Regex("^[a-zA-Z0-9._\\-:]{2,253}$"))
    }

    fun isValidPort(port: Int): Boolean = port in 1..65535

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return false
        return parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
    }
}
