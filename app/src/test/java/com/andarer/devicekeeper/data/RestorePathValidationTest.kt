package com.andarer.devicekeeper.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class RestorePathValidationTest {
    @Test
    fun acceptsOnlyKnownArchiveEntries() {
        assertTrue(isSafeRestoreEntryName("BACKUP_INFO.txt"))
        assertTrue(isSafeRestoreEntryName("database/devicekeeper.db"))
        assertTrue(isSafeRestoreEntryName("database/devicekeeper.db-wal"))
        assertTrue(isSafeRestoreEntryName("database/devicekeeper.db-shm"))
        assertTrue(isSafeRestoreEntryName("device_photos/device-1/photo.jpg"))
    }

    @Test
    fun rejectsUnsafeOrUnknownArchiveEntries() {
        assertFalse(isSafeRestoreEntryName("../devicekeeper.db"))
        assertFalse(isSafeRestoreEntryName("database/../devicekeeper.db"))
        assertFalse(isSafeRestoreEntryName("/database/devicekeeper.db"))
        assertFalse(isSafeRestoreEntryName("device_photos/../../private.txt"))
        assertFalse(isSafeRestoreEntryName("device_photos\\private.txt"))
        assertFalse(isSafeRestoreEntryName("unknown/payload.bin"))
        assertFalse(isSafeRestoreEntryName("device_photos/"))
    }

    @Test
    fun validatesRelativeMediaPaths() {
        assertTrue(isSafeRestoreMediaPath("device-1/photo.jpg"))
        assertTrue(isSafeRestoreMediaPath("nested/receipt.pdf"))
        assertFalse(isSafeRestoreMediaPath("../outside.jpg"))
        assertFalse(isSafeRestoreMediaPath("nested/../../outside.jpg"))
        assertFalse(isSafeRestoreMediaPath("/absolute/photo.jpg"))
        assertFalse(isSafeRestoreMediaPath("nested\\photo.jpg"))
        assertFalse(isSafeRestoreMediaPath("nested//photo.jpg"))
        assertFalse(isSafeRestoreMediaPath(""))
    }
}
