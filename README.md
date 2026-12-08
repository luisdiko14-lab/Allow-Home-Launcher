# Allow Home

Two installable Android apps in one Gradle project.

- **Allow Home** — default Home launcher, app drawer, Liquid Glass-inspired interface, search, dock, gestures, notification center and permissions controls.
- **Allow Home Extension Pack** — companion app that exposes its bundled icon assets to the launcher through a read-only ContentProvider.

## Requirements

Android Studio, JDK 17, Android SDK 35. Minimum Android 12 (API 31).

## Build both APKs

```bash
gradle --no-daemon :app:assembleDebug :extension-pack:assembleDebug
```

APK files:
- `app/build/outputs/apk/debug/app-debug.apk`
- `extension-pack/build/outputs/apk/debug/extension-pack-debug.apk`

Install both on an Android 12+ device. Open Allow Home, then Settings → Set as default Home to use Android's official Home-role chooser.

## Notification center

The notification center has four local categories:

1. **Errors** — errors reported by Allow Home and notifications explicitly categorized by Android as errors.
2. **Allow Home** — notifications posted by the launcher itself.
3. **Your Apps** — notifications from other installed apps.
4. **System & More** — Android/system notifications.

Enable **Notification access** in Android Settings to receive notifications from other apps. Android requires the user to grant this special access manually. Notification preview content is kept in the app process memory only and is not uploaded or persisted by this feature.

## Permissions and startup

The launcher offers optional runtime permissions for camera, microphone, contacts, calendar, location, media, phone state, nearby Wi-Fi and Bluetooth. It also links to Android's special-access screens for notification access, usage access, overlays and modifying system settings.

Permissions are never silently granted. Android/OEM restricted permissions cannot be bypassed by an ordinary app; the user must approve supported permissions in Android's own screens.

For startup, select **Allow Home** as the default Home app. Android automatically starts the selected Home app after reboot. The boot receiver performs lightweight initialization only and does not attempt a restricted background Activity launch.

## Icon packs

Put your PNG atlas at `extension-pack/src/main/assets/icons.png` and update `pack.json`. Build and distribute the Extension Pack APK separately. The companion app exposes a read-only provider at `content://com.allowhome.extensionpack.icons/pack`.

## CI and releases

GitHub Actions builds both debug and release APKs. The release workflow uploads:
- `Allow-Home.apk`
- `Allow-Home-Extension-Pack.apk`
- `SHA256SUMS.txt`

The release APKs currently use the Android debug signing configuration for CI testing. Configure a private release keystore in repository Actions secrets before publishing production builds.

## Implementation status

The project includes the Home-role flow, app discovery, app drawer, launcher UI, notification-listener integration, four notification filters, optional runtime/special permission entry points, reboot initialization, extension companion APK and CI workflows. Full Android AppWidgetHost binding/resizing, actual per-app PNG atlas mapping, configurable gesture actions, hidden-app management and complete backup/restore still need additional feature work and device testing.
