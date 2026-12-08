package com.allowhome.launcher

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

data class Launchable(val label:String,val component:ComponentName)
enum class Page { HOME, APPS, SETTINGS, EXTENSIONS, WIDGETS }

class MainActivity:ComponentActivity() {
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); setContent { LauncherUI() } }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun LauncherUI() {
 val c= LocalContext.current
 var page by remember { mutableStateOf(Page.HOME) }
 var search by remember { mutableStateOf("") }
 var extension by remember { mutableStateOf("Not connected") }
 val apps= remember { mutableStateListOf<Launchable>() }
 fun loadApps() {
  val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
  val list=c.packageManager.queryIntentActivities(intent,PackageManager.MATCH_ALL)
  apps.clear()
  list.mapNotNull { it.activityInfo?.let { a -> Launchable(it.loadLabel(c.packageManager).toString(),ComponentName(a.packageName,a.name)) } }
   .distinctBy { it.component.packageName }.sortedBy { it.label.lowercase() }.forEach { apps.add(it) }
 }
 LaunchedEffect(Unit) { loadApps() }
 val permissions= rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
 val bg=Brush.linearGradient(listOf(Color(0xFF0D1422),Color(0xFF253650),Color(0xFF111827)))
 MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFB8D9FF),secondary=Color(0xFFC4B5FD),surface=Color(0xFF263449),background=Color(0xFF101827))) {
  Column(Modifier.fillMaxSize().background(bg).padding(18.dp)
   .pointerInput(page) { detectVerticalDragGestures(onVerticalDrag={_,d->if(d < -12 && page==Page.HOME) page=Page.APPS; if(d>18 && page==Page.APPS) page=Page.HOME}) }
   .pointerInput(page) { detectTransformGestures { _,pan,zoom,_ -> if(zoom<.94f && page==Page.HOME) page=Page.SETTINGS; if(pan.x < -70 && page==Page.HOME) page=Page.WIDGETS; if(pan.x>70 && page==Page.HOME) page=Page.EXTENSIONS } }
   .pointerInput(page) { detectTapGestures(onDoubleTap={ if(page==Page.HOME) Toast.makeText(c,"Double-tap gesture",Toast.LENGTH_SHORT).show() }) },
   verticalArrangement=Arrangement.spacedBy(15.dp)) {
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
    Column { Text("ALLOW HOME",color=Color(0xFFB8D9FF),fontSize=12.sp,letterSpacing=3.sp,fontWeight=FontWeight.Bold); Text(when(page){Page.HOME->"Your space";Page.APPS->"All apps";Page.SETTINGS->"Settings";Page.EXTENSIONS->"Extensions";Page.WIDGETS->"Widgets"},color=Color.White,fontSize=30.sp,fontWeight=FontWeight.Bold) }
    IconButton(onClick={page=Page.SETTINGS}) { Icon(Icons.Default.Tune,null,tint=Color.White) }
   }
   when(page) {
    Page.HOME -> {
     Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
      GlassCard(Modifier.weight(1f)){Text("WELCOME BACK",color=Color.White.copy(alpha=.65f),fontSize=10.sp);Text("Allow Home",color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold)}
      GlassCard(Modifier.weight(1f)){Text("YOUR STYLE",color=Color.White.copy(alpha=.65f),fontSize=10.sp);Text("Liquid Glass",color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold)}
     }
     OutlinedTextField(search,{search=it;if(it.isNotEmpty())page=Page.APPS},Modifier.fillMaxWidth(),placeholder={Text("Search apps")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true,shape=RoundedCornerShape(24.dp))
     Text("FAVORITES",color=Color.White.copy(alpha=.65f),fontSize=11.sp,letterSpacing=2.sp)
     LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
      items(apps.take(12),key={it.component.packageName}) { app -> AppRow(app){ runCatching { c.startActivity(Intent().setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }
     }
    }
    Page.APPS -> {
     OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),placeholder={Text("Find an app")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true)
     LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
      items(apps.filter{it.label.contains(search,true)},key={it.component.packageName}) { app -> AppRow(app){runCatching{c.startActivity(Intent().setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}} }
     }
     Text("${apps.size} launchable apps",color=Color.White.copy(alpha=.55f))
    }
    Page.SETTINGS -> {
     LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp)) {
      item { ActionCard("Set as default Home","Use Android's official Home role prompt","Choose") {
       val rm=c.getSystemService(RoleManager::class.java)
       if(rm!=null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) c.startActivity(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)) else c.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
      } }
      item { ActionCard("Runtime permissions","Notifications, contacts, calendar and location","Grant") { permissions.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS,Manifest.permission.READ_CONTACTS,Manifest.permission.READ_CALENDAR,Manifest.permission.ACCESS_COARSE_LOCATION)) } }
      item { ActionCard("Usage access","Special app access: screen-time / usage","Open settings") { c.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
      item { ActionCard("Notification listener","Special access for notification previews","Open settings") { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
      item { ActionCard("Wallpaper","Open Android wallpaper picker","Choose") { c.startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) } }
      item { ActionCard("Backup","Export basic launcher settings","Export") {
       val share=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"Allow Home settings backup\nconnectedExtension=$extension")
       c.startActivity(Intent.createChooser(share,"Export backup"))
      } }
      item { ActionCard("Gesture controls","Swipe up: apps · swipe down: home · pinch: settings · left/right: panels · double tap: shortcut","View") { Toast.makeText(c,"Gesture guide shown",Toast.LENGTH_SHORT).show() } }
     }
    }
    Page.EXTENSIONS -> {
     GlassCard(Modifier.fillMaxWidth()){Text("EXTENSION STUDIO",color=Color(0xFFB8D9FF),fontSize=11.sp);Text("Install. Import. Personalize.",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold);Text("Extension packs are separate APK apps.",color=Color.White.copy(alpha=.7f))}
     ActionCard("Allow Home Extension Pack","Companion app with your repository's icons.png","Import") {
      val uri=Uri.parse("content://com.allowhome.extensionpack.icons/pack")
      runCatching { c.contentResolver.openInputStream(uri)?.use { val n=it.readBytes().size; extension="Starter Pack · $n bytes"; Toast.makeText(c,"Extension connected",Toast.LENGTH_SHORT).show() } ?: Toast.makeText(c,"Install Extension Pack APK first",Toast.LENGTH_LONG).show() }
       .onFailure { Toast.makeText(c,"Install Allow Home Extension Pack first",Toast.LENGTH_LONG).show() }
     }
     Text("Status: $extension",color=Color.White.copy(alpha=.7f))
     ActionCard("Browse icon packs","Open the repository's extension assets","Browse") { c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/luisdiko14-lab/Allow-Home-Launcher/tree/main/extension-pack/src/main/assets"))) }
    }
    Page.WIDGETS -> {
     GlassCard(Modifier.fillMaxWidth()){Text("WIDGET SPACE",color=Color(0xFFB8D9FF),fontSize=11.sp);Text("Your glanceable home",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold);Text("Widget pinning and hosting require Android widget-host integration and system approval.",color=Color.White.copy(alpha=.7f))}
     ActionCard("Open widget picker","Choose widgets provided by installed apps","Open") { c.startActivity(Intent("android.appwidget.action.APPWIDGET_PICK")) }
    }
   }
   Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(Color.White.copy(alpha=.12f)).border(1.dp,Color.White.copy(alpha=.17f),RoundedCornerShape(25.dp)).padding(9.dp),horizontalArrangement=Arrangement.SpaceAround) {
    DockItem("Home",Icons.Default.Home){page=Page.HOME}
    DockItem("Apps",Icons.Default.Apps){page=Page.APPS}
    DockItem("Widgets",Icons.Default.Widgets){page=Page.WIDGETS}
    DockItem("Packs",Icons.Default.Extension){page=Page.EXTENSIONS}
    DockItem("Settings",Icons.Default.Settings){page=Page.SETTINGS}
   }
  }
 }
}
@Composable fun GlassCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
 Column(modifier.clip(RoundedCornerShape(25.dp)).background(Brush.linearGradient(listOf(Color.White.copy(alpha=.17f),Color.White.copy(alpha=.06f)))).border(1.dp,Color.White.copy(alpha=.19f),RoundedCornerShape(25.dp)).padding(17.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content)
}
@Composable fun AppRow(app:Launchable,onClick:()->Unit) {
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color.White.copy(alpha=.08f)).clickable(onClick=onClick).padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
  Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Color(0xFF658FC9),Color(0xFF967BC7)))),contentAlignment=Alignment.Center){Text(app.label.take(1).uppercase(),color=Color.White,fontWeight=FontWeight.Bold,fontSize=19.sp)}
  Spacer(Modifier.width(13.dp));Text(app.label,color=Color.White,modifier=Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null,tint=Color.White.copy(alpha=.55f))
 }
}
@Composable fun ActionCard(title:String,detail:String,button:String,action:()->Unit) {
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha=.09f)).border(1.dp,Color.White.copy(alpha=.13f),RoundedCornerShape(18.dp)).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
  Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(title,color=Color.White,fontWeight=FontWeight.SemiBold);Text(detail,color=Color.White.copy(alpha=.62f),fontSize=12.sp)}
  TextButton(onClick=action){Text(button)}
 }
}
@Composable fun DockItem(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,action:()->Unit) {
 Column(Modifier.clickable(onClick=action).padding(horizontal=6.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,null,tint=Color.White);Text(label,color=Color.White,fontSize=9.sp)}
}
