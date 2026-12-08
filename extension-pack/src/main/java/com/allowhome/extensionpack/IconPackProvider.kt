package com.allowhome.extensionpack
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.FileNotFoundException
class IconPackProvider:ContentProvider() {
 override fun onCreate()=true
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor?=null
 override fun getType(uri:Uri)=if(uri.lastPathSegment=="manifest") "application/json" else "image/png"
 override fun insert(uri:Uri,values:ContentValues?):Uri?=null
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
 override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
  if(mode!="r") throw FileNotFoundException("Read-only provider")
  val name=if(uri.lastPathSegment=="manifest") "pack.json" else "icons.png"
  val temp=java.io.File(context!!.cacheDir,name)
  context!!.assets.open(name).use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
  return ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY)
 }
}
