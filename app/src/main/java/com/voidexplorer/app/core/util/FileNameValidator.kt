package com.voidexplorer.app.core.util

object FileNameValidator {
    private val INVALID_CHARS = setOf('/', '\\', '\u0000', ':', '*', '?', '"', '<', '>', '|')

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    fun validate(rawName: String): ValidationResult {
        val name = rawName.trim()
        if (name.isEmpty()) return ValidationResult.Invalid("Name cannot be empty")
        if (name == "." || name == "..") return ValidationResult.Invalid("Name cannot be '.' or '..'")
        if (name.contains("..")) return ValidationResult.Invalid("Path traversal ('..') is not allowed")
        if (name.any { it in INVALID_CHARS }) {
            return ValidationResult.Invalid("Name contains invalid characters (/ \\ : * ? \" < > |)")
        }
        if (name.length > 255) return ValidationResult.Invalid("Name exceeds 255 characters")
        return ValidationResult.Valid
    }

    fun sanitize(rawName: String): String {
        val cleaned = rawName.trim()
            .map { if (it in INVALID_CHARS) '_' else it }
            .joinToString("")
            .replace("..", "_")
        return cleaned.ifBlank { "untitled" }.take(255)
    }

    /**
     * Generates a non-conflicting filename using the pattern `name (1).ext`, `name (2).ext`, etc.
     */
    fun resolveKeepBothName(desiredName: String, existingNames: Set<String>): String {
        val lowerExisting = existingNames.map { it.lowercase() }.toSet()
        if (desiredName.lowercase() !in lowerExisting) return desiredName

        val lastDot = desiredName.lastIndexOf('.')
        val hasExtension = lastDot > 0 && lastDot < desiredName.length - 1
        val base = if (hasExtension) desiredName.substring(0, lastDot) else desiredName
        val ext = if (hasExtension) desiredName.substring(lastDot) else ""

        var index = 1
        while (index < 10_000) {
            val candidate = "$base ($index)$ext"
            if (candidate.lowercase() !in lowerExisting) return candidate
            index++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }
}
