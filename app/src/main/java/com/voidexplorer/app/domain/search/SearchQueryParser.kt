package com.voidexplorer.app.domain.search

import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import java.util.Locale

data class ParsedSearchQuery(
    val raw: String,
    val keywords: List<String> = emptyList(),
    val category: VoidFileCategory? = null,
    val extension: String? = null,
    val nameContains: String? = null,
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val modifiedOlderThanMs: Long? = null,
    val modifiedNewerThanMs: Long? = null
) {
    val isEmpty: Boolean
        get() = keywords.isEmpty() &&
            category == null &&
            extension == null &&
            nameContains == null &&
            minSizeBytes == null &&
            maxSizeBytes == null &&
            modifiedOlderThanMs == null &&
            modifiedNewerThanMs == null
}

object SearchQueryParser {
    private const val DAY_MS = 86_400_000L

    fun parse(rawInput: String, nowMs: Long = System.currentTimeMillis()): ParsedSearchQuery {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedSearchQuery(raw = "")

        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val keywords = mutableListOf<String>()
        var category: VoidFileCategory? = null
        var extension: String? = null
        var nameContains: String? = null
        var minSize: Long? = null
        var maxSize: Long? = null
        var olderThanMs: Long? = null
        var newerThanMs: Long? = null

        for (token in tokens) {
            val colonIdx = token.indexOf(':')
            if (colonIdx <= 0 || colonIdx == token.length - 1) {
                keywords.add(token.lowercase(Locale.US))
                continue
            }
            val key = token.substring(0, colonIdx).lowercase(Locale.US)
            val value = token.substring(colonIdx + 1).trim()
            when (key) {
                "type" -> {
                    category = when (value.lowercase(Locale.US)) {
                        "pdf", "doc", "docs", "document", "documents" -> VoidFileCategory.DOCUMENTS
                        "img", "image", "images", "photo", "photos" -> VoidFileCategory.IMAGES
                        "vid", "video", "videos" -> VoidFileCategory.VIDEOS
                        "aud", "audio", "music" -> VoidFileCategory.AUDIO
                        "zip", "archive", "archives" -> VoidFileCategory.ARCHIVES
                        "apk", "apks", "app" -> VoidFileCategory.APKS
                        "download", "downloads" -> VoidFileCategory.DOWNLOADS
                        else -> null
                    }
                    if (value.equals("pdf", ignoreCase = true)) {
                        extension = "pdf"
                    }
                }
                "ext" -> extension = value.removePrefix(".").lowercase(Locale.US)
                "name" -> nameContains = value.lowercase(Locale.US)
                "size" -> {
                    when {
                        value.startsWith(">=") -> FileSizeFormatter.parseSizeToken(value.drop(2))?.let { minSize = it }
                        value.startsWith(">") -> FileSizeFormatter.parseSizeToken(value.drop(1))?.let { minSize = it }
                        value.startsWith("<=") -> FileSizeFormatter.parseSizeToken(value.drop(2))?.let { maxSize = it }
                        value.startsWith("<") -> FileSizeFormatter.parseSizeToken(value.drop(1))?.let { maxSize = it }
                        else -> FileSizeFormatter.parseSizeToken(value)?.let { minSize = it }
                    }
                }
                "modified" -> {
                    val isOlder = value.startsWith(">") || value.startsWith("+")
                    val clean = value.removePrefix(">").removePrefix("<").removePrefix("+").removePrefix("-")
                    val daysMatch = Regex("^([0-9]+)d$", RegexOption.IGNORE_CASE).matchEntire(clean)
                    val days = daysMatch?.groupValues?.get(1)?.toLongOrNull()
                    if (days != null) {
                        val cutoff = nowMs - (days * DAY_MS)
                        if (isOlder) {
                            olderThanMs = cutoff
                        } else {
                            newerThanMs = cutoff
                        }
                    }
                }
                else -> keywords.add(token.lowercase(Locale.US))
            }
        }

        return ParsedSearchQuery(
            raw = trimmed,
            keywords = keywords,
            category = category,
            extension = extension,
            nameContains = nameContains,
            minSizeBytes = minSize,
            maxSizeBytes = maxSize,
            modifiedOlderThanMs = olderThanMs,
            modifiedNewerThanMs = newerThanMs
        )
    }

    fun matches(node: VoidFileNode, query: ParsedSearchQuery): Boolean {
        if (query.isEmpty) return true
        val lowerName = node.displayName.lowercase(Locale.US)
        val lowerExt = node.extension.lowercase(Locale.US)

        if (query.nameContains != null && !lowerName.contains(query.nameContains)) return false
        for (kw in query.keywords) {
            if (!lowerName.contains(kw)) return false
        }
        if (query.extension != null && lowerExt != query.extension) return false
        if (query.category != null && query.category != VoidFileCategory.ALL) {
            val cat = FileSizeFormatter.classifyCategory(node.extension, node.mimeType, node.relativePath)
            if (query.category == VoidFileCategory.DOWNLOADS) {
                val inDownloads = (node.relativePath ?: node.uri).contains("download", ignoreCase = true)
                if (!inDownloads) return false
            } else if (cat != query.category) {
                return false
            }
        }
        if (query.minSizeBytes != null && node.sizeBytes < query.minSizeBytes) return false
        if (query.maxSizeBytes != null && node.sizeBytes > query.maxSizeBytes) return false
        if (query.modifiedOlderThanMs != null && (node.lastModifiedMs <= 0L || node.lastModifiedMs > query.modifiedOlderThanMs)) {
            return false
        }
        if (query.modifiedNewerThanMs != null && node.lastModifiedMs < query.modifiedNewerThanMs) {
            return false
        }
        return true
    }
}
