package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class PtzDirection(val commandQuery: String) {
    UP("up"),
    DOWN("down"),
    LEFT("left"),
    RIGHT("right"),
    ZOOM_IN("zoomin"),
    ZOOM_OUT("zoomout"),
    HOME("home")
}

class PtzController {
    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    suspend fun sendCommand(baseEndpoint: String, direction: PtzDirection): Boolean =
        withContext(Dispatchers.IO) {
            val trimmed = baseEndpoint.trim()
            if (trimmed.isEmpty()) return@withContext false
            val separator = if (trimmed.contains("?")) "&" else "?"
            val url = "$trimmed${separator}cmd=${direction.commandQuery}"
            return@withContext try {
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }
}
