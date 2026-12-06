package com.andarer.devicekeeper.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Creates a portable ZIP backup containing the Room database and all locally stored media.
 * The caller supplies an output URI obtained from Android's Storage Access Framework.
 */
object BackupManager {
    private const val DATABASE_NAME = "devicekeeper.db"
    private const val PHOTO_DIRECTORY = "device_photos"

    suspend fun export(context: Context, destination: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val databaseFile = context.getDatabasePath(DATABASE_NAME)
            require(databaseFile.isFile) { "База данных ещё не создана" }

            // Ask SQLite to flush committed WAL pages into the main database before copying it.
            val sqlite = SQLiteDatabase.openDatabase(
                databaseFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE
            )
            try {
                sqlite.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { cursor ->
                    if (cursor.moveToFirst() && cursor.getInt(0) != 0) {
                        throw IllegalStateException("Не удалось завершить запись базы данных")
                    }
                }
            } finally {
                sqlite.close()
            }

            val photoDirectory = File(context.filesDir, PHOTO_DIRECTORY)
            val photoFiles = photoDirectory.takeIf { it.isDirectory }
                ?.walkTopDown()?.filter { it.isFile }?.toList().orEmpty()

            val output = requireNotNull(context.contentResolver.openOutputStream(destination, "wt")) {
                "Не удалось создать файл резервной копии"
            }
            var copiedFiles = 0
            ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                zip.putNextEntry(ZipEntry("database/$DATABASE_NAME"))
                databaseFile.inputStream().buffered().use { it.copyTo(zip) }
                zip.closeEntry()
                copiedFiles++

                // Include SQLite sidecars if they still exist after checkpointing.
                listOf("-wal", "-shm").forEach { suffix ->
                    val sidecar = File(databaseFile.absolutePath + suffix)
                    if (sidecar.isFile && sidecar.length() > 0L) {
                        zip.putNextEntry(ZipEntry("database/$DATABASE_NAME$suffix"))
                        sidecar.inputStream().buffered().use { it.copyTo(zip) }
                        zip.closeEntry()
                        copiedFiles++
                    }
                }

                photoFiles.forEach { file ->
                    val relative = file.relativeTo(photoDirectory).invariantSeparatorsPath
                    zip.putNextEntry(ZipEntry("$PHOTO_DIRECTORY/$relative"))
                    file.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                    copiedFiles++
                }

                val createdAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date())
                val manifest = """
                    DeviceKeeper backup
                    formatVersion=1
                    database=$DATABASE_NAME
                    createdAt=$createdAt
                    photoFiles=${photoFiles.size}
                """.trimIndent()
                zip.putNextEntry(ZipEntry("BACKUP_INFO.txt"))
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            copiedFiles
        }
    }
}
