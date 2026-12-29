<p align="center"><img src="docs/banner.png" alt="TapFetch: Drop a link. Keep the file."></p>

<p align="center"><a href="README.md">Türkçe</a> · <b>English</b></p>

TapFetch is an Android app that saves videos, photos and audio from a link to your **Downloads**
folder. No ads, no accounts, no tracking, and no access to your files.

## Get it

**[Download the latest APK →](https://github.com/beratcemzengin/tapfetch/releases/latest)** (Android 10 or later)

## Use it

- **In the app:** copy a link, open TapFetch, tap **Paste & download**.
- **From another app:** **Share** → **Download with TapFetch**.

## What works

| Link | Works? |
| --- | --- |
| Direct file (`.mp4`, `.jpg`, `.png`, `.webp`, `.mp3` …) | ✅ Right away |
| Link without an extension that opens a media file | ✅ Type is detected |
| Instagram, YouTube and X posts | ⚙️ With a resolver service you connect |
| Ordinary web page | ❌ |
| DRM-protected or inaccessible content | ❌ |

TapFetch doesn't scrape these sites or bypass their protections. It asks the authorized service you
enter in **Settings**; no service is included.

## Resolver service

`POST /resolve` with `{ "url": "…" }` and, if set, `Authorization: Bearer <key>`. Expected response:

```json
{
  "directMediaUrl": "https://cdn.example.com/video.mp4",
  "fileName": "video.mp4",
  "mimeType": "video/mp4",
  "isDrmProtected": false
}
```

`directMediaUrl` (https) and `isDrmProtected` are required. Nothing is downloaded when
`isDrmProtected` is `true` or missing.

## Privacy

The only permission is `INTERNET`. The clipboard is read only when you tap Paste, and the API key is
encrypted with Android Keystore.

## Build

With JDK 17+ and the Android SDK: `./gradlew assembleDebug`. Every push to `main` publishes a new APK.
Builds are signed with a debug key that changes each time, so uninstall the old version first.

Only download content you own or have permission to download.
