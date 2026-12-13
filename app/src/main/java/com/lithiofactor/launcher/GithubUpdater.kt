package com.lithiofactor.launcher

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Release(
    val tag: String,
    val page: String,
    val apk: String
)

object GithubUpdater {
    private const val API = "https://api.github.com/repos/Zakii360/LithioFactor/releases/latest"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun latest(): Release? {
        val request = Request.Builder()
            .url(API)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "LithioFactor-Android")
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val message = response.body?.string().orEmpty()
                    .take(240)
                    .ifBlank { response.message }
                throw IOException("GitHub release lookup failed (" + response.code + "): " + message)
            }

            val json = JSONObject(response.body?.string().orEmpty())
            val assets = json.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { asset ->
                    asset.optString("name").endsWith(".apk", ignoreCase = true) &&
                        asset.optLong("size", 0L) > 0L
                }
                ?.optString("browser_download_url")
                ?.takeIf { url ->
                    runCatching {
                        Uri.parse(url).let { it.scheme == "https" && it.host == "github.com" }
                    }.getOrDefault(false)
                }
                ?: return null

            Release(
                tag = json.optString("tag_name", "Latest"),
                page = json.optString(
                    "html_url",
                    "https://github.com/Zakii360/LithioFactor/releases"
                ),
                apk = apk
            )
        }
    }

    fun download(context: Context, url: String): Long {
        val uri = Uri.parse(url)
        require(uri.scheme == "https" && uri.host == "github.com") {
            "Only official GitHub HTTPS release assets are supported."
        }

        val request = DownloadManager.Request(uri)
            .setTitle("LithioFactor update")
            .setDescription("Downloading the latest LithioFactor APK")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                "lithiofactor-update-" + System.currentTimeMillis() + ".apk"
            )

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return manager.enqueue(request)
    }

    fun installDownloaded(context: Context, downloadId: Long): String {
        if (downloadId < 0) return "No update download is recorded."

        if (android.os.Build.VERSION.SDK_INT >= 26 &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.packageName)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return "Allow LithioFactor to install unknown apps, then tap Install again."
        }

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadedUri = manager.getUriForDownloadedFile(downloadId)
        if (downloadedUri == null) {
            val query = DownloadManager.Query().setFilterById(downloadId)
            manager.query(query)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    if (status == DownloadManager.STATUS_FAILED) {
                        return "The APK download failed (reason " + reason + "). Download it again."
                    }
                    if (status == DownloadManager.STATUS_PAUSED) {
                        return "The APK download is paused. Check your connection and try again."
                    }
                }
            }
            return "The APK is not downloaded yet. Wait for the download notification, then try again."
        }

        return runCatching {
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(downloadedUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(install)
            "Opening Android's package installer."
        }.getOrElse {
            "Could not open Android's package installer: " + it.message
        }
    }
}
