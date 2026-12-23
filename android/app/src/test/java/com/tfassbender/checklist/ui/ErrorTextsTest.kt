package com.tfassbender.checklist.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ErrorTextsTest {
    @Test
    fun `every error code of the server has a text`() {
        val source = File("../../src/main/java/net/tfassbender/checklist/error/ErrorCode.java").readText()
        val codes = Regex("""^\s*([A-Z_]+)\(Status\.""", RegexOption.MULTILINE).findAll(source).map { it.groupValues[1] }.toSet()

        assertTrue(codes.isNotEmpty())
        assertEquals(codes, SERVER_ERROR_TEXTS.keys)
    }
}
