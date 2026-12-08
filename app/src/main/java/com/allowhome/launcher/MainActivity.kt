package com.allowhome.launcher

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.horizontalScroll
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
import java.text.DateFormat
import java.util.Date

data class Launchable(val label: String, val component: ComponentName)
enum class Page { HOME, APPS, NOTIFICATIONS, SETTINGS, EXTENSIONS, WIDGETS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LauncherUI() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherUI() {
    val c = LocalContext.current
    var page by remember { mutableStateOf(Page.HOME) }
    var search by remember { mutableStateOf("") }
    var extension by remember { mutableStateOf("Not connected") }
    var selectedNoticeType by remember { mutableStateOf(NoticeType.ERRORS) }
    var homeIsDefault by remember { mutableStateOf(false) }
    val startupPrefs = remember { c.getSharedPreferences("allow_home_settings", android.content.Context.MODE_PRIVATE) }
    val apps = remember { mutableStateListOf<Launchable>() }

    fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = c.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        apps.clear()
        list.mapNotNull { result ->
            result.activityInfo?.let { activity ->
                Launchable(result.loadLabel(c.packageManager).toString(), ComponentName(activity.packageName, activity.name))
            }
        }.distinctBy { it.component.packageName }
            .sortedBy { it.label.lowercase() }
            .forEach { apps.add(it) }
    }

    fun isDefaultHome(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultPackage = c.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        return defaultPackage == c.packageName
    }

    LaunchedEffect(Unit) {
        loadApps()
        homeIsDefault = isDefaultHome()
        startupPrefs.edit().putBoolean("launch_on_boot", homeIsDefault).apply()
        AllowHomeNotificationChannels.ensure(c)
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val denied = results.filterValues { !it }.keys
        if (denied.isNotEmpty()) {
            NotificationCenter.reportError("Permission not granted", denied.joinToString(", "))
            Toast.makeText(c, "Some permissions were not granted. You can review them in Android Settings.", Toast.LENGTH_LONG).show()
        } else if (results.isNotEmpty()) {
            Toast.makeText(c, "Permissions updated", Toast.LENGTH_SHORT).show()
        }
    }

    val homeRoleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val selected = isDefaultHome()
        homeIsDefault = selected
        startupPrefs.edit().putBoolean("launch_on_boot", selected).apply()
        if (selected) {
            Toast.makeText(c, "Allow Home is your default Home app and will start after reboot.", Toast.LENGTH_LONG).show()
        } else {
            NotificationCenter.reportError("Default Home not changed", "Android did not select Allow Home as the default Home app.")
        }
    }

    fun requestHomeRole() {
        val roleManager = c.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
            homeRoleRequest.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            c.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }

    val extraPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    val bg = Brush.linearGradient(listOf(Color(0xFF0D1422), Color(0xFF253650), Color(0xFF111827)))

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB8D9FF),
        secondary = Color(0xFFC4B5FD),
        surface = Color(0xFF263449),
        background = Color(0xFF101827)
    )) {
        Column(
            Modifier.fillMaxSize().background(bg).padding(18.dp)
                .pointerInput(page) {
                    detectVerticalDragGestures(onVerticalDrag = { _, d ->
                        if (d < -12 && page == Page.HOME) page = Page.APPS
                        if (d > 18 && page == Page.APPS) page = Page.HOME
                    })
                }
                .pointerInput(page) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom < .94f && page == Page.HOME) page = Page.SETTINGS
                        if (pan.x < -70 && page == Page.HOME) page = Page.WIDGETS
                        if (pan.x > 70 && page == Page.HOME) page = Page.EXTENSIONS
                    }
                }
                .pointerInput(page) {
                    detectTapGestures(onDoubleTap = {
                        if (page == Page.HOME) page = Page.NOTIFICATIONS
                    })
                },
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("ALLOW HOME", color = Color(0xFFB8D9FF), fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when (page) {
                            Page.HOME -> "Your space"
                            Page.APPS -> "All apps"
                            Page.NOTIFICATIONS -> "Notifications"
                            Page.SETTINGS -> "Settings"
                            Page.EXTENSIONS -> "Extensions"
                            Page.WIDGETS -> "Widgets"
                        },
                        color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold
                    )
                }
                Row {
                    IconButton(onClick = { page = Page.NOTIFICATIONS }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.White)
                    }
                    IconButton(onClick = { page = Page.SETTINGS }) {
                        Icon(Icons.Default.Tune, contentDescription = "Settings", tint = Color.White)
                    }
                }
            }

            when (page) {
                Page.HOME -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassCard(Modifier.weight(1f)) {
                            Text("WELCOME BACK", color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
                            Text("Allow Home", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                        GlassCard(Modifier.weight(1f)) {
                            Text("YOUR STYLE", color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
                            Text("Liquid Glass", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedTextField(
                        search,
                        { search = it; if (it.isNotEmpty()) page = Page.APPS },
                        Modifier.fillMaxWidth(),
                        placeholder = { Text("Search apps") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp)
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("YOUR APPS", color = Color.White.copy(alpha = .65f), fontSize = 11.sp, letterSpacing = 2.sp)
                        TextButton(onClick = { page = Page.APPS }) { Text("See all") }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(apps.take(12), key = { it.component.packageName }) { app ->
                            AppRow(app) {
                                runCatching { c.startActivity(Intent().setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    .onFailure { NotificationCenter.reportError("Unable to open ${app.label}", it.message ?: "The app could not be launched.") }
                            }
                        }
                    }
                }

                Page.APPS -> {
                    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = { Text("Find an app") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(apps.filter { it.label.contains(search, true) }, key = { it.component.packageName }) { app ->
                            AppRow(app) {
                                runCatching { c.startActivity(Intent().setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    .onFailure { NotificationCenter.reportError("Unable to open ${app.label}", it.message ?: "The app could not be launched.") }
                            }
                        }
                    }
                    Text("${apps.size} launchable apps", color = Color.White.copy(alpha = .55f))
                }

                Page.NOTIFICATIONS -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("NOTIFICATION INBOX", color = Color.White.copy(alpha = .65f), fontSize = 11.sp, letterSpacing = 1.5.sp)
                        TextButton(onClick = { NotificationCenter.clear() }) { Text("Clear all") }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoticeType.values().forEach { type ->
                            FilterChip(
                                selected = selectedNoticeType == type,
                                onClick = { selectedNoticeType = type },
                                label = { Text("${type.label} · ${NotificationCenter.items.count { it.type == type }}") }
                            )
                        }
                    }
                    val filtered = NotificationCenter.items.filter { it.type == selectedNoticeType }
                    if (filtered.isEmpty()) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text("Nothing here yet", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(
                                when (selectedNoticeType) {
                                    NoticeType.ERRORS -> "Launcher errors and Android error notifications will appear here."
                                    NoticeType.ALLOW_HOME -> "Notifications posted by Allow Home will appear here."
                                    NoticeType.USER_APPS -> "Notifications from your installed apps appear here after you enable notification access."
                                    NoticeType.SYSTEM -> "Android and system notifications appear here."
                                },
                                color = Color.White.copy(alpha = .7f)
                            )
                            if (selectedNoticeType == NoticeType.USER_APPS || selectedNoticeType == NoticeType.SYSTEM) {
                                TextButton(onClick = { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                                    Text("Enable notification access")
                                }
                            }
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered, key = { it.id }) { notice -> NoticeCard(notice) }
                        }
                    }
                    Text("Notification previews stay on this device and are kept in memory only.", color = Color.White.copy(alpha = .48f), fontSize = 11.sp)
                }

                Page.SETTINGS -> {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        item {
                            ActionCard("Set as default Home", "Choose Allow Home using Android's official Home role prompt.", "Choose") {
                                requestHomeRole()
                            }
                        }
                        item {
                            ActionCard(
                                "Start on device startup",
                                if (homeIsDefault) "Enabled · Android will open Allow Home automatically after reboot while it remains your default Home app." else "Choose Allow Home as your default Home app to have Android start it after reboot.",
                                if (homeIsDefault) "Manage" else "Enable"
                            ) {
                                if (homeIsDefault) c.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) else requestHomeRole()
                            }
                        }
                        item {
                            ActionCard("Notification permission", "Allow Allow Home to post its own alerts on Android 13 and newer.", "Grant") {
                                if (Build.VERSION.SDK_INT >= 33) permissions.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                else Toast.makeText(c, "Notification posting permission is not required on this Android version.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        item {
                            ActionCard("Your apps' notifications", "Read notifications from installed apps after you explicitly enable Android notification access.", "Open settings") {
                                c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        }
                        item {
                            ActionCard("More app permissions", "Optional camera, microphone, media, phone, precise location and Bluetooth permissions.", "Review") {
                                permissions.launch(extraPermissions)
                            }
                        }
                        item {
                            ActionCard("Contacts and calendar", "Optional access to contacts and calendar data. Approve only what you use.", "Grant") {
                                permissions.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALENDAR))
                            }
                        }
                        item {
                            ActionCard("Usage access", "Special app access for app-usage information.", "Open settings") {
                                c.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }
                        }
                        item {
                            ActionCard("Display over other apps", "Android special access. Allow only if a launcher feature needs overlays.", "Open settings") {
                                c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}")))
                            }
                        }
                        item {
                            ActionCard("Modify system settings", "Android special access for supported system-level appearance controls.", "Open settings") {
                                c.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}")))
                            }
                        }
                        item {
                            ActionCard("Wallpaper", "Open Android's wallpaper picker.", "Choose") {
                                c.startActivity(Intent(Intent.ACTION_SET_WALLPAPER))
                            }
                        }
                        item {
                            ActionCard("Backup", "Export basic launcher settings.", "Export") {
                                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, "Allow Home settings backup\nstartupEnabled=$homeIsDefault\nextension=$extension")
                                c.startActivity(Intent.createChooser(share, "Export backup"))
                            }
                        }
                        item {
                            ActionCard("Gesture controls", "Swipe up: apps · swipe down: home · pinch: settings · left/right: panels · double tap: notifications.", "View") {
                                Toast.makeText(c, "Gesture guide: swipe up for apps, double tap for notifications.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }

                Page.EXTENSIONS -> {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("EXTENSION STUDIO", color = Color(0xFFB8D9FF), fontSize = 11.sp)
                        Text("Install. Import. Personalize.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Extension packs are separate APK apps.", color = Color.White.copy(alpha = .7f))
                    }
                    ActionCard("Allow Home Extension Pack", "Companion app with your repository's icons.png.", "Import") {
                        val uri = Uri.parse("content://com.allowhome.extensionpack.icons/pack")
                        runCatching {
                            c.contentResolver.openInputStream(uri)?.use {
                                val n = it.readBytes().size
                                extension = "Starter Pack · $n bytes"
                                Toast.makeText(c, "Extension connected", Toast.LENGTH_SHORT).show()
                            } ?: Toast.makeText(c, "Install Extension Pack APK first", Toast.LENGTH_LONG).show()
                        }.onFailure {
                            NotificationCenter.reportError("Extension pack unavailable", it.message ?: "Install Allow Home Extension Pack first.")
                            Toast.makeText(c, "Install Allow Home Extension Pack first", Toast.LENGTH_LONG).show()
                        }
                    }
                    Text("Status: $extension", color = Color.White.copy(alpha = .7f))
                    ActionCard("Browse icon packs", "Open the repository's extension assets.", "Browse") {
                        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/luisdiko14-lab/Allow-Home-Launcher/tree/main/extension-pack/src/main/assets")))
                    }
                }

                Page.WIDGETS -> {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("WIDGET SPACE", color = Color(0xFFB8D9FF), fontSize = 11.sp)
                        Text("Your glanceable home", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Widget pinning and hosting require Android widget-host integration and system approval.", color = Color.White.copy(alpha = .7f))
                    }
                    ActionCard("Open widget picker", "Choose widgets provided by installed apps.", "Open") {
                        runCatching { c.startActivity(Intent("android.appwidget.action.APPWIDGET_PICK")) }
                            .onFailure { NotificationCenter.reportError("Widget picker unavailable", it.message ?: "Android could not open the widget picker.") }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
                    .background(Color.White.copy(alpha = .12f))
                    .border(1.dp, Color.White.copy(alpha = .17f), RoundedCornerShape(25.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                DockItem("Home", Icons.Default.Home) { page = Page.HOME }
                DockItem("Apps", Icons.Default.Apps) { page = Page.APPS }
                DockItem("Alerts", Icons.Default.Notifications) { page = Page.NOTIFICATIONS }
                DockItem("Widgets", Icons.Default.Widgets) { page = Page.WIDGETS }
                DockItem("Packs", Icons.Default.Extension) { page = Page.EXTENSIONS }
                DockItem("Settings", Icons.Default.Settings) { page = Page.SETTINGS }
            }
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(25.dp))
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .17f), Color.White.copy(alpha = .06f))))
            .border(1.dp, Color.White.copy(alpha = .19f), RoundedCornerShape(25.dp))
            .padding(17.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content
    )
}

@Composable
fun AppRow(app: Launchable, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(Color.White.copy(alpha = .08f))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF658FC9), Color(0xFF967BC7)))),
            contentAlignment = Alignment.Center
        ) { Text(app.label.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp) }
        Spacer(Modifier.width(13.dp))
        Text(app.label, color = Color.White, modifier = Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = .55f))
    }
}

@Composable
fun ActionCard(title: String, detail: String, button: String, action: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = .09f))
            .border(1.dp, Color.White.copy(alpha = .13f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Color.White.copy(alpha = .62f), fontSize = 12.sp)
        }
        TextButton(onClick = action) { Text(button) }
    }
}

@Composable
fun NoticeCard(notice: LauncherNotice) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = .09f))
            .border(1.dp, Color.White.copy(alpha = .13f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(notice.appLabel, color = Color(0xFFB8D9FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(notice.postedAt)), color = Color.White.copy(alpha = .45f), fontSize = 10.sp)
        }
        Text(notice.title, color = Color.White, fontWeight = FontWeight.Bold)
        if (notice.message.isNotBlank()) Text(notice.message, color = Color.White.copy(alpha = .72f), fontSize = 13.sp)
        Text(notice.type.label, color = Color.White.copy(alpha = .45f), fontSize = 10.sp)
    }
}

@Composable
fun DockItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) {
    Column(Modifier.clickable(onClick = action).padding(horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, fontSize = 8.sp)
    }
}
