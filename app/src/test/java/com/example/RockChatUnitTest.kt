package com.example

import com.example.core.MediaUtils
import com.example.data.model.MessageType
import com.example.data.model.OnlineState
import com.example.data.model.PrivacyLastSeen
import com.example.data.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RockChatUnitTest {

    @Test
    fun deterministicDirectConversationId_isOrderIndependent() {
        val idAB = MediaUtils.deterministicDirectConversationId("user_b", "user_a")
        val idBA = MediaUtils.deterministicDirectConversationId("user_a", "user_b")
        assertEquals(idAB, idBA)
        assertTrue(idAB.startsWith("dm_"))
    }

    @Test
    fun sanitizeUsername_stripsInvalidCharactersAndAtPrefix() {
        assertEquals("sayanth.rock_01", MediaUtils.sanitizeUsername("@sayanth.rock_01!"))
        assertEquals(30, MediaUtils.sanitizeUsername("a".repeat(50)).length)
    }

    @Test
    fun defaultUsername_alwaysMeetsMinimumLength() {
        val generated = MediaUtils.defaultUsernameFromEmailOrName("A", "x@y.com", "abcdef12345")
        assertTrue(generated.length >= 3)
    }

    @Test
    fun formatFileSize_formatsBytesKbAndMb() {
        assertEquals("0 B", MediaUtils.formatFileSize(0L))
        assertEquals("512 B", MediaUtils.formatFileSize(512L))
        assertEquals("2 KB", MediaUtils.formatFileSize(2048L))
        assertEquals("1.5 MB", MediaUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:05", MediaUtils.formatDuration(5_000L))
        assertEquals("1:05", MediaUtils.formatDuration(65_000L))
    }

    @Test
    fun enums_fallbackSafelyOnUnknownWireValues() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromWire("unknown_theme"))
        assertEquals(ThemeMode.AMOLED, ThemeMode.fromWire("amoled"))
        assertEquals(PrivacyLastSeen.EVERYONE, PrivacyLastSeen.fromWire("invalid"))
        assertEquals(OnlineState.OFFLINE, OnlineState.fromWire("ghost"))
        assertEquals(MessageType.TEXT, MessageType.fromWire("mystery"))
        assertEquals(MessageType.VOICE, MessageType.fromWire("voice"))
    }
}
