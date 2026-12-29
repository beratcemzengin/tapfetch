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
| YouTube videos and Shorts | ✅ Up to 1080p, with sound |
| Instagram Reels and video posts | ✅ If public |
| X (Twitter) videos | ✅ If public |
| Other sites [supported by yt-dlp](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md) | 🟡 Varies by site |
| Direct file (`.mp4`, `.jpg`, `.png`, `.mp3` …) | ✅ Right away |
| Photos on Instagram and X | ❌ Videos only |
| Private, sign-in-only or DRM-protected content | ❌ |

Sites change often and sometimes ask for a bot check. TapFetch doesn't try to get around it; try
again later or on another network. You can switch apps during a long download, but don't swipe
TapFetch away until it finishes.

## Resolver service (optional)

TapFetch works without one. If you enter your own, Instagram, YouTube and X links go to it instead of
being opened on your phone.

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

The only permission is `INTERNET`. The clipboard is read only when you tap Paste. Links are opened
directly from your phone, with no TapFetch server in between, no sign-in and no cookies. yt-dlp
updates itself from its GitHub page once a day.

## Build

With JDK 17+ and the Android SDK: `./gradlew assembleDebug` (add `-PemulatorAbi` for an emulator).
Every push to `main` publishes a new APK. Builds are signed with a debug key that changes each time,
so uninstall the old version first.

## Responsible use and license

Only download content you own or have permission to download, and follow each site's terms. TapFetch
is not affiliated with these companies. Licensed under [GPL-3.0](LICENSE); built on
[youtubedl-android](https://github.com/yausername/youtubedl-android) and
[yt-dlp](https://github.com/yt-dlp/yt-dlp).
