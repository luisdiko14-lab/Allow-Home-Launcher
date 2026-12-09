# Allow Home

Two Android apps in one Gradle project.

- **Allow Home** — default Home launcher with real installed-app icons, favourites, searchable app drawer, hidden-app management, gesture navigation and notification center.
- **Allow Home Extension Pack** — companion APK with a read-only provider for individual icon images and PNG atlas crops.

## Build
Android Studio, JDK 17, Android SDK 35; minimum Android 12 (API 31).
```bash
gradle --no-daemon :app:assembleDebug :extension-pack:assembleDebug
```
APKs: `app/build/outputs/apk/debug/app-debug.apk` and `extension-pack/build/outputs/apk/debug/extension-pack-debug.apk`.

## Launcher
- Real Android app icons instead of first-letter placeholders.
- Favourites saved locally on the home page.
- Hide apps from the row options menu; restore under Settings → Hidden apps.
- Search filters visible drawer apps.
- Uses Android's official Home-role prompt; optional permissions remain user-controlled.

## Icon packs
Install Allow Home Extension Pack and press **Packs → Connect** in Allow Home. The manifest endpoint is `content://com.allowhome.extensionpack.icons/manifest`; image files are served from `content://com.allowhome.extensionpack.icons/assets/<filename>`.

Place images in `extension-pack/src/main/assets/` and map Android package names in `pack.json`:
```json
{
  "id": "my-icons",
  "name": "My Icon Pack",
  "version": 1,
  "format": "package-icon-map",
  "icons": {
    "com.android.chrome": "chrome.png",
    "com.google.android.youtube": "youtube.png"
  }
}
```
Atlas mapping uses an object containing `file`, `x`, `y`, `width` and `height` pixel coordinates. Apps without an override keep their native icons. The provider is read-only and rejects unsafe filenames. Rebuild/reinstall the extension APK after changing assets, then connect again.

The starter pack currently has an empty mapping until real icons are added, so it does not install fake placeholder app icons.

## Permissions and limits
Notification access and Android special permissions require user approval. Restricted permissions are not bypassed. The widget page opens Android's picker but does not host/bind widgets. Backup is currently a basic text export, not a full restore.

## Releases
GitHub Actions builds both APKs and publishes the two APKs plus SHA256 checksums. CI release APKs use debug signing until a private release keystore is configured.
