package com.allowhome.managerpack

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private val Midnight = Color(0xFF090D1A)
private val Panel = Color(0xFF171D31)
private val Violet = Color(0xFF9D8CFF)
private val Aqua = Color(0xFF59E4D0)
private val StoreCatalogUrl = "https://raw.githubusercontent.com/luisdiko14-lab/Allow-Home-Launcher/main/manager-pack/store/index.json"
private data class StoreEntry(val id: String, val name: String, val description: String, val category: String, val url: String)
private val DefaultManifest = """{
  "id": "my-allow-home-extension",
  "name": "My Allow Home Extension",
  "version": 1,
  "format": "package-icon-map",
  "categories": ["icon_pack", "theme", "wallpaper", "widget", "launcher_feature", "layout", "sound"],
  "icons": {},
  "assets": []
}"""

class ManagerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ManagerHome(
                onOpenApp = { packageName ->
                    val launch = packageManager.getLaunchIntentForPackage(packageName)
                    if (launch != null) startActivity(launch)
                    else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                },
                onSelfBattery = { requestOwnBatteryExemption() }
            )
        }
    }

    private fun requestOwnBatteryExemption() {
        val power = getSystemService(PowerManager::class.java)
        if (power != null && power.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Manager is already exempt from battery optimization.", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }.onFailure {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManagerHome(onOpenApp: (String) -> Unit, onSelfBattery: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val workspace = remember { File(context.filesDir, "extension-workspace/assets").apply { mkdirs() } }
    val activeDir = remember { File(context.filesDir, "extensions/current") }
    val assetFiles = remember { mutableStateListOf<File>() }
    var tab by remember { mutableStateOf("Overview") }
    var manifestText by remember { mutableStateOf(DefaultManifest) }
    var remoteUrl by remember { mutableStateOf("") }
    var extensionName by remember { mutableStateOf("My Allow Home Extension") }
    var selectedCategory by remember { mutableStateOf("icon_pack") }
    var status by remember { mutableStateOf("Create an extension, import a package, or browse GitHub.") }
    var validated by remember { mutableStateOf(false) }
    var storeEntries by remember { mutableStateOf<List<StoreEntry>>(emptyList()) }
    var storeLoading by remember { mutableStateOf(false) }
    var activePresent by remember { mutableStateOf(false) }

    fun refreshAssets() {
        assetFiles.clear()
        assetFiles.addAll(workspace.listFiles()?.filter { it.isFile }?.sortedBy { it.name } ?: emptyList())
    }

    fun loadStore() {
        storeLoading = true
        Thread {
            try {
                val connection = URL(StoreCatalogUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 12000
                connection.readTimeout = 20000
                val raw = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val array = JSONObject(raw).optJSONArray("packages") ?: JSONArray()
                val loaded = (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val url = item.optString("url")
                    if (!url.startsWith("https://")) return@mapNotNull null
                    StoreEntry(
                        item.optString("id"),
                        item.optString("name", "Extension"),
                        item.optString("description"),
                        item.optString("category"),
                        url
                    )
                }
                context.mainExecutor.execute {
                    storeEntries = loaded
                    storeLoading = false
                    status = "Loaded ${loaded.size} starter templates from the online catalog."
                }
            } catch (error: Exception) {
                context.mainExecutor.execute {
                    storeLoading = false
                    status = "Online store unavailable: " + (error.message ?: "Network error")
                }
            }
        }.start()
    }

    fun persistActive() {
        val json = JSONObject(manifestText)
        json.put("assets", JSONArray(assetFiles.map { it.name }))
        activeDir.mkdirs()
        val activeAssets = File(activeDir, "assets")
        activeAssets.mkdirs()
        activeAssets.listFiles()?.forEach { it.delete() }
        File(activeDir, "manifest.json").writeText(json.toString(2))
        assetFiles.filter { it.isFile }.forEach { it.copyTo(File(activeAssets, it.name), overwrite = true) }
    }

    fun importBytes(fileName: String, bytes: ByteArray) {
        require(bytes.size <= 50 * 1024 * 1024) { "Files larger than 50 MB are not supported." }
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "json" -> {
                manifestText = bytes.toString(Charsets.UTF_8)
                status = "Manifest imported. Validate it before activation."
            }
            "zip", "ahx" -> {
                var expanded = 0
                ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val safePath = entry.name.replace('\\', '/')
                        require(!safePath.startsWith("/") && !safePath.split('/').contains("..")) { "Unsafe package path rejected." }
                        if (!entry.isDirectory) {
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                expanded += count
                                require(expanded <= 50 * 1024 * 1024) { "Package expands beyond 50 MB." }
                                output.write(buffer, 0, count)
                            }
                            val data = output.toByteArray()
                            when {
                                safePath == "manifest.json" -> manifestText = data.toString(Charsets.UTF_8)
                                safePath.startsWith("assets/") -> {
                                    val name = safePath.substringAfterLast('/')
                                    if (name.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) File(workspace, name).writeBytes(data)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
                status = "Package imported. Review and validate its manifest."
            }
            else -> {
                val name = fileName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9_.-]"), "_").take(100)
                require(name.isNotBlank()) { "Invalid asset filename." }
                File(workspace, name).writeBytes(bytes)
                status = "Asset imported: $name"
            }
        }
        refreshAssets()
        validated = false
    }

    LaunchedEffect(Unit) {
        refreshAssets()
        loadStore()
        val saved = File(activeDir, "manifest.json")
        if (saved.isFile) {
            manifestText = saved.readText()
            extensionName = runCatching { JSONObject(manifestText).optString("name", extensionName) }.getOrDefault(extensionName)
            activePresent = true
            status = "Restored the active package."
        }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val name = uri.lastPathSegment ?: "imported-file"
            val input = context.contentResolver.openInputStream(uri) ?: error("Could not open selected file.")
            val payload = input.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 50 * 1024 * 1024) { "File exceeds the 50 MB limit." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            importBytes(name, payload)
        }.onFailure { status = "Import failed: " + (it.message ?: "Unknown error") }
    }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) runCatching {
            val json = JSONObject(manifestText)
            json.put("assets", JSONArray(assetFiles.map { it.name }))
            val output = context.contentResolver.openOutputStream(uri) ?: error("Could not create output file.")
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(json.toString(2).toByteArray())
                zip.closeEntry()
                assetFiles.filter { it.isFile }.forEach { file ->
                    zip.putNextEntry(ZipEntry("assets/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            status = "Extension package exported."
        }.onFailure { status = "Export failed: " + (it.message ?: "Unknown error") }
    }

    val permissionPicker = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val denied = result.filterValues { !it }.keys
        status = if (denied.isEmpty()) "Requested permissions are enabled." else "Not granted: " + denied.joinToString()
    }

    fun validateManifest(): Boolean = runCatching {
        val json = JSONObject(manifestText)
        val id = json.optString("id")
        val name = json.optString("name")
        require(id.matches(Regex("[A-Za-z0-9_.-]{2,64}"))) { "id must be 2–64 safe characters." }
        require(name.isNotBlank() && name.length <= 80) { "Add a name of up to 80 characters." }
        require(json.optInt("version", 0) > 0) { "version must be a positive number." }
        val icons = json.optJSONObject("icons") ?: JSONObject()
        val keys = icons.keys()
        while (keys.hasNext()) {
            val packageName = keys.next()
            val value = icons.opt(packageName)
            val iconFile = if (value is JSONObject) value.optString("file") else value as? String ?: ""
            require(iconFile.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) { "Icon entries must use a safe asset filename." }
            require(File(workspace, iconFile).isFile) { "Missing icon asset: $iconFile" }
        }
        true
    }.onFailure { status = "Validation failed: " + (it.message ?: "Invalid JSON") }.getOrDefault(false)

    fun activatePackage() {
        if (!validateManifest()) return
        runCatching {
            persistActive()
            extensionName = JSONObject(manifestText).optString("name", "Allow Home Extension")
            validated = true
            activePresent = true
            status = "Package activated. In Allow Home, open Packs → Manager Pack 2 → Connect."
        }.onFailure { status = "Activation failed: " + (it.message ?: "Unknown error") }
    }

    fun importRemote(sourceUrl: String = remoteUrl) {
        val value = sourceUrl.trim()
        if (!value.startsWith("https://", true)) {
            status = "Use an HTTPS URL to a JSON manifest or ZIP package."
            return
        }
        status = "Downloading from HTTPS source…"
        Thread {
            try {
                val connection = URL(value).openConnection() as HttpURLConnection
                connection.connectTimeout = 12000
                connection.readTimeout = 20000
                connection.instanceFollowRedirects = true
                val payload = connection.inputStream.use { stream ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 50 * 1024 * 1024) error("Download exceeds 50 MB.")
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
                val name = URL(value).path.substringAfterLast('/').ifBlank { "remote.json" }
                context.mainExecutor.execute {
                    runCatching { importBytes(name, payload) }
                        .onFailure { status = "Import failed: " + (it.message ?: "Unknown error") }
                }
                connection.disconnect()
            } catch (error: Exception) {
                context.mainExecutor.execute { status = "Download failed: " + (error.message ?: "Unknown error") }
            }
        }.start()
    }

    val gradient = Brush.linearGradient(listOf(Color(0xFF14182C), Color(0xFF2B2353), Color(0xFF123C4A)))
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Violet, secondary = Aqua, background = Midnight, surface = Panel,
        onPrimary = Color(0xFF0C1020), onSurface = Color(0xFFF6F4FF)
    )) {
        Scaffold(
            containerColor = Midnight,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("ALLOW HOME", fontSize = 11.sp, letterSpacing = 2.5.sp, color = Aqua, fontWeight = FontWeight.Bold)
                            Text("Manager · Extension Pack 2", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Midnight)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF11172A)) {
                    val destinations = listOf(
                        Triple("Overview", Icons.Rounded.Home, "Home"),
                        Triple("Discover", Icons.Rounded.Explore, "Discover"),
                        Triple("Studio", Icons.Rounded.Code, "Studio"),
                        Triple("Library", Icons.Rounded.Apps, "Library"),
                        Triple("Access", Icons.Rounded.Security, "Access")
                    )
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = tab == destination.first,
                            onClick = { tab = destination.first },
                            icon = { Icon(destination.second, contentDescription = destination.first) },
                            label = { Text(destination.third, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Aqua, selectedTextColor = Aqua,
                                unselectedIconColor = Color.White.copy(alpha = .55f),
                                unselectedTextColor = Color.White.copy(alpha = .55f),
                                indicatorColor = Violet.copy(alpha = .18f)
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().background(gradient).padding(padding)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (tab) {
                    "Overview" -> {
                        HeroCard {
                            Text("YOUR EXTENSION WORKSPACE", color = Aqua, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                            Text("Make Android\nfeel like yours.", color = Color.White, fontSize = 31.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                            Text("Create, import, validate and package your Allow Home customizations.", color = Color.White.copy(alpha = .72f), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Button(onClick = { tab = "Studio" }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("Create")
                                }
                                OutlinedButton(onClick = { importPicker.launch(arrayOf("*/*")) }) {
                                    Icon(Icons.Rounded.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("Import")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("ASSETS", assetFiles.size.toString(), Modifier.weight(1f))
                            StatCard("ACTIVE PACK", if (File(activeDir, "manifest.json").isFile) "Ready" else "None", Modifier.weight(1f))
                        }
                        Text("EXPLORE MODULES", color = Color.White.copy(alpha = .65f), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                        val modules = listOf(
                            "Icon packs" to "Package-name icon mappings and PNG atlases",
                            "Themes & wallpapers" to "Save theme metadata and image assets",
                            "Widgets" to "Bundle widget references and preview assets",
                            "Launcher features" to "Create data-only feature manifests",
                            "Layouts" to "Bundle home-screen layout definitions",
                            "Sounds & animations" to "Import audio and animation assets"
                        )
                        modules.forEach { module ->
                            GlassPanel {
                                Text(module.first, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(module.second, color = Color.White.copy(alpha = .62f), fontSize = 12.sp)
                            }
                        }
                        Text("The current launcher integration applies icon mappings. Other asset types are bundled for later launcher features that consume them.", color = Color.White.copy(alpha = .5f), fontSize = 11.sp)
                    }
                    "Discover" -> {
                        GlassPanel {
                            Text("ALLOW HOME ONLINE STORE", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Starter templates are served from the project's GitHub repository. Import one, customize it in Studio, then activate or export your package.", color = Color.White.copy(alpha = .7f), fontSize = 12.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (storeLoading) "Loading catalog…" else "${storeEntries.size} catalog templates", color = Color.White, fontSize = 12.sp)
                                TextButton(onClick = { loadStore() }) { Text("Refresh") }
                            }
                            storeEntries.forEach { entry ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(entry.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(entry.description, color = Color.White.copy(alpha = .6f), fontSize = 11.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(entry.category.replace('_', ' '), Modifier.weight(1f), color = Aqua, fontSize = 10.sp)
                                        TextButton(onClick = { importRemote(entry.url); tab = "Studio" }) { Text("Get template") }
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = .1f))
                            }
                        }
                        GlassPanel {
                            Text("GITHUB EXTENSION SEARCH", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Find public repositories and community packages.", color = Color.White)
                            Button(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/search?q=allowhome+extension&type=repositories")))
                            }) { Icon(Icons.Rounded.OpenInNew, null); Spacer(Modifier.width(7.dp)); Text("Browse GitHub") }
                        }
                        GlassPanel {
                            Text("IMPORT FROM A URL", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(remoteUrl, { remoteUrl = it }, Modifier.fillMaxWidth(), label = { Text("HTTPS link to .json or .zip") }, singleLine = true)
                            Button(onClick = { importRemote() }, enabled = remoteUrl.isNotBlank()) {
                                Icon(Icons.Rounded.Download, null); Spacer(Modifier.width(7.dp)); Text("Download package")
                            }
                        }
                        GlassPanel {
                            Text("LOCAL SOURCES", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Import JSON manifests, .ahx/.zip packages, images, audio and other assets with Android's document picker.", color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
                            Button(onClick = { importPicker.launch(arrayOf("*/*")) }) {
                                Icon(Icons.Rounded.FolderOpen, null); Spacer(Modifier.width(7.dp)); Text("Choose files")
                            }
                        }
                    }
                    "Studio" -> {
                        GlassPanel {
                            Text("EXTENSION STUDIO", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(extensionName, { extensionName = it }, Modifier.fillMaxWidth(), label = { Text("Extension name") }, singleLine = true)
                            Text("PACKAGE TYPE", color = Color.White.copy(alpha = .6f), fontSize = 10.sp, letterSpacing = 1.5.sp)
                            val categories = listOf("icon_pack", "theme", "wallpaper", "widget", "launcher_feature", "layout", "sound")
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                categories.chunked(2).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEach { category ->
                                            FilterChip(
                                                selected = selectedCategory == category,
                                                onClick = { selectedCategory = category },
                                                label = { Text(category.replace('_', ' '), fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                manifestText, { manifestText = it; validated = false },
                                Modifier.fillMaxWidth().heightIn(min = 220.dp),
                                label = { Text("manifest.json") },
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                                minLines = 9
                            )
                            Text("Icon example: \"icons\": { \"com.android.chrome\": \"chrome.png\" }. Import the referenced image into Assets.", color = Color.White.copy(alpha = .55f), fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedButton(onClick = { manifestText = DefaultManifest; extensionName = "My Allow Home Extension"; validated = false }) { Text("New") }
                                Button(onClick = {
                                    runCatching {
                                        val json = JSONObject(manifestText)
                                        json.put("name", extensionName)
                                        json.put("primaryCategory", selectedCategory)
                                        manifestText = json.toString(2)
                                        if (validateManifest()) status = "Manifest is valid."
                                    }.onFailure { status = "Invalid JSON: " + (it.message ?: "Unknown error") }
                                }) { Icon(Icons.Rounded.CheckCircle, null); Spacer(Modifier.width(5.dp)); Text("Validate") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Button(onClick = { importPicker.launch(arrayOf("*/*")) }) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, null); Spacer(Modifier.width(5.dp)); Text("Import assets")
                                }
                                OutlinedButton(onClick = { exportPicker.launch("Allow-Home-Extension.ahx") }) {
                                    Icon(Icons.Rounded.Archive, null); Spacer(Modifier.width(5.dp)); Text("Export .ahx")
                                }
                            }
                            Button(
                                onClick = { activatePackage() },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Midnight)
                            ) { Icon(Icons.Rounded.Publish, null); Spacer(Modifier.width(7.dp)); Text("Validate & activate for Allow Home") }
                        }
                        GlassPanel {
                            Text("LIVE PREVIEW", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text(extensionName.ifBlank { "Untitled extension" }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("$selectedCategory · ${assetFiles.size} asset(s)", color = Color.White.copy(alpha = .65f), fontSize = 12.sp)
                            Text(if (validated) "Validated and active in Manager Pack 2" else "Preview only · validate to activate", color = if (validated) Aqua else Color.White.copy(alpha = .55f), fontSize = 11.sp)
                        }
                    }
                    "Library" -> {
                        GlassPanel {
                            Text("CONNECTED APPS", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            AppConnection("Allow Home Launcher", "com.allowhome.launcher", onOpenApp)
                            HorizontalDivider(color = Color.White.copy(alpha = .1f))
                            AppConnection("Allow Home Extension Pack 1", "com.allowhome.extensionpack", onOpenApp)
                            HorizontalDivider(color = Color.White.copy(alpha = .1f))
                            AppConnection("Allow Home Manager · Pack 2", "com.allowhome.managerpack", onOpenApp)
                        }
                        GlassPanel {
                            Text("WORKSPACE ASSETS", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            if (assetFiles.isEmpty()) Text("No assets imported yet.", color = Color.White.copy(alpha = .6f))
                            assetFiles.forEach { file ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.InsertDriveFile, null, tint = Violet)
                                    Text(file.name, Modifier.weight(1f).padding(horizontal = 8.dp), color = Color.White, fontSize = 12.sp)
                                    IconButton(onClick = { file.delete(); refreshAssets(); status = "Removed ${file.name}" }) {
                                        Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF8295))
                                    }
                                }
                            }
                            TextButton(onClick = { importPicker.launch(arrayOf("*/*")) }) { Text("Import more assets") }
                        }
                        GlassPanel {
                            Text("ACTIVE EXTENSION", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text(if (File(activeDir, "manifest.json").isFile) extensionName else "No active package", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("In Allow Home, open Packs → Manager Pack 2 → Connect to load its icon mappings.", color = Color.White.copy(alpha = .6f), fontSize = 12.sp)
                            if (activePresent) {
                                TextButton(onClick = {
                                    activeDir.deleteRecursively()
                                    activePresent = false
                                    validated = false
                                    status = "Active extension removed from Manager Pack 2."
                                }) { Icon(Icons.Rounded.Delete, null); Spacer(Modifier.width(5.dp)); Text("Remove active package") }
                            }
                            Text("Importing and activating a newer package replaces the current active package, providing the update path.", color = Color.White.copy(alpha = .48f), fontSize = 10.sp)
                        }
                    }
                    "Access" -> {
                        GlassPanel {
                            Text("PERMISSION CENTRE", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Grant feature access from Android's system prompts. Every permission remains under your control.", color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
                            Button(onClick = {
                                val requested = if (Build.VERSION.SDK_INT >= 33) {
                                    arrayOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_AUDIO)
                                } else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                                permissionPicker.launch(requested)
                            }) { Icon(Icons.Rounded.Security, null); Spacer(Modifier.width(7.dp)); Text("Request app permissions") }
                            Button(onClick = onSelfBattery, colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                                Icon(Icons.Rounded.BatteryFull, null); Spacer(Modifier.width(7.dp)); Text("Allow Manager background use")
                            }
                        }
                        GlassPanel {
                            Text("OTHER ALLOW HOME APPS", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Each package must ask Android for its own battery exemption. Open each app and use its Background activity action.", color = Color.White.copy(alpha = .66f), fontSize = 12.sp)
                            AppConnection("Allow Home Launcher", "com.allowhome.launcher", onOpenApp)
                            AppConnection("Extension Pack 1", "com.allowhome.extensionpack", onOpenApp)
                            Text("Exemptions improve background eligibility but do not guarantee Android will keep an app process alive.", color = Color.White.copy(alpha = .5f), fontSize = 11.sp)
                        }
                        GlassPanel {
                            Text("DATA SAFETY", color = Aqua, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Imported files stay in this app's private workspace. Contacts, location, camera, microphone and phone permissions are not needed for extension packaging.", color = Color.White.copy(alpha = .66f), fontSize = 12.sp)
                            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) { Text("Open Android app settings") }
                        }
                    }
                }
                if (status.isNotBlank()) {
                    Surface(color = Color.White.copy(alpha = .075f), shape = RoundedCornerShape(15.dp)) {
                        Text(status, Modifier.padding(13.dp), color = Color.White.copy(alpha = .82f), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF312A5C).copy(alpha = .92f))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun GlassPanel(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .88f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .9f))) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = Aqua, fontSize = 10.sp, letterSpacing = 1.4.sp)
            Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AppConnection(title: String, packageName: String, onOpen: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val installed = remember(packageName) { runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess }
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Apps, null, tint = Violet)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(if (installed) "Installed" else "Not installed", color = if (installed) Aqua else Color.White.copy(alpha = .5f), fontSize = 10.sp)
        }
        TextButton(onClick = { onOpen(packageName) }, enabled = installed) { Text("Open") }
    }
}
