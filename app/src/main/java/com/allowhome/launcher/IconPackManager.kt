package com.allowhome.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject

object IconPackManager {
    private const val PACK_ONE_AUTHORITY = "com.allowhome.extensionpack.icons"
    private const val PACK_TWO_AUTHORITY = "com.allowhome.managerpack.extensions"
    private const val PREFS = "allow_home_icon_pack"
    private const val MANIFEST_KEY = "manifest_json"
    private const val AUTHORITY_KEY = "provider_authority"
    private data class Entry(val file: String, val x: Int = 0, val y: Int = 0, val width: Int = 0, val height: Int = 0)
    @Volatile private var entries: Map<String, Entry> = emptyMap()
    @Volatile private var activeAuthority: String = PACK_ONE_AUTHORITY
    @Volatile private var packName = ""
    @Volatile var revision: Int = 0
        private set

    fun connect(context: Context): String = connectFrom(context, PACK_ONE_AUTHORITY)
    fun connectManager(context: Context): String = connectFrom(context, PACK_TWO_AUTHORITY)

    private fun connectFrom(context: Context, authority: String): String {
        val uri = Uri.parse("content://$authority/manifest")
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("The extension provider did not return a manifest.")
        applyManifest(raw, authority)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(MANIFEST_KEY, raw).putString(AUTHORITY_KEY, authority).apply()
        return "$packName · ${entries.size} custom app icon(s)"
    }

    fun restore(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(MANIFEST_KEY, null) ?: return null
        val authority = prefs.getString(AUTHORITY_KEY, PACK_ONE_AUTHORITY) ?: PACK_ONE_AUTHORITY
        return runCatching {
            applyManifest(raw, authority)
            if (context.packageManager.resolveContentProvider(authority, 0) != null)
                "$packName · ${entries.size} custom app icon(s)"
            else "$packName saved · install its Extension Pack app to use its icons"
        }.getOrNull()
    }

    @Synchronized private fun applyManifest(raw: String, authority: String) {
        val root = JSONObject(raw)
        packName = root.optString("name", "Icon Pack").ifBlank { "Icon Pack" }
        val icons = root.optJSONObject("icons") ?: JSONObject()
        val next = LinkedHashMap<String, Entry>()
        val keys = icons.keys()
        while (keys.hasNext()) {
            val packageName = keys.next()
            val entry = when (val value = icons.opt(packageName)) {
                is String -> Entry(value)
                is JSONObject -> Entry(value.optString("file", "icons.png"), value.optInt("x", 0),
                    value.optInt("y", 0), value.optInt("width", 0), value.optInt("height", 0))
                else -> null
            } ?: continue
            if (packageName.isBlank() || !entry.file.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) continue
            if (entry.x < 0 || entry.y < 0 || entry.width < 0 || entry.height < 0) continue
            next[packageName] = entry
        }
        entries = next
        activeAuthority = authority
        revision++
    }

    fun loadIcon(context: Context, packageName: String): Bitmap? {
        val entry = entries[packageName] ?: return null
        return runCatching {
            val uri = Uri.parse("content://$activeAuthority/assets/${Uri.encode(entry.file)}")
            val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
            if (entry.width > 0 && entry.height > 0) {
                if (entry.x + entry.width > bitmap.width || entry.y + entry.height > bitmap.height) return null
                Bitmap.createBitmap(bitmap, entry.x, entry.y, entry.width, entry.height)
            } else bitmap
        }.getOrNull()
    }
}
