package com.andarer.devicekeeper.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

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
        assertFalse(isSafeRestoreEntryName("device_photos/./photo.jpg"))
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

    @Test
    fun parsesBackupManifestFieldsAndPaths() {
        val fields = parseBackupManifest(
            "DeviceKeeper backup\nformatVersion=2\ndatabase=devicekeeper.db\nfileCount=1\nsha256.database/devicekeeper.db=abc123"
        )
        assertEquals("2", fields["formatVersion"])
        assertEquals("devicekeeper.db", fields["database"])
        assertEquals("abc123", fields["sha256.database/devicekeeper.db"])
    }

    @Test
    fun rejectsDuplicateManifestFields() {
        assertManifestRejected("DeviceKeeper backup\nformatVersion=2\nformatVersion=2")
    }

    @Test
    fun rejectsMalformedManifestLines() {
        assertManifestRejected("DeviceKeeper backup\nnot-a-field")
        assertManifestRejected("Wrong header\nformatVersion=2")
    }

    @Test
    fun normalizesLegacyManagedMediaPaths() {
        assertEquals(
            "nested/photo.jpg",
            managedMediaRelativePath("/data/user/0/old.app/files/device_photos/nested/photo.jpg")
        )
        assertEquals(
            "nested/photo.jpg",
            managedMediaRelativePath("file:///data/user/0/old.app/files/device_photos/nested/photo.jpg")
        )
        assertEquals(
            "nested/photo.jpg",
            managedMediaRelativePath("device_photos/nested/photo.jpg")
        )
        assertNull(managedMediaRelativePath("content://provider/document/42"))
        assertNull(managedMediaRelativePath("/data/user/0/old.app/files/private/photo.jpg"))
    }

    @Test
    fun backupRejectsMediaSymlinksThatEscapeManagedDirectory() {
        val root = File(System.getProperty("java.io.tmpdir"), "devicekeeper-symlink-${System.nanoTime()}")
        val managedDir = File(root, "device_photos")
        val outsideFile = File(root, "private.txt")
        val link = File(managedDir, "linked.txt")
        try {
            assertTrue(managedDir.mkdirs())
            outsideFile.writeText("private")
            val created = runCatching {
                java.nio.file.Files.createSymbolicLink(link.toPath(), outsideFile.toPath())
            }.isSuccess
            org.junit.Assume.assumeTrue("Symbolic links are unavailable on this runner", created)
            assertFalse(isManagedMediaSource(managedDir, link))
            val normalFile = File(managedDir, "ordinary.txt").apply { writeText("safe") }
            assertTrue(isManagedMediaSource(managedDir, normalFile))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun resolvesOnlyFilesInsideManagedMediaDirectory() {
        val root = File(System.getProperty("java.io.tmpdir"), "devicekeeper-media-${System.nanoTime()}")
        val filesDir = File(root, "files")
        val managedDir = File(filesDir, "device_photos")
        val managedFile = File(managedDir, "photo.jpg")
        val outsideFile = File(root, "private.txt")
        try {
            assertTrue(managedDir.mkdirs())
            managedFile.writeText("managed")
            outsideFile.writeText("private")

            assertEquals(managedFile.canonicalFile,
                resolveManagedMediaFile(filesDir, managedFile.absolutePath))
            assertEquals(managedFile.canonicalFile,
                resolveManagedMediaFile(filesDir, "device_photos/photo.jpg"))
            assertEquals(managedFile.canonicalFile,
                resolveManagedMediaFile(filesDir, "file://${managedFile.absolutePath}"))
            assertEquals(null, resolveManagedMediaFile(filesDir, outsideFile.absolutePath))
            assertEquals(null, resolveManagedMediaFile(filesDir, "file://${outsideFile.absolutePath}"))
            assertEquals(null,
                resolveManagedMediaFile(filesDir, File(managedDir, "../private.txt").absolutePath))
            assertEquals(null, resolveManagedMediaFile(filesDir, "relative/photo.jpg"))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun assertManifestRejected(manifest: String) {
        try {
            parseBackupManifest(manifest)
            fail("Expected invalid manifest to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure.
        }
    }


    @Test
    fun validatesManifestAgainstArchiveInventory() {
        val hashes = mapOf(
            "database/devicekeeper.db" to "a".repeat(64),
            "device_photos/device-1/photo.jpg" to "b".repeat(64)
        )
        val fields = mapOf(
            "formatVersion" to "2",
            "database" to "devicekeeper.db",
            "createdAt" to "2026-12-06T20:00:00Z",
            "photoFiles" to "1",
            "fileCount" to "2",
            "sha256.database/devicekeeper.db" to hashes.getValue("database/devicekeeper.db"),
            "sha256.device_photos/device-1/photo.jpg" to hashes.getValue("device_photos/device-1/photo.jpg")
        )
        validateBackupManifest(fields, hashes)
    }

    @Test
    fun rejectsManifestWithExtraChecksumOrWrongPhotoCount() {
        val hashes = mapOf("database/devicekeeper.db" to "a".repeat(64))
        val base = mapOf(
            "formatVersion" to "2",
            "database" to "devicekeeper.db",
            "createdAt" to "2026-12-06T20:00:00Z",
            "photoFiles" to "0",
            "fileCount" to "1",
            "sha256.database/devicekeeper.db" to hashes.getValue("database/devicekeeper.db")
        )
        assertManifestRejected {
            validateBackupManifest(base + ("sha256.ghost" to "0".repeat(64)), hashes)
        }
        assertManifestRejected {
            validateBackupManifest(base + ("photoFiles" to "1"), hashes)
        }
    }

    @Test
    fun rejectsInvalidChecksumEncoding() {
        val hashes = mapOf("database/devicekeeper.db" to "not-a-sha256")
        val fields = mapOf(
            "formatVersion" to "2",
            "database" to "devicekeeper.db",
            "createdAt" to "2026-12-06T20:00:00Z",
            "photoFiles" to "0",
            "fileCount" to "1",
            "sha256.database/devicekeeper.db" to "not-a-sha256"
        )
        assertManifestRejected { validateBackupManifest(fields, hashes) }
    }

    private fun assertManifestRejected(block: () -> Unit) {
        try {
            block()
            fail("Expected invalid manifest to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure.
        }
    }

}
