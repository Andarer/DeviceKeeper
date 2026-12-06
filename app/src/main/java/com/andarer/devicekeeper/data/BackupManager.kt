package com.andarer.devicekeeper.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest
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

            // Flush committed WAL pages and verify the database before creating the archive.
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
                sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                        throw IllegalStateException("Проверка целостности базы данных не пройдена")
                    }
                }
            } finally {
                sqlite.close()
            }

            val photoDirectory = File(context.filesDir, PHOTO_DIRECTORY)
            val photoFiles = photoDirectory.takeIf { it.isDirectory }
                ?.walkTopDown()?.filter { it.isFile }?.toList().orEmpty()
            val filesToArchive = mutableListOf<Pair<String, File>>()
            filesToArchive += "database/$DATABASE_NAME" to databaseFile

            // Include SQLite sidecars if they still exist after checkpointing.
            listOf("-wal", "-shm").forEach { suffix ->
                val sidecar = File(databaseFile.absolutePath + suffix)
                if (sidecar.isFile && sidecar.length() > 0L) {
                    filesToArchive += "database/$DATABASE_NAME$suffix" to sidecar
                }
            }
            photoFiles.forEach { file ->
                val relative = file.relativeTo(photoDirectory).invariantSeparatorsPath
                filesToArchive += "$PHOTO_DIRECTORY/$relative" to file
            }

            val output = requireNotNull(context.contentResolver.openOutputStream(destination, "wt")) {
                "Не удалось создать файл резервной копии"
            }
            val checksums = mutableListOf<Pair<String, String>>()
            ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                filesToArchive.forEach { (archivePath, file) ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    zip.putNextEntry(ZipEntry(archivePath))
                    file.inputStream().buffered().use { raw ->
                        DigestInputStream(raw, digest).use { input -> input.copyTo(zip) }
                    }
                    zip.closeEntry()
                    checksums += archivePath to digest.digest().toHexString()
                }

                val createdAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date())
                val manifest = buildString {
                    appendLine("DeviceKeeper backup")
                    appendLine("formatVersion=2")
                    appendLine("database=$DATABASE_NAME")
                    appendLine("createdAt=$createdAt")
                    appendLine("photoFiles=${photoFiles.size}")
                    appendLine("fileCount=${filesToArchive.size}")
                    checksums.forEach { (path, hash) -> appendLine("sha256.$path=$hash") }
                }.trimEnd()
                zip.putNextEntry(ZipEntry("BACKUP_INFO.txt"))
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            filesToArchive.size
        }
    }

    private fun ByteArray.toHexString(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }
}
