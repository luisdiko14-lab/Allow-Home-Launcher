# Allow Home

Four Android apps in one Gradle project.

- **Allow Home** — Android Home launcher with native app icons, favourites, searchable app drawer, hidden-app management, gesture navigation and notification center.
- **Allow Home Extension Pack 1** — companion icon provider that exposes a read-only icon manifest and PNG assets.
- **Allow Home Manager · Extension Pack 2** — original Liquid Glass extension workspace with package creation, JSON manifest editing, local/HTTPS import, validation, preview, ZIP export, asset library and permission/battery controls.
- **Allow Extension Pack 3 Ultra** — Android settings control center with 20 user-selectable tweaks, explicit Modify system settings access, optional limited Device Admin (lock-screen only), battery-optimization request, visible background service and Wireless debugging pairing-code helper.

## Build

Android Studio, JDK 17, Android SDK 35. Minimum Android 12 (API 31).

```bash
gradle --no-daemon :app:assembleDebug :extension-pack:assembleDebug :manager-pack:assembleDebug :ultra-pack:assembleDebug
```

APKs:
- `app/build/outputs/apk/debug/app-debug.apk`
- `extension-pack/build/outputs/apk/debug/extension-pack-debug.apk`
- `manager-pack/build/outputs/apk/debug/manager-pack-debug.apk`
- `ultra-pack/build/outputs/apk/debug/ultra-pack-debug.apk`

## Allow Extension Pack 3 Ultra

Pack 3 Ultra contains 20 selectable Android tweaks: manual brightness presets, screen timeout presets, font scaling, auto-rotate, haptic feedback, UI sounds, touch indicators, keep-awake-while-charging and 0.5× animation scales. Select the desired changes and press **Apply Tweaks**. Most settings use Android's user-approved Modify system settings access.

The last two advanced tweaks write Android global secure settings. Android does not provide a normal permission dialog for `WRITE_SECURE_SETTINGS`; grant it only from a trusted ADB session:

```bash
adb shell pm grant com.allowhome.ultrapack android.permission.WRITE_SECURE_SETTINGS
```

### Device administrator

The optional Device Admin receiver requests only the `force-lock` policy. It is used only when the user presses **Lock screen now**. It does not request wipe-data, lock-task, password reset or device-owner privileges. Disable it in Android's Device admin apps settings whenever you want.

### Background behavior

The user can request exemption from battery optimization and start/stop a visible foreground service with an ongoing notification. Android and device manufacturers can still stop background processes; this app cannot promise 24/7 uptime or silently override system power management. The service is opt-in and is not started automatically.

### Wireless debugging helper

Press **Check for Wireless debugging** to open Android Developer options and post a notification containing a six-digit Remote Input field. Enter the pairing code shown by Android. The code is stored locally in the app's private preferences and is not uploaded. Enter the pairing address shown by Android in the app to copy an `adb pair IP:PORT CODE` command for a separate trusted computer.

A normal third-party app cannot read Android's protected pairing dialog, enable Wireless debugging, or perform the ADB pairing itself. The helper does not bypass Android's pairing confirmation or execute shell commands. After pairing from a trusted computer, grant advanced secure-settings access using the command above.

## Manager Pack 2

The manager includes a hosted starter catalog served from manager-pack/store/index.json in this repository, plus GitHub repository search, direct HTTPS imports and local JSON/ZIP/asset imports. The catalog currently ships starter manifests for icon packs, themes, wallpapers, widgets, launcher-feature metadata, layouts and sounds; add entries to the index to publish more templates. The manager packages all of these categories as data-only extensions. Manifest validation checks id/name/version and confirms referenced icon assets exist. Studio previews the selected package, imports assets, removes the active package, and can activate an updated package. Export creates an `.ahx` ZIP archive containing `manifest.json` and assets.

Manager Pack 2 exposes a read-only provider at `content://com.allowhome.managerpack.extensions`. After activating a package in Manager Pack 2, open Allow Home → Packs → Manager Pack 2 → Connect to load its icon mappings. Example manifest:

```json
{
  "id": "my-icons",
  "name": "My Icon Pack",
  "version": 1,
  "format": "package-icon-map",
  "icons": {
    "com.android.chrome": "chrome.png"
  },
  "assets": ["chrome.png"]
}
```

**Integration note:** the current launcher consumes package-name/PNG icon mappings. Other asset types are preserved in extension packages but are not yet applied by the launcher itself; they need corresponding host-launcher features.

## Background permissions

Allow Home and Extension Pack 1 include user-initiated battery-optimization exemption requests. Each app must request its own exemption and the user must approve it. Android does not guarantee that an app process will remain alive continuously.

## Extension Pack 1

Install Allow Home Extension Pack 1 and press **Packs → Connect** in Allow Home. The manifest endpoint is `content://com.allowhome.extensionpack.icons/manifest`; image files are served from `content://com.allowhome.extensionpack.icons/assets/<filename>`.

Place images in `extension-pack/src/main/assets/` and map Android package names in `pack.json`. Atlas mappings use an object containing `file`, `x`, `y`, `width` and `height` pixel coordinates. Apps without an override keep their native icons.

## Releases

GitHub Actions builds all four APKs and publishes them with SHA256 checksums. CI release APKs use debug signing until a private release keystore is configured.
