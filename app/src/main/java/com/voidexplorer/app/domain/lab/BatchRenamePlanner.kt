package com.voidexplorer.app.domain.lab

import com.voidexplorer.app.core.util.FileNameValidator

data class BatchRenameOptions(
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val useNumbering: Boolean = false,
    val startNumber: Int = 1,
    val paddingDigits: Int = 2,
    val separator: String = "_"
)

data class RenamePreviewItem(
    val uri: String,
    val originalName: String,
    val newName: String,
    val isValid: Boolean,
    val isChanged: Boolean,
    val error: String? = null
)

object BatchRenamePlanner {

    fun plan(
        items: List<Pair<String, String>>, // uri to originalName
        options: BatchRenameOptions
    ): List<RenamePreviewItem> {
        val rawProposals = items.mapIndexed { index, (uri, originalName) ->
            val lastDot = originalName.lastIndexOf('.')
            val hasExt = lastDot > 0 && lastDot < originalName.length - 1
            val baseOriginal = if (hasExt) originalName.substring(0, lastDot) else originalName
            val ext = if (hasExt) originalName.substring(lastDot) else ""

            var base = baseOriginal
            if (options.findText.isNotEmpty()) {
                base = base.replace(options.findText, options.replaceText)
            }
            val numberPart = if (options.useNumbering) {
                val num = options.startNumber + index
                val padded = num.toString().padStart(options.paddingDigits.coerceIn(1, 6), '0')
                "${options.separator}$padded"
            } else {
                ""
            }
            val proposed = "${options.prefix}${base}${options.suffix}${numberPart}${ext}"
            Triple(uri, originalName, proposed)
        }

        val counts = rawProposals.groupingBy { it.third.lowercase() }.eachCount()

        return rawProposals.map { (uri, originalName, proposed) ->
            val validation = FileNameValidator.validate(proposed)
            val collision = (counts[proposed.lowercase()] ?: 0) > 1
            when {
                validation is FileNameValidator.ValidationResult.Invalid -> RenamePreviewItem(
                    uri = uri,
                    originalName = originalName,
                    newName = proposed,
                    isValid = false,
                    isChanged = proposed != originalName,
                    error = validation.reason
                )
                collision -> RenamePreviewItem(
                    uri = uri,
                    originalName = originalName,
                    newName = proposed,
                    isValid = false,
                    isChanged = proposed != originalName,
                    error = "Name collision with another item"
                )
                else -> RenamePreviewItem(
                    uri = uri,
                    originalName = originalName,
                    newName = proposed,
                    isValid = true,
                    isChanged = proposed != originalName
                )
            }
        }
    }
}
