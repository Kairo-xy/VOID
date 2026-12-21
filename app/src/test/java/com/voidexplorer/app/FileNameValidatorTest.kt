package com.voidexplorer.app

import com.voidexplorer.app.core.util.FileNameValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNameValidatorTest {
    @Test
    fun validate_rejectsPathTraversalAndIllegalCharacters() {
        assertTrue(FileNameValidator.validate("").isInvalid())
        assertTrue(FileNameValidator.validate("..").isInvalid())
        assertTrue(FileNameValidator.validate("../secret.txt").isInvalid())
        assertTrue(FileNameValidator.validate("bad/name.txt").isInvalid())
        assertTrue(FileNameValidator.validate("bad\u0000name.txt").isInvalid())
        assertTrue(FileNameValidator.validate("valid_report-2026.pdf") is FileNameValidator.ValidationResult.Valid)
    }

    @Test
    fun resolveKeepBothName_generatesSequentialSuffix() {
        val existing = setOf("photo.jpg", "photo (1).jpg")
        assertEquals("photo (2).jpg", FileNameValidator.resolveKeepBothName("photo.jpg", existing))
        assertEquals("notes.txt", FileNameValidator.resolveKeepBothName("notes.txt", existing))
    }

    private fun FileNameValidator.ValidationResult.isInvalid() =
        this is FileNameValidator.ValidationResult.Invalid
}
