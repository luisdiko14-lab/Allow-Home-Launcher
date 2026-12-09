# Allow Home

Three Android apps in one Gradle project.

- **Allow Home** — Android Home launcher with native app icons, favourites, searchable app drawer, hidden-app management, gesture navigation and notification center.
- **Allow Home Extension Pack 1** — companion icon provider that exposes a read-only icon manifest and PNG assets.
- **Allow Home Manager · Extension Pack 2** — original Liquid Glass extension workspace with package creation, JSON manifest editing, local/HTTPS import, validation, preview, ZIP export, asset library and permission/battery controls.

## Build

Android Studio, JDK 17, Android SDK 35. Minimum Android 12 (API 31).

```bash
gradle --no-daemon :app:assembleDebug :extension-pack:assembleDebug :manager-pack:assembleDebug
```

APKs:
- `app/build/outputs/apk/debug/app-debug.apk`
- `extension-pack/build/outputs/apk/debug/extension-pack-debug.apk`
- `manager-pack/build/outputs/apk/debug/manager-pack-debug.apk`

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

All three apps expose a user-initiated Android battery-optimization exemption request. Allow Home and Extension Pack 1 include a **Background activity** action; Manager Pack 2 has its own request and shortcuts to open the other apps. Android requires each package to request its own exemption and the user to approve it. No app can silently grant permissions or guarantee that Android will keep a process alive. Extension Pack 1's provider is started by Android on demand, and Allow Home is started as the default Home app after boot.

Manager requests notification and media permissions only where relevant. It does not request contacts, location, camera, microphone or phone permissions because they are not needed for extension packaging. Android's document picker is used for file imports.

## Extension Pack 1

Install Allow Home Extension Pack 1 and press **Packs → Connect** in Allow Home. The manifest endpoint is `content://com.allowhome.extensionpack.icons/manifest`; image files are served from `content://com.allowhome.extensionpack.icons/assets/<filename>`.

Place images in `extension-pack/src/main/assets/` and map Android package names in `pack.json`. Atlas mappings use an object containing `file`, `x`, `y`, `width` and `height` pixel coordinates. Apps without an override keep their native icons.

## Releases

GitHub Actions builds all three APKs and publishes them with SHA256 checksums. CI release APKs use debug signing until a private release keystore is configured.
