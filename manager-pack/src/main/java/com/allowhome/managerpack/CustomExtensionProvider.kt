package com.allowhome.managerpack

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

class CustomExtensionProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String = if (uri.pathSegments.firstOrNull() == "manifest") "application/json" else "application/octet-stream"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Extension packages are read-only.")
        val app = context ?: throw FileNotFoundException("Provider context is unavailable.")
        val root = File(app.filesDir, "extensions/current").canonicalFile
        val requested = when {
            uri.pathSegments.size == 1 && uri.pathSegments[0] == "manifest" -> File(root, "manifest.json")
            uri.pathSegments.size == 2 && uri.pathSegments[0] == "assets" -> {
                val name = uri.pathSegments[1]
                if (!name.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) throw FileNotFoundException("Invalid asset name.")
                File(File(root, "assets"), name)
            }
            else -> throw FileNotFoundException("Unknown extension resource.")
        }.canonicalFile
        if (!requested.path.startsWith(root.path + File.separator) || !requested.isFile) throw FileNotFoundException("Extension resource not found.")
        return ParcelFileDescriptor.open(requested, ParcelFileDescriptor.MODE_READ_ONLY)
    }
}
