# Thiravo

A minimalist, 100% offline local video player for Android built with Kotlin, Jetpack Compose, AndroidX Media3, and NextLib FFmpeg—designed for pure `#000000` OLED dark screens with zero trackers or visual clutter.

## Features

- **Pure OLED Monochrome UI:** `#000000` background, `#121212` grouped surfaces, borderless controls, and compact floating drawers that keep the video visible.
- **Universal Codec & Subtitle Support:** Hardware and FFmpeg software decoding for MKV, MP4, HEVC (10-bit), AV1, VP9, Dolby Vision, AC3, E-AC3, DTS, TrueHD, FLAC, and embedded or external `.srt`, `.ass`/`.ssa`, and `.vtt` subtitles.
- **Smart Orientation & Gestures:** Automatic landscape/portrait video matching, vertical brightness (persisted per player) and volume swipes, horizontal seek scrubbing, double-tap skip, long-press speed boost, and pinch-to-zoom with 2D pan.
- **Audio & Subtitle Controls:** Live track switching, external subtitle picker, millisecond sync offset (`-500ms` / `+500ms`), customizable subtitle scale/position/backing, and up to 200% dialogue volume boost.
- **Playback Utilities:** Variable playback speed (`0.25x`–`3.0x`), frame-by-frame stepping, A-B loop, sleep timer, background audio playback, and Picture-in-Picture (PiP).
- **Privacy First:** Zero internet permissions, zero analytics, and zero ads.

## Screenshots

| Home Library | Video Player | Settings |
| :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="240" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="240" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="240" /> |

## Building from Source

```bash
git clone [https://github.com/YOUR_USERNAME/Thiravo.git](https://github.com/YOUR_USERNAME/Thiravo.git)
cd Thiravo
./gradlew assembleRelease