package com.allowhome.extensionpack

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

class ExtensionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val info = runCatching { assets.open("pack.json").bufferedReader().use { JSONObject(it.readText()) } }.getOrNull()
        val packName = info?.optString("name", "Allow Home Starter Pack") ?: "Allow Home Starter Pack"
        val iconCount = info?.optJSONObject("icons")?.length() ?: 0
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF101827), Color(0xFF293957))))
                    .padding(25.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text("ALLOW HOME", color = Color(0xFFB8D9FF), letterSpacing = 3.sp)
                    Text("Extension Pack", color = Color.White, fontSize = 32.sp)
                    Text("A companion icon provider for Allow Home.", color = Color.White.copy(alpha = .72f))
                    Surface(color = Color.White.copy(alpha = .1f), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(packName, color = Color.White, fontSize = 18.sp)
                            Text("$iconCount package icon override(s)", color = Color(0xFFB8D9FF))
                            Text("pack.json · icons.png · optional individual PNG files", color = Color.White.copy(alpha = .65f), fontSize = 12.sp)
                            Text("content://com.allowhome.extensionpack.icons/manifest", color = Color.White.copy(alpha = .55f), fontSize = 11.sp)
                        }
                    }
                    Button(onClick = {
                        val launcher = packageManager.getLaunchIntentForPackage("com.allowhome.launcher")
                        if (launcher != null) startActivity(launcher)
                        else startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
                    }) { Text("Open Allow Home") }
                    OutlinedButton(onClick = {
                        val power = getSystemService(PowerManager::class.java)
                        if (power != null && power.isIgnoringBatteryOptimizations(packageName)) {
                            Toast.makeText(this@ExtensionActivity, "Background battery exemption is already enabled.", Toast.LENGTH_SHORT).show()
                        } else {
                            runCatching {
                                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                            }.onFailure {
                                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        }
                    }) { Text("Allow background activity") }
                    OutlinedButton(onClick = {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/luisdiko14-lab/Allow-Home-Launcher/tree/main/extension-pack/src/main/assets")))
                    }) { Text("Browse icon pack files") }
                    Text("Add package-name mappings and matching images to this app's assets folder, then rebuild the Extension Pack APK.",
                        color = Color.White.copy(alpha = .6f), fontSize = 12.sp)
                }
            }
        }
    }
}
