package com.lithiofactor.launcher

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.json.JSONObject

object IconPackManager {
    private const val PREFS = "icon_pack"
    private const val PACKAGE = "package"
    private const val MAPPINGS = "mappings"

    fun importFromXml(context: Context, uri: Uri, iconPackPackage: String): Boolean {
        if (iconPackPackage.isBlank()) return false
        return runCatching {
            val pm = context.packageManager
            val packInfo = pm.getApplicationInfo(iconPackPackage, 0)
            val parser = Xml.newPullParser()
            context.contentResolver.openInputStream(uri)?.use { input ->
                parser.setInput(input, "UTF-8")
                val mapped = JSONObject()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val component = parser.getAttributeValue(null, "component").orEmpty()
                        val drawable = parser.getAttributeValue(null, "drawable").orEmpty()
                        val targetPackage = component.substringAfter("{", "")
                            .substringBefore("/", "")
                        if (targetPackage.isNotBlank() && drawable.isNotBlank()) {
                            mapped.put(targetPackage, drawable)
                        }
                    }
                    event = parser.next()
                }
                if (mapped.length() == 0) return@runCatching false
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(PACKAGE, packInfo.packageName)
                    .putString(MAPPINGS, mapped.toString())
                    .apply()
                true
            } ?: false
        }.getOrDefault(false)
    }

    fun loadIcon(context: Context, targetPackage: String): Drawable? {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val packPackage = prefs.getString(PACKAGE, null) ?: return null
            val drawableName = JSONObject(prefs.getString(MAPPINGS, "{}").orEmpty())
                .optString(targetPackage).takeIf { it.isNotBlank() } ?: return null
            val packContext = context.createPackageContext(packPackage, Context.CONTEXT_IGNORE_SECURITY)
            val resources = packContext.resources
            val id = resources.getIdentifier(drawableName, "drawable", packPackage)
                .takeIf { it != 0 }
                ?: resources.getIdentifier(drawableName, "mipmap", packPackage)
            if (id == 0) null else packContext.getDrawable(id)
        }.getOrNull()
    }
}
