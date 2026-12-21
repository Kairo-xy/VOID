package com.voidexplorer.app.core.util

import com.voidexplorer.app.core.model.VoidFileCategory
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FileSizeFormatter {
    private val oneDecimal = DecimalFormat("0.#")
    private val twoDecimals = DecimalFormat("0.##")
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    private const val KB = 1024.0
    private const val MB = KB * 1024.0
    private const val GB = MB * 1024.0
    private const val TB = GB * 1024.0

    fun formatBytes(bytes: Long): String {
        val safe = if (bytes < 0L) 0L else bytes
        return formatBytesDouble(safe.toDouble())
    }

    fun formatSignedDelta(deltaBytes: Long): String {
        if (deltaBytes == 0L) return "0 B"
        val sign = if (deltaBytes > 0L) "+" else "-"
        return "$sign${formatBytes(abs(deltaBytes))}"
    }

    private fun formatBytesDouble(value: Double): String {
        return when {
            value < KB -> "${value.toLong()} B"
            value < MB -> "${oneDecimal.format(value / KB)} KB"
            value < GB -> "${oneDecimal.format(value / MB)} MB"
            value < TB -> "${twoDecimals.format(value / GB)} GB"
            else -> "${twoDecimals.format(value / TB)} TB"
        }
    }

    fun formatExactBytes(bytes: Long): String {
        val safe = if (bytes < 0L) 0L else bytes
        return String.format(Locale.US, "%,d B", safe)
    }

    fun formatDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Unknown"
        return synchronized(dateTimeFormat) { dateTimeFormat.format(Date(timestampMs)) }
    }

    fun formatShortDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Unknown"
        return synchronized(shortDateFormat) { shortDateFormat.format(Date(timestampMs)) }
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "Never"
        val diff = nowMs - timestampMs
        if (diff < 60_000L) return "Just now"
        val minutes = diff / 60_000L
        if (minutes < 60L) return "${minutes}m ago"
        val hours = minutes / 60L
        if (hours < 24L) return "${hours}h ago"
        val days = hours / 24L
        if (days < 30L) return "${days}d ago"
        return formatShortDate(timestampMs)
    }

    fun extractExtension(fileName: String): String {
        val trimmed = fileName.trim()
        val lastDot = trimmed.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == trimmed.length - 1) return ""
        return trimmed.substring(lastDot + 1).lowercase(Locale.US)
    }

    fun classifyCategory(
        extension: String,
        mimeType: String = "",
        relativePath: String? = null
    ): VoidFileCategory {
        val ext = extension.lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return when {
            ext == "apk" || ext == "apks" || ext == "xapk" || mime == "application/vnd.android.package-archive" ->
                VoidFileCategory.APKS
            ext in ARCHIVE_EXTS || mime.contains("zip") || mime.contains("tar") || mime.contains("rar") || mime.contains("7z") ->
                VoidFileCategory.ARCHIVES
            ext in IMAGE_EXTS || mime.startsWith("image/") ->
                VoidFileCategory.IMAGES
            ext in VIDEO_EXTS || mime.startsWith("video/") ->
                VoidFileCategory.VIDEOS
            ext in AUDIO_EXTS || mime.startsWith("audio/") ->
                VoidFileCategory.AUDIO
            ext in DOC_EXTS || mime.startsWith("text/") || mime == "application/pdf" || mime.contains("document") || mime.contains("spreadsheet") || mime.contains("presentation") ->
                VoidFileCategory.DOCUMENTS
            relativePath?.contains("download", ignoreCase = true) == true ->
                VoidFileCategory.DOWNLOADS
            else -> VoidFileCategory.OTHER
        }
    }

    fun parseSizeToken(raw: String): Long? {
        val cleaned = raw.trim().uppercase(Locale.US)
        val match = Regex("^([0-9]+(?:\\.[0-9]+)?)\\s*(B|KB|K|MB|M|GB|G|TB|T)?$").matchEntire(cleaned)
            ?: return null
        val number = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = match.groupValues[2]
        val multiplier = when (unit) {
            "", "B" -> 1.0
            "K", "KB" -> KB
            "M", "MB" -> MB
            "G", "GB" -> GB
            "T", "TB" -> TB
            else -> return null
        }
        return (number * multiplier).toLong()
    }

    val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "raw", "dng", "svg")
    val VIDEO_EXTS = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "wmv", "flv", "ts")
    val AUDIO_EXTS = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr")
    val DOC_EXTS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv",
        "json", "xml", "yaml", "yml", "kt", "java", "py", "js", "ts", "html", "css",
        "rtf", "odt", "epub", "log", "ini", "conf", "sql"
    )
    val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso")
    val TEXT_PREVIEW_EXTS = setOf(
        "txt", "md", "csv", "json", "xml", "yaml", "yml", "kt", "java", "py", "js",
        "ts", "html", "css", "log", "ini", "conf", "sql", "gradle", "kts", "sh", "properties"
    )
}
