package com.andarer.devicekeeper.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.URI
import java.util.UUID

internal fun resolveManagedMediaFile(filesDir: File, path: String): File? {
    if (path.isBlank()) return null
    return runCatching {
        val root = File(filesDir, "device_photos").canonicalFile
        val candidate = when {
            path.startsWith("file://") -> File(runCatching { URI(path).path }.getOrNull() ?: return null)
            path.startsWith("device_photos/") -> File(filesDir, path)
            else -> File(path)
        }
        if (!candidate.isAbsolute) return null
        val canonical = candidate.canonicalFile
        if (canonical == root || !canonical.path.startsWith(root.path + File.separator)) null
        else canonical
    }.getOrNull()
}

object PhotoStorage {
    private const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L

    suspend fun import(context: Context, source: Uri): String = withContext(Dispatchers.IO) {
        BackupCoordinator.mutex.withLock {
            val directory = File(context.filesDir, "device_photos")
            require(directory.isDirectory || directory.mkdirs()) { "Не удалось создать каталог вложений" }
            val target = File(directory, UUID.randomUUID().toString() + ".img")
            try {
                val input = requireNotNull(context.contentResolver.openInputStream(source)) {
                    "Не удалось прочитать выбранный файл"
                }
                input.use { stream ->
                    target.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var total = 0L
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_IMPORT_BYTES) {
                                "Файл слишком большой. Максимальный размер вложения — 100 МБ"
                            }
                            output.write(buffer, 0, count)
                        }
                        require(total > 0L) { "Выбранный файл пуст" }
                    }
                }
                target.absolutePath
            } catch (error: Exception) {
                target.delete()
                throw error
            }
        }
    }

    fun resolve(context: Context, path: String): Any? {
        if (path.isBlank()) return null
        val uri = Uri.parse(path)
        // Content/resource URIs retain their normal Android resolver behavior.
        // Absolute filesystem paths are accepted only inside app-managed media storage.
        if (uri.scheme != null && uri.scheme != "file") return uri
        val localPath = if (uri.scheme == "file") uri.path ?: return null else path
        return resolveManagedMediaFile(context.filesDir, localPath)?.takeIf { it.isFile }
    }

    suspend fun delete(context: Context, path: String) = withContext(Dispatchers.IO) {
        BackupCoordinator.mutex.withLock {
            resolveManagedMediaFile(context.filesDir, path)?.delete()
        }
    }
}
