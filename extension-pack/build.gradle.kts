plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android { namespace="com.allowhome.extensionpack"; compileSdk=35
 defaultConfig { applicationId="com.allowhome.extensionpack"; minSdk=31; targetSdk=35; versionCode=1; versionName="1.0.0" }
 buildFeatures { compose=true }
 buildTypes { getByName("release") { signingConfig=signingConfigs.getByName("debug"); isMinifyEnabled=false } }
}
dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.material3:material3")
}
