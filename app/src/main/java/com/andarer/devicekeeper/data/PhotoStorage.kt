package com.andarer.devicekeeper.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID

internal fun resolveManagedMediaFile(filesDir: File, path: String): File? {
    if (path.isBlank()) return null
    return runCatching {
        val root = File(filesDir, "device_photos").canonicalFile
        val candidate = File(path)
        if (!candidate.isAbsolute) return null
        val canonical = candidate.canonicalFile
        if (canonical == root || !canonical.path.startsWith(root.path + File.separator)) null
        else canonical
    }.getOrNull()
}

object PhotoStorage {
    suspend fun import(context: Context, source: Uri): String = withContext(Dispatchers.IO) {
        BackupCoordinator.mutex.withLock {
            val directory = File(context.filesDir, "device_photos").apply { mkdirs() }
            val target = File(directory, UUID.randomUUID().toString() + ".img")
            try {
                val input = requireNotNull(context.contentResolver.openInputStream(source)) {
                    "Не удалось прочитать выбранный файл"
                }
                input.use { stream -> target.outputStream().use { output -> stream.copyTo(output) } }
                target.absolutePath
            } catch (error: Exception) {
                target.delete()
                throw error
            }
        }
    }

    fun resolve(path: String): Any? {
        if (path.isBlank()) return null
        val file = File(path)
        return if (file.isAbsolute && file.exists()) file else Uri.parse(path)
    }

    suspend fun delete(context: Context, path: String) = withContext(Dispatchers.IO) {
        BackupCoordinator.mutex.withLock {
            resolveManagedMediaFile(context.filesDir, path)?.delete()
        }
    }
}
