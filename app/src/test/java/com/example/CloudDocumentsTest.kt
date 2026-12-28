package com.example

import com.example.data.repository.decodeMacro
import com.example.data.repository.decodeProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudDocumentsTest {
    @Test fun malformedMacroAndProfileDoNotDiscardTheirValidNeighbors() {
        val macros = listOf(
            mapOf("label" to "Bad keys", "shortcutKeys" to listOf("Ctrl", 3)),
            mapOf("label" to "Existing macro")
        )
        val profiles = listOf(
            mapOf("name" to "Bad address", "ipAddress" to 42),
            mapOf("name" to "Existing profile", "ipAddress" to "192.0.2.1")
        )
        assertEquals(listOf("Existing macro"), macros.mapNotNull { decodeMacro("m", it) }.map { it.label })
        assertEquals(listOf("Existing profile"), profiles.mapNotNull { decodeProfile("p", it) }.map { it.name })
    }
}
