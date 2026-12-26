package com.example.game.update

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String) : UpdateCheckState
    data class UpdateAvailable(
        val latestVersion: String,
        val currentVersion: String,
        val downloadUrl: String,
        val releasePageUrl: String,
        val notes: String,
    ) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

/**
 * Queries GitHub Releases API for Zona Cero without requiring extra dependencies or API keys.
 * Strictly validates that opened URLs point to official GitHub HTTPS domains.
 */
object GitHubUpdateChecker {

    private const val REPO_LATEST_URL =
        "https://api.github.com/repos/chinopuentearredondo-commits/Zona-cero/releases/latest"
    const val REPO_RELEASES_PAGE =
        "https://github.com/chinopuentearredondo-commits/Zona-cero/releases"

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(): UpdateCheckState = withContext(Dispatchers.IO) {
        val current = BuildConfig.VERSION_NAME
        runCatching {
            val req = Request.Builder()
                .url(REPO_LATEST_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ZonaCero-Android/$current")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext if (resp.code == 404) {
                        UpdateCheckState.UpToDate(current)
                    } else {
                        UpdateCheckState.Error("No se pudo revisar (${resp.code}). Intenta luego.")
                    }
                }
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw)
                val tag = json.optString("tag_name", "").trim()
                val cleanRemote = tag.removePrefix("v").removePrefix("V").trim()
                if (cleanRemote.isEmpty()) {
                    return@withContext UpdateCheckState.UpToDate(current)
                }

                val htmlUrl = safeGitHubUrl(json.optString("html_url", REPO_RELEASES_PAGE))
                    ?: REPO_RELEASES_PAGE
                val body = json.optString("body", "").take(180).trim()

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = safeGitHubUrl(a.optString("browser_download_url", ""))
                            if (apkUrl != null) break
                        }
                    }
                }

                if (isNewerVersion(cleanRemote, current)) {
                    UpdateCheckState.UpdateAvailable(
                        latestVersion = tag.ifBlank { "v$cleanRemote" },
                        currentVersion = current,
                        downloadUrl = apkUrl ?: htmlUrl,
                        releasePageUrl = htmlUrl,
                        notes = body.ifBlank { "Nueva versión lista para descargar e instalar encima sin perder partidas." },
                    )
                } else {
                    UpdateCheckState.UpToDate(current)
                }
            }
        }.getOrElse {
            UpdateCheckState.Error("Sin conexión para revisar actualizaciones.")
        }
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val lParts = local.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    fun safeGitHubUrl(raw: String): String? {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("https://github.com/") ||
            trimmed.startsWith("https://objects.githubusercontent.com/")
        ) trimmed else null
    }
}
