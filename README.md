# Video Downloader

My own Android app to save videos and music from YouTube, Instagram, Facebook, TikTok, X, Reddit and
1000+ other sites. You paste a link (or share it straight from the app you're in) and pick the format and quality.

<p>
  <img src="docs/screenshots/2_home_video.png" width="200">
  <img src="docs/screenshots/3_home_audio_dark.png" width="200">
  <img src="docs/screenshots/4_downloads_dark.png" width="200">
  <img src="docs/screenshots/5_settings.png" width="200">
</p>

## Features

- **Paste or share**: tap *Paste*, or use *Share → Video Downloader* in YouTube, Instagram, Facebook, TikTok or your browser.
- **Video**: MP4, MKV, WebM or MOV, from 144p up to 4K/8K. Each quality shows its approximate size. A *Max compatibility* switch gives H.264 video that plays everywhere.
- **Audio**: MP3, M4A, OPUS, FLAC, WAV or OGG at 96–320 kbps. Covers are added as square album art, and title/artist tags are filled in.
- **Subtitles**: download them on their own (SRT, VTT, ASS, LRC) or put them inside the video. Auto-generated captions work too.
- **Thumbnails**: save the cover image as JPG, PNG or WebP.
- **Playlists**: download a whole playlist into its own folder.
- **Background downloads**: progress shows in a notification, and downloads keep going when you leave the app.
- **Sign-in support**: log in to Instagram, Facebook, TikTok, X or Reddit inside the app so login-only videos work. Logins stay on the phone.
- **Extras**: SponsorBlock (cuts sponsor ads out of YouTube videos), custom yt-dlp options, and a download history with open, share and delete.
- **Looks**: Material You colours, light/dark mode, and a pure-black AMOLED mode.
- **Always fresh**: the download engine (yt-dlp) updates itself once a day, so it keeps working when sites change.

Files are saved to **Internal storage › Download › Video Downloader**. Gallery, Samsung Music and My Files see them right away.

## Install on your phone

1. Download `VideoDownloader-arm64-v8a.apk`. This one is for almost all modern phones, including the Galaxy S24 Ultra.
   You can get it from the [Releases](../../releases) page or from the latest run under the **Actions** tab.
2. Open it. Android asks to allow installs from that app (Chrome or My Files). Allow it and tap **Install**.
3. On first start, the app spends a few seconds unpacking its download engine.

## How it works

The app bundles [yt-dlp](https://github.com/yt-dlp/yt-dlp), Python and FFmpeg for Android through
[youtubedl-android](https://github.com/JunkFood02/youtubedl-android). Everything else is this app's own code:
Kotlin, Jetpack Compose, WorkManager for background downloads, and MediaStore for saving files.

```
app/src/main/java/com/khushu8/videodownloader/
├── engine/      yt-dlp options, link lookup, output parsing, engine updates
├── download/    background worker, notifications, saving to Downloads, history
├── data/        settings and site sign-ins (cookies)
└── ui/          Home, Downloads, Settings and sign-in screens + theme
```

## Build it yourself

Requirements: JDK 17+ and the Android SDK (platform 36).

```bash
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleRelease     # APKs in app/build/outputs/apk/release/
```

To sign release builds with your own key, create `keystore.properties` in the project root. This file is ignored by git.

```properties
storeFile=/path/to/video-downloader-release.jks
storePassword=...
keyAlias=videodownloader
keyPassword=...
```

GitHub Actions builds the APKs on every push. Pushing a tag like `v1.0.0` also publishes a release.
To sign CI builds with the same key (needed so new versions install over old ones), add these repository secrets:
`VD_KEYSTORE_BASE64` (output of `base64 -w0 video-downloader-release.jks`), `VD_KEYSTORE_PASSWORD`,
`VD_KEY_ALIAS` and `VD_KEY_PASSWORD`.

## Use it responsibly

This app is for personal use: your own videos, Creative Commons or public-domain content, and private copies for
yourself. Don't re-upload or share other people's content. Check each site's terms and your local copyright law.
