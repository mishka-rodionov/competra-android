package com.competra.diary.data.azimuth

import android.content.Context
import com.competra.domain.models.diary.azimuth.TrainingCourse
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Растр карты тренировочной дистанции в файлах приложения (спека, раздел 9.3): в лесу интернета может
 * не быть, а кэш Coil система вправе очистить. Файл называется по хешу адреса — несколько дистанций
 * с одной картой (с одного соревнования) делят один файл.
 */
class AzimuthMapStorage(
    private val context: Context,
    private val courseRepository: TrainingCourseLocalRepository
) {

    private val directory: File get() = File(context.filesDir, DIRECTORY).also { it.mkdirs() }

    /** Сохранён ли растр карты дистанции на телефоне. */
    fun isStored(course: TrainingCourse): Boolean = course.mapFilePath?.let { File(it).exists() } == true

    /**
     * Скачивает растр карты [course], если его ещё нет, и запоминает путь в дистанции.
     *
     * @return путь к файлу или `null` — у дистанции нет карты или скачать не удалось (нет сети).
     */
    suspend fun ensureStored(course: TrainingCourse): String? = withContext(Dispatchers.IO) {
        val url = course.map?.url ?: return@withContext null
        if (isStored(course)) return@withContext course.mapFilePath
        val target = File(directory, fileName(url))
        if (!target.exists()) {
            val downloaded = runCatching { download(url, target) }.getOrDefault(false)
            if (!downloaded) return@withContext null
        }
        courseRepository.setMapFilePath(course.id, target.absolutePath)
        target.absolutePath
    }

    private fun download(url: String, target: File): Boolean {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        try {
            if (connection.responseCode !in 200..299) return false
            val temp = File(target.parentFile, "${target.name}.part")
            connection.inputStream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            return temp.renameTo(target)
        } finally {
            connection.disconnect()
        }
    }

    private fun fileName(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return digest.take(16).joinToString("") { "%02x".format(it) } + ".img"
    }

    private companion object {
        const val DIRECTORY = "azimuth_maps"
        const val TIMEOUT_MS = 20_000
    }
}
