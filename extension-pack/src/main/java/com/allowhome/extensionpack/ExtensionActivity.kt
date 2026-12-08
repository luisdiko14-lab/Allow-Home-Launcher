package com.allowhome.extensionpack
import android.content.Intent
import android.os.Bundle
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
class ExtensionActivity:ComponentActivity() {
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); setContent {
  MaterialTheme(colorScheme=darkColorScheme()) {
   Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF101827),Color(0xFF293957)))).padding(25.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
    Text("ALLOW HOME",color=Color(0xFFB8D9FF),letterSpacing=3.sp)
    Text("Extension Pack",color=Color.White,fontSize=32.sp)
    Text("A companion app for your custom launcher icon collections.",color=Color.White.copy(alpha=.72f))
    Surface(color=Color.White.copy(alpha=.1f),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(18.dp)){Text("Included files",color=Color.White);Text("icons.png · pack.json",color=Color.White.copy(alpha=.65f))}}
    Button(onClick={runCatching { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }}) { Text("Open home screen") }
    Text("Add your icon atlas at extension-pack/src/main/assets/icons.png and rebuild this APK.",color=Color.White.copy(alpha=.6f),fontSize=12.sp)
   }
  }
 } }
}
