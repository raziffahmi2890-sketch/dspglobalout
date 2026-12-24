package com.rafaaudio.dspglobalout.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseNotes(
    val tagName: String,
    val title: String,
    val body: String,
    val url: String
)

class ReleaseNotesRepository {
    suspend fun fetchLatestRelease(): ReleaseNotes? = withContext(Dispatchers.IO) {
        val connection = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "DSPGlobalOut-Android")
        }

        try {
            when (val responseCode = connection.responseCode) {
                HttpURLConnection.HTTP_NOT_FOUND -> return@withContext null
                in 200..299 -> Unit
                else -> throw IOException("GitHub returned HTTP $responseCode")
            }

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val release = JSONObject(response)
            ReleaseNotes(
                tagName = release.getString("tag_name"),
                title = release.optString("name").ifBlank { release.getString("tag_name") },
                body = release.optString("body"),
                url = release.getString("html_url")
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val RELEASES_URL =
            "https://api.github.com/repos/raziffahmi2890-sketch/dspglobalout/releases/latest"
    }
}
