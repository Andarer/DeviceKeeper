package com.andarer.devicekeeper.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import com.andarer.devicekeeper.data.local.DeviceKeeperDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.zip.ZipInputStream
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
internal fun isSafeRestoreEntryName(name: String): Boolean {
    if (name.isBlank() || name.startsWith("/") || name.any { it.code == 92 }) return false
    if (name.split('/').any { it == ".." || it == "." || it.isBlank() }) return false
    return name == "BACKUP_INFO.txt" ||
        name == "database/devicekeeper.db" ||
        name == "database/devicekeeper.db-wal" ||
        name == "database/devicekeeper.db-shm" ||
        name.startsWith("device_photos/")
}

internal fun isSafeRestoreMediaPath(relative: String): Boolean =
    relative.isNotBlank() &&
        !relative.startsWith("/") &&
        relative.none { it.code == 92 } &&
        relative.split('/').none { it == ".." || it.isBlank() || it == "." }

internal fun isManagedMediaSource(photoDirectory: File, source: File): Boolean = runCatching {
    val root = photoDirectory.canonicalFile
    val candidate = source.canonicalFile
    candidate.isFile && candidate.path.startsWith(root.path + File.separator)
}.getOrDefault(false)

internal fun managedMediaRelativePath(path: String): String? {
    val localPath = when {
        path.startsWith("file:") -> runCatching { URI(path).path }.getOrNull() ?: return null
        path.startsWith("/") -> path
        path.startsWith("device_photos/") -> return path.removePrefix("device_photos/")
        else -> return null
    }
    val marker = "/device_photos/"
    val markerIndex = localPath.indexOf(marker)
    return if (markerIndex >= 0) localPath.substring(markerIndex + marker.length) else null
}

internal fun parseBackupManifest(text: String): Map<String, String> {
    val lines = text.lineSequence().toList()
    require(lines.firstOrNull() == "DeviceKeeper backup") { "Некорректный манифест резервной копии" }
    val fields = linkedMapOf<String, String>()
    lines.drop(1).filter { it.isNotBlank() }.forEach { line ->
        val at = line.indexOf('=')
        require(at > 0 && at < line.lastIndex) { "Некорректная строка манифеста" }
        val key = line.substring(0, at)
        val value = line.substring(at + 1)
        require(fields.put(key, value) == null) { "Повторяющееся поле манифеста: $key" }
    }
    return fields
}

internal fun validateBackupManifest(fields: Map<String, String>, hashes: Map<String, String>) {
    require(fields["formatVersion"] == "2" && fields["database"] == "devicekeeper.db") {
        "Неподдерживаемый формат резервной копии"
    }
    require(!fields["createdAt"].isNullOrBlank()) { "В манифесте отсутствует дата создания" }
    val fileCount = fields["fileCount"]?.toIntOrNull()
        ?: throw IllegalArgumentException("Некорректное количество файлов в манифесте")
    require(fileCount == hashes.size) { "Количество файлов не совпадает с манифестом" }
    val photoCount = fields["photoFiles"]?.toIntOrNull()
        ?: throw IllegalArgumentException("Некорректное количество фотографий в манифесте")
    require(photoCount >= 0 && photoCount == hashes.keys.count { it.startsWith("device_photos/") }) {
        "Количество вложений не совпадает с манифестом"
    }
    val expectedKeys = setOf("formatVersion", "database", "createdAt", "photoFiles", "fileCount") +
        hashes.keys.map { "sha256.$it" }
    require(fields.keys == expectedKeys) { "Состав полей манифеста не совпадает с архивом" }
    hashes.forEach { (path, hash) ->
        require(hash.matches(Regex("[0-9a-f]{64}")) && fields["sha256.$path"] == hash) {
            "Контрольная сумма не совпадает: $path"
        }
    }
}

object BackupManager {
    private val restoreLock = Any()
    private const val DATABASE_NAME = "devicekeeper.db"
    private const val PHOTO_DIRECTORY = "device_photos"
    private const val MAX_ARCHIVE_ENTRIES = 10_000
    private const val MAX_ARCHIVE_UNCOMPRESSED_BYTES = 512L * 1024L * 1024L

    suspend fun export(context: Context, destination: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val databaseFile = context.getDatabasePath(DATABASE_NAME)
            require(databaseFile.isFile) { "База данных ещё не создана" }

            // Copy DB and media into an immutable snapshot while writes are paused.
            // ZIP compression and SAF output happen only after releasing the coordinator.
            val snapshot = File(context.cacheDir, "backup_snapshot_${System.nanoTime()}").apply {
                deleteRecursively()
                mkdirs()
            }
            try {
                val filesToArchive = mutableListOf<Pair<String, File>>()
                var photoCount = 0
                BackupCoordinator.mutex.withLock {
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

                    val snapshotDb = File(snapshot, "database/$DATABASE_NAME")
                    snapshotDb.parentFile?.mkdirs()
                    databaseFile.copyTo(snapshotDb, overwrite = true)
                    filesToArchive += "database/$DATABASE_NAME" to snapshotDb

                    // FULL checkpoint folds committed WAL pages into the main database.
                    // Sidecars are intentionally excluded: live SQLite may recreate them after unlock.
                    val photoDirectory = File(context.filesDir, PHOTO_DIRECTORY)
                    val photoFiles = photoDirectory.takeIf { it.isDirectory }
                        ?.walkTopDown()?.filter { it.isFile }?.toList().orEmpty()
                    photoCount = photoFiles.size
                    photoFiles.forEach { source ->
                        // Do not follow a file symlink outside app-managed storage into a backup.
                        require(isManagedMediaSource(photoDirectory, source)) {
                            "Обнаружен файл вложения за пределами защищённого каталога"
                        }
                        val relative = source.relativeTo(photoDirectory)
                        val target = File(snapshot, "$PHOTO_DIRECTORY/${relative.path}")
                        target.parentFile?.mkdirs()
                        source.copyTo(target, overwrite = true)
                        filesToArchive += "$PHOTO_DIRECTORY/${relative.invariantSeparatorsPath}" to target
                    }
                }

            require(filesToArchive.size + 1 <= MAX_ARCHIVE_ENTRIES) {
                "В резервной копии слишком много файлов для последующего восстановления"
            }
            val uncompressedBytes = filesToArchive.fold(0L) { total, item ->
                Math.addExact(total, item.second.length())
            }
            require(uncompressedBytes <= MAX_ARCHIVE_UNCOMPRESSED_BYTES) {
                "Резервная копия превышает поддерживаемый размер 512 МБ"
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
                    appendLine("photoFiles=$photoCount")
                    appendLine("fileCount=${filesToArchive.size}")
                    checksums.forEach { (path, hash) -> appendLine("sha256.$path=$hash") }
                }.trimEnd()
                zip.putNextEntry(ZipEntry("BACKUP_INFO.txt"))
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            filesToArchive.size
            } finally {
                snapshot.deleteRecursively()
            }
        }
    }


    suspend fun stageRestore(context: Context, source: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val staging = File(context.filesDir, "restore_importing")
            val staged = File(context.filesDir, "restore_staged")
            if (staging.exists()) require(staging.deleteRecursively()) {
                "Не удалось очистить предыдущую незавершённую проверку архива"
            }
            require(staging.mkdirs() || staging.isDirectory) {
                "Не удалось создать временный каталог проверки архива"
            }
            val seen = linkedSetOf<String>()
            val hashes = linkedMapOf<String, String>()
            var manifestText: String? = null
            var totalBytes = 0L
            requireNotNull(context.contentResolver.openInputStream(source)) { "Не удалось открыть архив" }.use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    var count = 0
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        count++
                        require(count <= MAX_ARCHIVE_ENTRIES) { "В архиве слишком много файлов" }
                        val name = entry.name
                        require(!entry.isDirectory && isSafeRestoreEntryName(name)) {
                            "Небезопасный путь или неизвестный элемент архива: $name"
                        }
                        require(seen.add(name)) { "Повторяющийся элемент архива: $name" }
                        if (name == "BACKUP_INFO.txt") {
                            val bytes = ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                require(bytes.size() + n <= 1024 * 1024) { "Слишком большой манифест" }
                                bytes.write(buffer, 0, n)
                            }
                            manifestText = bytes.toString("UTF-8")
                        } else {
                            val target = when {
                                name == "database/$DATABASE_NAME" ||
                                    name == "database/$DATABASE_NAME-wal" ||
                                    name == "database/$DATABASE_NAME-shm" -> File(staging, name)
                                name.startsWith("$PHOTO_DIRECTORY/") -> File(staging, name)
                                else -> null
                            }
                            if (target != null) {
                                val root = File(staging, if (name.startsWith("$PHOTO_DIRECTORY/")) PHOTO_DIRECTORY else "database").canonicalPath + File.separator
                                require(target.canonicalPath.startsWith(root)) { "Недопустимый путь файла" }
                                target.parentFile?.mkdirs()
                            }
                            val digest = MessageDigest.getInstance("SHA-256")
                            val output = target?.outputStream()?.buffered()
                            val buffer = ByteArray(16384)
                            try {
                                while (true) {
                                    val n = zip.read(buffer)
                                    if (n < 0) break
                                    totalBytes += n
                                    require(totalBytes <= MAX_ARCHIVE_UNCOMPRESSED_BYTES) { "Архив превышает 512 МБ" }
                                    digest.update(buffer, 0, n)
                                    output?.write(buffer, 0, n)
                                }
                            } finally {
                                output?.close()
                            }
                            hashes[name] = digest.digest().toHexString()
                        }
                        zip.closeEntry()
                    }
                }
            }
            val manifest = requireNotNull(manifestText) { "Нет манифеста резервной копии" }
            val fields = parseBackupManifest(manifest)
            validateBackupManifest(fields, hashes)
            require(seen.contains("database/$DATABASE_NAME")) { "В архиве отсутствует база данных" }

            val dbFile = File(staging, "database/$DATABASE_NAME")
            require(dbFile.isFile && dbFile.length() > 0L) { "Файл базы данных пуст" }
            val sqlite = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    require(cursor.moveToFirst() && cursor.getString(0) == "ok") { "База данных повреждена" }
                }
                sqlite.rawQuery("PRAGMA user_version", null).use { cursor ->
                    require(cursor.moveToFirst() && cursor.getInt(0) == 5) {
                        "Поддерживается восстановление только базы данных схемы v5"
                    }
                }
                sqlite.rawQuery("PRAGMA foreign_key_check", null).use { cursor ->
                    require(!cursor.moveToFirst()) { "В базе нарушены связи между записями" }
                }
                sqlite.rawQuery(
                    "SELECT 1 FROM repairs r JOIN issues i ON i.id = r.issueId " +
                        "WHERE r.deviceId != i.deviceId LIMIT 1",
                    null
                ).use { cursor ->
                    require(!cursor.moveToFirst()) {
                        "В резервной копии ремонт связан с неисправностью другого устройства"
                    }
                }
                val photos = File(staging, PHOTO_DIRECTORY)
                val newRoot = File(context.filesDir, PHOTO_DIRECTORY).absolutePath
                // Read rows first, then update after closing each cursor. This avoids
                // mutating a table while its cursor is still iterating over that table.
                val devicePhotos = mutableListOf<Pair<Long, String>>()
                sqlite.rawQuery("SELECT id, photoUri FROM devices WHERE photoUri != ''", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        devicePhotos += cursor.getLong(0) to cursor.getString(1)
                    }
                }
                devicePhotos.forEach { (id, old) ->
                    managedMediaRelativePath(old)?.let { relative ->
                        val photoFile = File(photos, relative)
                        val photoRoot = photos.canonicalPath + File.separator
                        require(isSafeRestoreMediaPath(relative) &&
                            photoFile.canonicalPath.startsWith(photoRoot) && photoFile.isFile) {
                            "Не найдена или небезопасна фотография: $relative"
                        }
                        sqlite.execSQL("UPDATE devices SET photoUri = ? WHERE id = ?",
                            arrayOf("$newRoot/$relative", id))
                    }
                }

                val attachmentFiles = mutableListOf<Pair<Long, String>>()
                sqlite.rawQuery("SELECT id, fileUri FROM attachments WHERE fileUri != ''", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        attachmentFiles += cursor.getLong(0) to cursor.getString(1)
                    }
                }
                attachmentFiles.forEach { (id, old) ->
                    managedMediaRelativePath(old)?.let { relative ->
                        val attachmentFile = File(photos, relative)
                        val photoRoot = photos.canonicalPath + File.separator
                        require(isSafeRestoreMediaPath(relative) &&
                            attachmentFile.canonicalPath.startsWith(photoRoot) && attachmentFile.isFile) {
                            "Не найдено или небезопасно вложение: $relative"
                        }
                        sqlite.execSQL("UPDATE attachments SET fileUri = ? WHERE id = ?",
                            arrayOf("$newRoot/$relative", id))
                    }
                }
                // Older v2 backups may contain a live WAL sidecar. All reads and path
                // rewrites are complete; checkpoint now so no committed update is lost
                // when the staging WAL/SHM files are removed below.
                sqlite.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { cursor ->
                    require(cursor.moveToFirst() && cursor.getInt(0) == 0) {
                        "Не удалось объединить журнал WAL с базой резервной копии"
                    }
                }
            } finally {
                sqlite.close()
            }
            // A successful checkpoint makes sidecars unnecessary. Removing them avoids
            // replaying stale journal state when this database is installed on next launch.
            listOf(
                File(dbFile.absolutePath + "-wal"),
                File(dbFile.absolutePath + "-shm")
            ).forEach { sidecar ->
                if (sidecar.exists()) require(sidecar.delete()) {
                    "Не удалось очистить служебный файл резервной копии: ${sidecar.name}"
                }
            }

            // SQLite integrity checks do not verify Room's generated table/index schema.
            // Open a disposable Room copy before accepting the archive, so a schema mismatch
            // cannot replace the user's live database and fail only on the next app launch.
            val validationName = "devicekeeper_restore_validation.db"
            val validationFile = context.getDatabasePath(validationName)
            if (validationFile.exists()) require(context.deleteDatabase(validationName)) {
                "Не удалось очистить предыдущую временную проверку схемы"
            }
            try {
                val validationDb = Room.databaseBuilder(
                    context,
                    DeviceKeeperDatabase::class.java,
                    validationName
                ).createFromFile(dbFile).build()
                try {
                    validationDb.openHelper.writableDatabase
                } finally {
                    validationDb.close()
                }
            } finally {
                if (validationFile.exists()) require(context.deleteDatabase(validationName)) {
                    "Не удалось удалить временную копию проверки схемы"
                }
            }
            if (staged.exists()) require(staged.deleteRecursively()) {
                "Не удалось удалить предыдущую проверенную копию"
            }
            require(staging.renameTo(staged)) { "Не удалось подготовить восстановление" }
            hashes.size
        }.onFailure {
            File(context.filesDir, "restore_importing").deleteRecursively()
        }
    }

    /**
     * Queues a previously validated archive only after the user explicitly confirms restore.
     * Merely selecting or inspecting an archive must never replace live application data.
     */
    fun commitStagedRestore(context: Context): Result<Boolean> = runCatching {
        val staged = File(context.filesDir, "restore_staged")
        val pending = File(context.filesDir, "restore_pending")
        require(
            !File(context.filesDir, "restore_rollback").exists() &&
                !File(context.filesDir, "RESTORE_COMMITTED").exists() &&
                !File(context.filesDir, "RESTORE_ROLLED_BACK").exists()
        ) { "Сначала необходимо завершить восстановление предыдущей операции" }
        require(File(staged, "database/$DATABASE_NAME").isFile) {
            "Нет проверенной резервной копии для восстановления"
        }
        require(!File(pending, "RESTORE_PENDING").isFile) {
            "Восстановление уже ожидает запуска приложения"
        }
        if (pending.exists()) {
            require(pending.deleteRecursively()) { "Не удалось очистить предыдущую подготовку" }
        }
        require(staged.renameTo(pending)) { "Не удалось поставить восстановление в очередь" }
        try {
            writeSyncedFile(File(pending, "RESTORE_PENDING"), "DeviceKeeper restore v1")
        } catch (error: Throwable) {
            pending.renameTo(staged)
            throw error
        }
        true
    }

    private fun writeSyncedFile(file: File, content: String) {
        val temporary = File(file.parentFile, file.name + ".tmp")
        try {
            FileOutputStream(temporary).use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            require(temporary.renameTo(file)) { "Не удалось сохранить журнал восстановления" }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun recoverInterruptedRestore(context: Context): Boolean {
        val rollback = File(context.filesDir, "restore_rollback")
        val pending = File(context.filesDir, "restore_pending")
        val committed = File(context.filesDir, "RESTORE_COMMITTED")
        val rolledBack = File(context.filesDir, "RESTORE_ROLLED_BACK")
        if (committed.isFile && rolledBack.isFile) {
            throw IllegalStateException("Обнаружены противоречивые маркеры восстановления. Файлы сохранены для ручной проверки.")
        }
        if (committed.isFile) {
            require(committed.readText() == "DeviceKeeper restore committed") {
                "Повреждён маркер завершённого восстановления. Файлы сохранены."
            }
            if (rollback.exists()) require(rollback.deleteRecursively()) { "Не удалось очистить завершённый откат" }
            if (pending.exists()) require(pending.deleteRecursively()) { "Не удалось очистить очередь восстановления" }
            require(committed.delete()) { "Не удалось очистить маркер завершённого восстановления" }
            return true
        }
        if (rolledBack.isFile) {
            require(rolledBack.readText() == "DeviceKeeper restore rolled back") {
                "Повреждён маркер завершённого отката. Файлы сохранены."
            }
            if (rollback.exists()) require(rollback.deleteRecursively()) {
                "Не удалось очистить резервные файлы завершённого отката"
            }
            if (pending.exists()) require(pending.deleteRecursively()) {
                "Не удалось очистить очередь завершённого отката"
            }
            require(rolledBack.delete()) { "Не удалось очистить маркер завершённого отката" }
            return true
        }
        if (!rollback.exists()) return false
        val journal = File(rollback, "RESTORE_JOURNAL")
        if (!journal.isFile) {
            // The journal is atomically renamed before any live file is moved.
            val leftovers = rollback.list()?.toSet().orEmpty()
            require(leftovers.isEmpty() || leftovers == setOf("RESTORE_JOURNAL.tmp")) {
                "Найдены резервные файлы без журнала. Они сохранены для ручной проверки."
            }
            require(rollback.deleteRecursively()) { "Не удалось очистить незавершённый журнал" }
            return false
        }
        val journalLines = journal.readLines()
        val state = journalLines.mapNotNull { line ->
            val separator = line.indexOf('=')
            if (separator <= 0) null else line.substring(0, separator) to line.substring(separator + 1)
        }.toMap()
        require(state.size == journalLines.size && state.keys == setOf("version", "database", "wal", "shm", "photos")) {
            "Повреждён журнал восстановления. Исходные файлы сохранены."
        }
        require(state["version"] == "1" && listOf("database", "wal", "shm", "photos").all { state[it] == "true" || state[it] == "false" }) {
            "Некорректные данные журнала восстановления. Исходные файлы сохранены."
        }

        val database = context.getDatabasePath(DATABASE_NAME)
        val photos = File(context.filesDir, PHOTO_DIRECTORY)
        fun restoreFile(backup: File, live: File, existed: Boolean, label: String) {
            if (existed) {
                if (backup.exists()) {
                    if (live.exists()) require(live.delete()) { "Не удалось удалить частичный файл " + label }
                    require(backup.renameTo(live)) { "Не удалось вернуть исходный файл " + label }
                } else require(live.exists()) { "Не найдена исходная копия " + label }
            } else if (live.exists()) require(live.delete()) { "Не удалось удалить новый файл " + label }
        }
        restoreFile(File(rollback, DATABASE_NAME), database, state["database"] == "true", "базы")
        restoreFile(File(rollback, DATABASE_NAME + "-wal"), File(database.absolutePath + "-wal"), state["wal"] == "true", "WAL")
        restoreFile(File(rollback, DATABASE_NAME + "-shm"), File(database.absolutePath + "-shm"), state["shm"] == "true", "SHM")
        val oldPhotos = File(rollback, PHOTO_DIRECTORY)
        if (state["photos"] == "true") {
            if (oldPhotos.exists()) {
                if (photos.exists()) require(photos.deleteRecursively()) { "Не удалось удалить новые вложения" }
                require(oldPhotos.renameTo(photos)) { "Не удалось вернуть исходные вложения" }
            } else require(photos.exists()) { "Не найдены исходные вложения" }
        } else if (photos.exists()) require(photos.deleteRecursively()) { "Не удалось удалить новые вложения" }
        val pendingMarker = File(pending, "RESTORE_PENDING")
        if (pendingMarker.exists()) {
            require(pendingMarker.renameTo(File(pending, "RESTORE_FAILED"))) {
                "Не удалось снять очередь восстановления после аварийного отката"
            }
        }
        writeSyncedFile(rolledBack, "DeviceKeeper restore rolled back")
        require(rollback.deleteRecursively()) { "Не удалось завершить аварийный откат" }
        if (pending.exists()) {
            require(pending.deleteRecursively()) { "Не удалось очистить очередь неудачного восстановления" }
        }
        require(rolledBack.delete()) { "Не удалось очистить маркер завершённого отката" }
        return true
    }
    fun applyPendingRestore(context: Context): Result<Boolean> = synchronized(restoreLock) {
        runCatching {
        // Recovery means the previous attempt was rolled back (or a committed
        // restore was merely cleaned up). Never apply the same pending archive again
        // during this startup.
        if (recoverInterruptedRestore(context)) return@runCatching false
        val pending = File(context.filesDir, "restore_pending")
        if (!File(pending, "RESTORE_PENDING").isFile) return@runCatching false
        val database = context.getDatabasePath(DATABASE_NAME)
        val photos = File(context.filesDir, PHOTO_DIRECTORY)
        val rollback = File(context.filesDir, "restore_rollback")
        require(!rollback.exists()) {
            "Обнаружены сохранённые данные предыдущего неудачного восстановления. Они оставлены для защиты исходной базы."
        }
        rollback.mkdirs()
        val oldDb = File(rollback, DATABASE_NAME)
        val oldWal = File(rollback, DATABASE_NAME + "-wal")
        val oldShm = File(rollback, DATABASE_NAME + "-shm")
        val oldPhotos = File(rollback, PHOTO_DIRECTORY)
        writeSyncedFile(File(rollback, "RESTORE_JOURNAL"), listOf(
            "version=1",
            "database=" + database.exists(),
            "wal=" + File(database.absolutePath + "-wal").exists(),
            "shm=" + File(database.absolutePath + "-shm").exists(),
            "photos=" + photos.exists()
        ).joinToString("\n", postfix = "\n"))
        var movedWal = false
        var movedShm = false
        var movedDb = false
        var movedPhotos = false
        var installedDb = false
        var installedPhotos = false
        try {
            database.parentFile?.mkdirs()
            val liveWal = File(database.absolutePath + "-wal")
            val liveShm = File(database.absolutePath + "-shm")
            if (liveWal.exists()) {
                require(liveWal.renameTo(oldWal)) { "Не удалось сохранить журнал SQLite для отката" }
                movedWal = true
            }
            if (liveShm.exists()) {
                require(liveShm.renameTo(oldShm)) { "Не удалось сохранить служебный файл SQLite для отката" }
                movedShm = true
            }
            if (database.exists()) {
                require(database.renameTo(oldDb)) { "Не удалось сохранить текущую базу для отката" }
                movedDb = true
            }
            if (photos.exists()) {
                require(photos.renameTo(oldPhotos)) { "Не удалось сохранить вложения для отката" }
                movedPhotos = true
            }
            require(File(pending, "database/$DATABASE_NAME").renameTo(database)) { "Не удалось установить базу" }
            installedDb = true
            val stagedPhotos = File(pending, PHOTO_DIRECTORY)
            if (stagedPhotos.exists()) {
                require(stagedPhotos.renameTo(photos)) { "Не удалось установить вложения" }
                installedPhotos = true
            } else photos.mkdirs()
            val committed = File(context.filesDir, "RESTORE_COMMITTED")
            writeSyncedFile(committed, "DeviceKeeper restore committed")
            // Keep the durable commit marker until both cleanup steps are confirmed.
            // If cleanup is interrupted, the next launch must finish cleanup, never roll back
            // a database that has already crossed the commit point.
            require(rollback.deleteRecursively()) { "Не удалось удалить резервные копии после завершения восстановления" }
            require(pending.deleteRecursively()) { "Не удалось очистить очередь завершённого восстановления" }
            require(committed.delete()) { "Не удалось очистить маркер завершённого восстановления" }
            true
        } catch (error: Throwable) {
            // The durable commit marker is the point of no return. If cleanup fails after
            // it was written, keep the marker and finish cleanup on the next app launch;
            // never attempt to roll back a restore whose old files may already be deleted.
            val committedMarker = File(context.filesDir, "RESTORE_COMMITTED")
            if (committedMarker.exists()) {
                require(committedMarker.isFile &&
                    committedMarker.readText() == "DeviceKeeper restore committed"
                ) { "Маркер завершённого восстановления повреждён. Исходные файлы сохранены." }
                true
            } else {
                if (installedDb) database.delete()
                if (installedPhotos || (movedPhotos && photos.exists())) photos.deleteRecursively()
                var rollbackComplete = true
                if (movedDb) rollbackComplete = oldDb.renameTo(database) && rollbackComplete
                if (movedWal) rollbackComplete = oldWal.renameTo(File(database.absolutePath + "-wal")) && rollbackComplete
                if (movedShm) rollbackComplete = oldShm.renameTo(File(database.absolutePath + "-shm")) && rollbackComplete
                if (movedPhotos) rollbackComplete = oldPhotos.renameTo(photos) && rollbackComplete
                if (rollbackComplete) {
                    // Persist that the old live state is fully restored before deleting
                    // rollback copies. A crash during cleanup must never replay a partial rollback.
                    val rolledBack = File(context.filesDir, "RESTORE_ROLLED_BACK")
                    writeSyncedFile(rolledBack, "DeviceKeeper restore rolled back")
                    require(rollback.deleteRecursively()) { "Не удалось очистить резервные файлы после отката" }
                    require(pending.deleteRecursively()) { "Не удалось очистить очередь после отката" }
                    require(rolledBack.delete()) { "Не удалось очистить маркер завершённого отката" }
                } else {
                    File(pending, "RESTORE_PENDING").renameTo(File(pending, "RESTORE_FAILED"))
                }
                throw IllegalStateException(
                    if (rollbackComplete) "Восстановление отменено. Исходные данные возвращены."
                    else "Ошибка отката. Резервные копии исходных файлов сохранены во внутреннем хранилище приложения.",
                    error
                )
            }
        }
        }
    }

    private fun ByteArray.toHexString(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }
}
