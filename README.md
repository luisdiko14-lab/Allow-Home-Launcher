# Allow Home

Two installable Android apps in one Gradle project.

- **Allow Home** — default Home launcher, app drawer, Liquid Glass-inspired interface, search, dock, gestures, settings and extension import.
- **Allow Home Extension Pack** — companion app that exposes its bundled icon assets to the launcher through a read-only ContentProvider.

## Requirements
Android Studio, JDK 17, Android SDK 35. Minimum Android 12 (API 31).

## Build both APKs
```bash
gradle :app:assembleDebug :extension-pack:assembleDebug
```
APK files:
- app/build/outputs/apk/debug/app-debug.apk
- extension-pack/build/outputs/apk/debug/extension-pack-debug.apk

Install both on an Android 12+ device. Open Allow Home, then Settings → Set as default Home to use Android's official Home-role chooser.

## Icon packs
Put your PNG atlas at extension-pack/src/main/assets/icons.png and update pack.json. Build and distribute the Extension Pack APK separately. The companion app exposes a read-only provider at content://com.allowhome.extensionpack.icons/pack.

## Permissions
Normal permissions include INTERNET, VIBRATE and SET_WALLPAPER. Notifications, contacts, calendar and coarse location require runtime user approval. Usage access and notification-listener access are special Android Settings grants. Default-home selection is handled by RoleManager. Android/OEM restricted permissions cannot be silently granted or bypassed.

## Implementation status
The initial project provides the real HOME intent/role flow, launchable-app discovery, app drawer, launcher surface, dock, search, gesture navigation, permission/settings entry points, extension companion APK and CI workflow. Full Android AppWidgetHost binding/resizing, actual per-app PNG atlas mapping, configurable gesture actions, hidden-app management and complete backup/restore are not yet implemented; those need additional feature work and device testing.
