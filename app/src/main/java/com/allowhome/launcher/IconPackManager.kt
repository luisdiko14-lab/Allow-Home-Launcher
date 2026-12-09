package com.allowhome.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject

object IconPackManager {
    private const val AUTHORITY = "com.allowhome.extensionpack.icons"
    private const val BASE_URI = "content://$AUTHORITY"
    private const val PREFS = "allow_home_icon_pack"
    private const val MANIFEST_KEY = "manifest_json"
    private data class Entry(val file: String, val x: Int = 0, val y: Int = 0, val width: Int = 0, val height: Int = 0)
    @Volatile private var entries: Map<String, Entry> = emptyMap()
    @Volatile private var packName = ""
    @Volatile var revision: Int = 0
        private set

    fun connect(context: Context): String {
        val uri = Uri.parse("$BASE_URI/manifest")
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("The extension provider did not return pack.json.")
        applyManifest(raw)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(MANIFEST_KEY, raw).apply()
        return "$packName · ${entries.size} custom app icon(s)"
    }
    fun restore(context: Context): String? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MANIFEST_KEY, null) ?: return null
        return runCatching {
            applyManifest(raw)
            if (context.packageManager.resolveContentProvider(AUTHORITY, 0) != null)
                "$packName · ${entries.size} custom app icon(s)"
            else "$packName saved · install the Extension Pack to use its icons"
        }.getOrNull()
    }
    @Synchronized private fun applyManifest(raw: String) {
        val root = JSONObject(raw)
        packName = root.optString("name", "Icon Pack").ifBlank { "Icon Pack" }
        val icons = root.optJSONObject("icons") ?: JSONObject()
        val next = LinkedHashMap<String, Entry>()
        val keys = icons.keys()
        while (keys.hasNext()) {
            val packageName = keys.next()
            val entry = when (val value = icons.opt(packageName)) {
                is String -> Entry(value)
                is JSONObject -> Entry(value.optString("file", "icons.png"), value.optInt("x",0),
                    value.optInt("y",0), value.optInt("width",0), value.optInt("height",0))
                else -> null
            } ?: continue
            if (packageName.isBlank() || !entry.file.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) continue
            if (entry.x < 0 || entry.y < 0 || entry.width < 0 || entry.height < 0) continue
            next[packageName] = entry
        }
        entries = next
        revision++
    }
    fun loadIcon(context: Context, packageName: String): Bitmap? {
        val entry = entries[packageName] ?: return null
        return runCatching {
            val uri = Uri.parse("$BASE_URI/assets/${Uri.encode(entry.file)}")
            val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
            if (entry.width > 0 && entry.height > 0) {
                if (entry.x + entry.width > bitmap.width || entry.y + entry.height > bitmap.height) return null
                Bitmap.createBitmap(bitmap, entry.x, entry.y, entry.width, entry.height)
            } else bitmap
        }.getOrNull()
    }
}
