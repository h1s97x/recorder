package com.zenkit.recorder.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingSharerTest {

    @Test
    fun mimeTypeFor_matchesFileExtension() {
        assertEquals("audio/mp4", RecordingSharer.mimeTypeFor("会议.m4a"))
        assertEquals("audio/mpeg", RecordingSharer.mimeTypeFor("播客.MP3"))
        assertEquals("audio/x-wav", RecordingSharer.mimeTypeFor("a.wav"))
        assertEquals("audio/ogg", RecordingSharer.mimeTypeFor("a.ogg"))
        assertEquals("audio/flac", RecordingSharer.mimeTypeFor("a.flac"))
        assertEquals("audio/aac", RecordingSharer.mimeTypeFor("a.aac"))
        assertEquals("audio/amr", RecordingSharer.mimeTypeFor("a.amr"))
        assertEquals("audio/opus", RecordingSharer.mimeTypeFor("a.opus"))
        assertEquals("audio/3gpp", RecordingSharer.mimeTypeFor("a.3gp"))
        assertEquals("audio/mp4", RecordingSharer.mimeTypeFor("no-extension"))
    }
}
