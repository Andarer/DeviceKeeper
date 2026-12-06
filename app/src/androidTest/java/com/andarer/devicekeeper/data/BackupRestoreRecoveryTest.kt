package com.andarer.devicekeeper.data

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BackupRestoreRecoveryTest {
    private fun isolatedContext(): Pair<Context, File> {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val root = File(base.cacheDir, "restore-recovery-${System.nanoTime()}")
        val files = File(root, "files").apply { mkdirs() }
        val databases = File(root, "databases").apply { mkdirs() }
        val context = object : ContextWrapper(base) {
            override val filesDir: File get() = files
            override fun getDatabasePath(name: String): File = File(databases, name)
        }
        return context to root
    }

    private fun write(file: File, value: String) {
        file.parentFile?.mkdirs()
        file.writeText(value)
    }

    private fun journal(rollback: File) {
        write(
            File(rollback, "RESTORE_JOURNAL"),
            "version=1\ndatabase=true\nwal=true\nshm=true\nphotos=true\n"
        )
    }

    @Test
    fun recoversOldDatabaseAndMediaAfterInterruptedInstall() {
        val (context, root) = isolatedContext()
        try {
            val database = context.getDatabasePath("devicekeeper.db")
            val rollback = File(context.filesDir, "restore_rollback")
            val photos = File(context.filesDir, "device_photos")

            write(File(rollback, "devicekeeper.db"), "old-db")
            write(File(rollback, "devicekeeper.db-wal"), "old-wal")
            write(File(rollback, "devicekeeper.db-shm"), "old-shm")
            write(File(rollback, "device_photos/photo.jpg"), "old-photo")
            write(database, "partially-installed-db")
            write(File(database.absolutePath + "-wal"), "partial-wal")
            write(File(database.absolutePath + "-shm"), "partial-shm")
            write(File(photos, "photo.jpg"), "new-photo")
            // The archive was still queued when the previous process crashed.
            // Recovery must roll back and must not immediately replay this archive.
            write(File(context.filesDir, "restore_pending/database/devicekeeper.db"), "queued-new-db")
            write(File(context.filesDir, "restore_pending/RESTORE_PENDING"), "DeviceKeeper restore v1")
            journal(rollback)

            val result = BackupManager.applyPendingRestore(context)
            assertTrue(result.isSuccess)
            assertFalse(result.getOrThrow())
            assertTrue(database.readText() == "old-db")
            assertTrue(File(database.absolutePath + "-wal").readText() == "old-wal")
            assertTrue(File(database.absolutePath + "-shm").readText() == "old-shm")
            assertTrue(File(photos, "photo.jpg").readText() == "old-photo")
            assertFalse(rollback.exists())
            assertFalse(File(context.filesDir, "restore_pending").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun resumesRollbackThatWasInterruptedMidway() {
        val (context, root) = isolatedContext()
        try {
            val database = context.getDatabasePath("devicekeeper.db")
            val rollback = File(context.filesDir, "restore_rollback")
            val photos = File(context.filesDir, "device_photos")

            // Database was already moved back before the previous process stopped.
            write(database, "old-db")
            write(File(rollback, "devicekeeper.db-wal"), "old-wal")
            write(File(database.absolutePath + "-shm"), "old-shm")
            write(File(rollback, "device_photos/photo.jpg"), "old-photo")
            write(File(photos, "photo.jpg"), "partial-new-photo")
            journal(rollback)

            val result = BackupManager.applyPendingRestore(context)
            assertTrue(result.isSuccess)
            assertFalse(result.getOrThrow())
            assertTrue(database.readText() == "old-db")
            assertTrue(File(database.absolutePath + "-wal").readText() == "old-wal")
            assertTrue(File(database.absolutePath + "-shm").readText() == "old-shm")
            assertTrue(File(photos, "photo.jpg").readText() == "old-photo")
            assertFalse(rollback.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun committedRestoreOnlyCleansLeftoversAndNeverRollsBack() {
        val (context, root) = isolatedContext()
        try {
            val database = context.getDatabasePath("devicekeeper.db")
            val rollback = File(context.filesDir, "restore_rollback")
            val pending = File(context.filesDir, "restore_pending")
            write(database, "new-committed-db")
            write(File(context.filesDir, "RESTORE_COMMITTED"), "DeviceKeeper restore committed")
            write(File(rollback, "partial-old-backup"), "old-data")
            write(File(pending, "RESTORE_PENDING"), "DeviceKeeper restore v1")

            val result = BackupManager.applyPendingRestore(context)
            assertTrue(result.isSuccess)
            assertFalse(result.getOrThrow())
            assertTrue(database.readText() == "new-committed-db")
            assertFalse(rollback.exists())
            assertFalse(pending.exists())
            assertFalse(File(context.filesDir, "RESTORE_COMMITTED").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun corruptCommitMarkerPreservesRollbackAndPendingFiles() {
        val (context, root) = isolatedContext()
        try {
            val rollback = File(context.filesDir, "restore_rollback")
            val pending = File(context.filesDir, "restore_pending")
            val original = File(rollback, "original.db").apply { parentFile?.mkdirs(); writeText("keep-me") }
            write(File(context.filesDir, "RESTORE_COMMITTED"), "corrupt")
            write(File(pending, "RESTORE_PENDING"), "DeviceKeeper restore v1")

            val result = BackupManager.applyPendingRestore(context)
            assertTrue(result.isFailure)
            assertTrue(original.readText() == "keep-me")
            assertTrue(File(pending, "RESTORE_PENDING").isFile)
        } finally {
            root.deleteRecursively()
        }
    }
}
