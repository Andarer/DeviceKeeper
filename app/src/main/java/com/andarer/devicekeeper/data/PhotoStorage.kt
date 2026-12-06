package com.andarer.devicekeeper.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object PhotoStorage {
    suspend fun import(context: Context, source: Uri): String = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "device_photos").apply { mkdirs() }
        val target = File(directory, UUID.randomUUID().toString() + ".img")
        try {
            val input = requireNotNull(context.contentResolver.openInputStream(source)) { "Не удалось прочитать выбранный файл" }
            input.use { stream -> target.outputStream().use { output -> stream.copyTo(output) } }
            target.absolutePath
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    fun resolve(path: String): Any? {
        if (path.isBlank()) return null
        val file = File(path)
        return if (file.isAbsolute && file.exists()) file else Uri.parse(path)
    }

    fun delete(path: String) {
        if (path.isNotBlank()) File(path).takeIf { it.isAbsolute }?.delete()
    }
}
