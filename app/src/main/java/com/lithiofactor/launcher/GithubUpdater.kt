package com.lithiofactor.launcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import okhttp3.Request
import org.json.JSONObject
data class Release(val tag:String,val page:String,val apk:String)
object GithubUpdater {
    private const val API="https://api.github.com/repos/Zakii360/LithioFactor/releases/latest"
    fun latest():Release? = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build().newCall(Request.Builder().url(API).header("Accept","application/vnd.github+json").build()).execute().use { r ->
        if(!r.isSuccessful) return null
        val j=JSONObject(r.body?.string().orEmpty()); val assets=j.getJSONArray("assets")
        val apk=(0 until assets.length()).map{assets.getJSONObject(it)}.firstOrNull{it.getString("name").endsWith(".apk",true)}?.getString("browser_download_url")
        apk?.let{Release(j.optString("tag_name"),j.optString("html_url"),it)}
    }
}
