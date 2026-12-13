<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="Thiravo Logo" width="110" />

# Thiravo

**A minimalist, pure-black OLED offline video player for Android.**

[![License](https://img.shields.io/badge/License-Apache_2.0-black.svg?style=flat-square)](LICENSE)
[![Release](https://img.shields.io/github/v/release/idrisehan/Thiravo?color=black&style=flat-square)](https://github.com/idrisehan/Thiravo/releases)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-black.svg?style=flat-square)](https://github.com/idrisehan/Thiravo/releases)

</div>

---

## Overview

**Thiravo** is an ad-free, open-source local video player designed for distraction-free playback on AMOLED/OLED screens. Built with **Kotlin**, **Jetpack Compose**, **AndroidX Media3**, and **NextLib FFmpeg**, it plays virtually any video container, audio codec, or subtitle track without bloat, telemetry, or internet permissions.

---

## Features

* **Pure-Black OLED Interface:** True `#000000` monochrome dark theme engineered to eliminate glare and save battery on OLED displays.
* **Universal Codec Support:** Powered by AndroidX Media3 and FFmpeg software decoders to handle MKV, MP4, WebM, AVI, MOV, FLV, and uncommon audio streams (AC3, E-AC3, DTS, FLAC, TrueHD).
* **Complete Subtitle Engine:** Supports embedded and external `.srt`, `.ass`/`.ssa`, `.vtt`, and `.sub` tracks with customizable timing sync, font size, and styling.
* **Gesture Playback Controls:** Smooth vertical swipes for brightness and volume, horizontal swipes for frame-accurate seeking, double-tap seek, and long-press speed boost.
* **Audio & Aspect Ratio Tools:** Multi-track audio switcher, playback speed control (`0.25x` – `3.0x`), Picture-in-Picture (PiP), background audio playback, and Fit / Fill / Zoom / Original scaling modes.
* **100% Offline & Private:** Zero ads, zero analytics, and zero network requests—your media stays strictly on your device.

---

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="23%" alt="Library View" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="23%" alt="Video Player" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="23%" alt="Track & Subtitle Selector" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="23%" alt="Settings" />
</p>

---

## Download & Installation

### GitHub Releases (Direct APK)
Download the latest universal APK (`~27 MB`, supporting both `arm64-v8a` and `armeabi-v7a`) from the [**Releases**](https://github.com/idrisehan/Thiravo/releases/latest) page.

### F-Droid
Official F-Droid inclusion is currently in review ([`rfp#5007`](https://gitlab.com/fdroid/rfp/-/work_items/5007)).

---

## Tech Stack

* **Language:** Kotlin
* **UI Toolkit:** Jetpack Compose (Material 3 monochrome theme)
* **Media Engine:** AndroidX Media3 (`ExoPlayer`) + NextLib FFmpeg extensions
* **Architecture:** Clean single-activity MVVM with hardware + software fallback decoding

---

## Building from Source

```bash
git clone [https://github.com/idrisehan/Thiravo.git](https://github.com/idrisehan/Thiravo.git)
cd Thiravo
./gradlew assembleRelease
```

The compiled universal release APK will be generated at:
`app/build/outputs/apk/release/app-release.apk`

---

## License

Thiravo is free and open-source software licensed under the **Apache License 2.0**. See the [LICENSE](LICENSE) file for details.
