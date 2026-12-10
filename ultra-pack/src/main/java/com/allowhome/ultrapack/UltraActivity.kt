package com.allowhome.ultrapack

import android.Manifest
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class UltraTweak(
    val id: String,
    val title: String,
    val description: String,
    val advanced: Boolean = false
)

private val ultraTweaks = listOf(
    UltraTweak("brightness_40", "Brightness · 40%", "Set a comfortable manual screen brightness."),
    UltraTweak("brightness_70", "Brightness · 70%", "Set a brighter manual screen level."),
    UltraTweak("brightness_100", "Brightness · 100%", "Set the display to full brightness."),
    UltraTweak("timeout_30", "Screen timeout · 30 seconds", "Turn the display off after 30 seconds."),
    UltraTweak("timeout_60", "Screen timeout · 1 minute", "Turn the display off after one minute."),
    UltraTweak("timeout_120", "Screen timeout · 2 minutes", "Turn the display off after two minutes."),
    UltraTweak("timeout_300", "Screen timeout · 5 minutes", "Keep the display on for up to five minutes."),
    UltraTweak("font_90", "Font size · 90%", "Slightly reduce system text size."),
    UltraTweak("font_100", "Font size · 100%", "Restore the standard system text size."),
    UltraTweak("font_115", "Font size · 115%", "Make system text larger."),
    UltraTweak("rotation_on", "Auto-rotate · On", "Allow the screen to rotate with the device."),
    UltraTweak("rotation_off", "Auto-rotate · Off", "Lock the current screen orientation."),
    UltraTweak("haptics_on", "Touch vibration · On", "Enable system touch haptic feedback."),
    UltraTweak("haptics_off", "Touch vibration · Off", "Disable system touch haptic feedback."),
    UltraTweak("sounds_on", "UI sounds · On", "Enable standard interface sound effects."),
    UltraTweak("sounds_off", "UI sounds · Off", "Disable standard interface sound effects."),
    UltraTweak("touches_on", "Show touch points · On", "Display a visual marker where you touch."),
    UltraTweak("touches_off", "Show touch points · Off", "Hide touch-point markers."),
    UltraTweak("awake_charging", "Stay awake while charging", "Keep the display awake while plugged in. Requires advanced ADB access.", true),
    UltraTweak("animations_half", "Smooth animations · 0.5×", "Set window, transition and animator scales to 0.5×. Requires advanced ADB access.", true)
)

class UltraActivity : ComponentActivity() {
    private val pairingCodeState = mutableStateOf("")

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) toast("Notifications are needed for the pairing-code helper and visible background service.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pairingCodeState.value = loadPairingCode()
        UltraNotifications.ensurePairingChannel(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9B8CFF),
                secondary = Color(0xFF55D6D0),
                background = Color(0xFF090B14),
                surface = Color(0xFF171A2A)
            )) {
                UltraScreen(
                    pairingCode = pairingCodeState.value,
                    onApplySelected = { applySelected(it) },
                    onGrantWriteSettings = { requestWriteSettings() },
                    onBatteryAllowance = { requestBatteryAllowance() },
                    onActivateAdmin = { activateAdmin() },
                    onLockScreen = { lockScreen() },
                    onStartService = { startVisibleService() },
                    onStopService = { stopVisibleService() },
                    onWirelessDebugging = { openWirelessDebugging() },
                    onCopyPairingCommand = { address -> copyPairingCommand(address) },
                    onClearPairingCode = { clearPairingCode() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        pairingCodeState.value = loadPairingCode()
    }

    private fun loadPairingCode(): String =
        getSharedPreferences("ultra_private", MODE_PRIVATE).getString("pairing_code", "").orEmpty()

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun requestWriteSettings() {
        if (Settings.System.canWrite(this)) {
            toast("Modify system settings is already allowed.")
            return
        }
        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun requestBatteryAllowance() {
        val power = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        if (power.isIgnoringBatteryOptimizations(packageName)) {
            toast("Battery optimization is already disabled for Allow Home Ultra.")
            return
        }
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun activateAdmin() {
        val component = ComponentName(this, UltraAdminReceiver::class.java)
        val manager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (manager.isAdminActive(component)) {
            toast("Device administrator is already enabled.")
            return
        }
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allow Home Ultra requests only the ability to lock the screen when you press its Lock screen button. It does not request device wipe."
            )
        startActivity(intent)
    }

    private fun lockScreen() {
        val component = ComponentName(this, UltraAdminReceiver::class.java)
        val manager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!manager.isAdminActive(component)) {
            activateAdmin()
            return
        }
        manager.lockNow()
    }

    private fun startVisibleService() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        try {
            startForegroundService(Intent(this, UltraKeepAliveService::class.java))
            toast("Visible background service started. Android may still stop it.")
        } catch (error: Exception) {
            toast("Could not start background service: " + (error.message ?: "system restriction"))
        }
    }

    private fun stopVisibleService() {
        stopService(Intent(this, UltraKeepAliveService::class.java))
        toast("Background service stopped.")
    }

    private fun openWirelessDebugging() {
        val wirelessDebuggingEnabled = try {
            Settings.Global.getInt(contentResolver, "adb_wifi_enabled", 0) == 1
        } catch (_: Exception) {
            false
        }
        val status = if (wirelessDebuggingEnabled) {
            "Wireless debugging appears to be ON. Open Pair device with pairing code, then enter its six-digit code here."
        } else {
            "Wireless debugging appears to be OFF. Turn it ON in Developer options, then use Pair device with pairing code and enter the six-digit code here."
        }
        UltraNotifications.postPairing(this, status)
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
        toast("A pairing-code input is now available in the notification.")
    }

    private fun copyPairingCommand(address: String) {
        val code = loadPairingCode()
        if (!address.matches(Regex("^[A-Za-z0-9.:-]+$")) || code.length != 6) {
            toast("Enter the Wireless debugging pairing address and capture its six-digit code first.")
            return
        }
        val command = "adb pair $address $code"
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("ADB pairing command", command))
        toast("Pairing command copied. It runs on your trusted computer, not inside this app.")
    }

    private fun clearPairingCode() {
        getSharedPreferences("ultra_private", MODE_PRIVATE).edit().remove("pairing_code").apply()
        pairingCodeState.value = ""
        toast("Saved pairing code cleared from this app.")
    }

    private fun applySelected(ids: List<String>) {
        if (ids.isEmpty()) {
            toast("Select at least one tweak first.")
            return
        }
        if (!Settings.System.canWrite(this)) {
            requestWriteSettings()
            toast("Allow Modify system settings, return here, then press Apply Tweaks again.")
            return
        }

        val hasSecureAccess = checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
        var applied = 0
        var skippedAdvanced = false

        ids.forEach { id ->
            when (id) {
                "brightness_40" -> {
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 102)
                    applied++
                }
                "brightness_70" -> {
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 179)
                    applied++
                }
                "brightness_100" -> {
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 255)
                    applied++
                }
                "timeout_30" -> { Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000); applied++ }
                "timeout_60" -> { Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000); applied++ }
                "timeout_120" -> { Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 120_000); applied++ }
                "timeout_300" -> { Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 300_000); applied++ }
                "font_90" -> { Settings.System.putFloat(contentResolver, Settings.System.FONT_SCALE, 0.9f); applied++ }
                "font_100" -> { Settings.System.putFloat(contentResolver, Settings.System.FONT_SCALE, 1.0f); applied++ }
                "font_115" -> { Settings.System.putFloat(contentResolver, Settings.System.FONT_SCALE, 1.15f); applied++ }
                "rotation_on" -> { Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1); applied++ }
                "rotation_off" -> { Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0); applied++ }
                "haptics_on" -> { Settings.System.putInt(contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1); applied++ }
                "haptics_off" -> { Settings.System.putInt(contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0); applied++ }
                "sounds_on" -> { Settings.System.putInt(contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1); applied++ }
                "sounds_off" -> { Settings.System.putInt(contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 0); applied++ }
                "touches_on" -> { Settings.System.putInt(contentResolver, "show_touches", 1); applied++ }
                "touches_off" -> { Settings.System.putInt(contentResolver, "show_touches", 0); applied++ }
                "awake_charging" -> {
                    if (hasSecureAccess) {
                        Settings.Global.putInt(contentResolver, "stay_on_while_plugged_in", 7)
                        applied++
                    } else skippedAdvanced = true
                }
                "animations_half" -> {
                    if (hasSecureAccess) {
                        Settings.Global.putFloat(contentResolver, "window_animation_scale", 0.5f)
                        Settings.Global.putFloat(contentResolver, "transition_animation_scale", 0.5f)
                        Settings.Global.putFloat(contentResolver, "animator_duration_scale", 0.5f)
                        applied++
                    } else skippedAdvanced = true
                }
            }
        }

        toast("Applied $applied selected tweak(s).")
        if (skippedAdvanced) showSecureSettingsHelp()
    }

    private fun showSecureSettingsHelp() {
        val command = "adb shell pm grant com.allowhome.ultrapack android.permission.WRITE_SECURE_SETTINGS"
        AlertDialog.Builder(this)
            .setTitle("Advanced access is not enabled")
            .setMessage(
                "Android protects global secure settings. This app cannot grant that permission itself. " +
                    "Use a trusted computer with ADB, or a trusted Shizuku setup, and explicitly grant access.\n\n" +
                    command +
                    "\n\nThe Wireless debugging helper only captures the code you enter; it does not pair or run ADB by itself."
            )
            .setPositiveButton("Copy ADB command") { _, _ ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("ADB permission grant", command))
                toast("ADB command copied.")
            }
            .setNegativeButton("Close", null)
            .show()
    }
}

@Composable
private fun UltraScreen(
    pairingCode: String,
    onApplySelected: (List<String>) -> Unit,
    onGrantWriteSettings: () -> Unit,
    onBatteryAllowance: () -> Unit,
    onActivateAdmin: () -> Unit,
    onLockScreen: () -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onWirelessDebugging: () -> Unit,
    onCopyPairingCommand: (String) -> Unit,
    onClearPairingCode: () -> Unit
) {
    val selected = remember { mutableStateListOf<String>() }
    val pairingAddressState = rememberSaveable { mutableStateOf("") }
    val pairingAddress = pairingAddressState.value
    val clipboard = LocalClipboardManager.current
    val selectedCount = selected.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF11152A), Color(0xFF080A12), Color(0xFF101326))))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ALLOW HOME", color = Color(0xFF9B8CFF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text("Extension Pack 3 Ultra", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Android control center · 20 reversible tweaks", color = Color(0xFFB8BED3), fontSize = 14.sp)
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2035)), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PERMISSIONS & BACKGROUND", color = Color(0xFF55D6D0), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp)
                Text("Grant only the access you choose. Android displays its own confirmation screens.", color = Color(0xFFD4D8E8), fontSize = 13.sp)
                Button(onClick = onGrantWriteSettings, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6255C8))) {
                    Text("Allow Modify system settings")
                }
                OutlinedButton(onClick = onActivateAdmin, modifier = Modifier.fillMaxWidth()) {
                    Text("Activate Device Administrator · lock-screen only")
                }
                OutlinedButton(onClick = onBatteryAllowance, modifier = Modifier.fillMaxWidth()) {
                    Text("Request battery-optimization exemption")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onStartService, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF287F83))) {
                        Text("Start background")
                    }
                    OutlinedButton(onClick = onStopService, modifier = Modifier.weight(1f)) {
                        Text("Stop service")
                    }
                }
                OutlinedButton(onClick = onLockScreen, modifier = Modifier.fillMaxWidth()) {
                    Text("Lock screen now")
                }
                Text("The visible service uses an ongoing notification. Battery exemptions and foreground service improve persistence but cannot guarantee 24/7 uptime; Android and device makers retain control.", color = Color(0xFF9DA7C2), fontSize = 12.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2035)), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("WIRELESS DEBUGGING HELPER", color = Color(0xFF55D6D0), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp)
                Text("Open Developer options and show a notification with a six-digit code input. The code is stored locally on this device.", color = Color(0xFFD4D8E8), fontSize = 13.sp)
                Button(onClick = onWirelessDebugging, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6255C8))) {
                    Text("Check for Wireless debugging")
                }
                Text(
                    if (pairingCode.isBlank()) "No pairing code captured yet." else "Pairing code captured locally: $pairingCode",
                    color = if (pairingCode.isBlank()) Color(0xFF9DA7C2) else Color(0xFF8CE5C6),
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = pairingAddress,
                    onValueChange = { pairingAddressState.value = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Pairing address · IP:PORT") },
                    placeholder = { Text("192.168.1.20:37123") },
                    singleLine = true
                )
                Button(
                    onClick = { onCopyPairingCommand(pairingAddress.trim()) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = pairingCode.length == 6 && pairingAddress.isNotBlank()
                ) {
                    Text("Copy adb pair command")
                }
                OutlinedButton(onClick = onClearPairingCode, modifier = Modifier.fillMaxWidth(), enabled = pairingCode.isNotBlank()) {
                    Text("Clear saved code")
                }
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString("adb shell pm grant com.allowhome.ultrapack android.permission.WRITE_SECURE_SETTINGS"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy secure-settings grant command")
                }
                Text("Important: Android does not let a normal app read the system pairing dialog or self-pair through Wireless debugging. This helper captures your manually entered code and prepares an ADB command for a separate trusted computer; it does not send the code anywhere.", color = Color(0xFF9DA7C2), fontSize = 12.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("20 SYSTEM TWEAKS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Select the changes you want, then apply them together.", color = Color(0xFFB8BED3), fontSize = 13.sp)
        }

        ultraTweaks.forEach { tweak ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171B2C)), shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = selected.contains(tweak.id),
                        onCheckedChange = { checked ->
                            if (checked && !selected.contains(tweak.id)) selected.add(tweak.id)
                            if (!checked) selected.remove(tweak.id)
                        }
                    )
                    Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tweak.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(tweak.description, color = Color(0xFFADB5CC), fontSize = 12.sp)
                        if (tweak.advanced) Text("ADVANCED · ADB GRANT REQUIRED", color = Color(0xFFFFC66D), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Button(
            onClick = { onApplySelected(selected.toList()) },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7567E8))
        ) {
            Text("Apply Tweaks ($selectedCount)", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = { selected.clear() }, modifier = Modifier.fillMaxWidth()) {
            Text("Clear selection")
        }
        Spacer(Modifier.height(12.dp))
        Text("Pack 3 Ultra · Local-first · No account · No analytics · No remote command server", color = Color(0xFF8993AF), fontSize = 11.sp)
    }
}
