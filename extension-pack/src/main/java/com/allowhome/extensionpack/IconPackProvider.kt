package com.allowhome.extensionpack

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

class IconPackProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String = if (assetName(uri) == "pack.json") "application/json" else "image/png"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Icon packs are read-only.")
        val asset = assetName(uri)
        val appContext = context ?: throw FileNotFoundException("Provider context is unavailable.")
        val cache = File(appContext.cacheDir, "allow_home_icon_pack").apply { mkdirs() }
        val target = File(cache, asset)
        appContext.assets.open(asset).use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    private fun assetName(uri: Uri): String {
        val p = uri.pathSegments
        val name = when {
            p.size == 1 && p[0] == "manifest" -> "pack.json"
            p.size == 1 && p[0] == "pack" -> "icons.png"
            p.size == 1 && p[0] == "icons.png" -> "icons.png"
            p.size == 2 && p[0] == "assets" -> p[1]
            else -> throw FileNotFoundException("Unknown icon-pack resource.")
        }
        if (!name.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) throw FileNotFoundException("Invalid asset name.")
        return name
    }
}
