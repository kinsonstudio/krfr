<div align="center">

# 📶 krfr

### SIM Country & Carrier Configuration Tool · No Root · Powered by Shizuku

<img src="docs/krfr-icon-preview.png" width="96" alt="krfr logo" />

[![Release](https://img.shields.io/github/v/release/kinsonstudio/krfr?label=Latest&color=2F6B5E)](https://github.com/kinsonstudio/krfr/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/kinsonstudio/krfr/total?label=Downloads&color=8A7A3C)](https://github.com/kinsonstudio/krfr/releases)
[![License](https://img.shields.io/badge/License-Apache--2.0-2F6B5E)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%208%2B-2F6B5E)](https://github.com/kinsonstudio/krfr)
[![Shizuku](https://img.shields.io/badge/Powered%20by-Shizuku-8A7A3C)](https://github.com/RikkaApps/Shizuku)

</div>

<div align="center">

**🌐 [English](./README.md) | [简体中文](./README.zh-CN.md) | [繁體中文](./README.zh-TW.md)**

</div>

---

### 📥 Download

> Tap a button below to get the latest version from the official download page or GitHub Releases

<div align="center">

### [🌐 Go to Official Download Page](https://taiai.asia/krfr.html)

### [🚀 Go to GitHub Releases](https://github.com/kinsonstudio/krfr/releases/latest)

</div>

### ✨ Features

| | Feature | Description |
|---|---|---|
| 🧰 | **TikTok toolbox** | The official build adds a TikTok toolbox at the top left of Configuration. Check network sign-in, DNS, HTTPS and website responses on demand. Check connectivity from krfr and open TikTok app settings. Website access does not guarantee playback. |
| 🌍 | **Country code override** | Change SIM card country ISO code and carrier name via Shizuku, per-SIM independent override with custom values |
| 📡 | **Live SIM Status** | Network type, signal strength, MCC/MNC, country/region, roaming state, masked ICCID for every SIM in real time |
| ⚡ | **Quick Presets** | 18 common "country code + carrier" combos, apply to any SIM with one tap |
| 💾 | **Backup & Restore** | Export all override configs as JSON; restore after switching devices or reinstalling |
| 🎨 | **Personalize** | **Liquid Glass / MIUI / Native** interface switch, 4 color themes, light & dark modes, upload your own background image |
| 🪪 | **SIM Display Name** | Edit each SIM's display name (status bar card name) with one-tap restore to default |
| 🌐 | **Trilingual UI** | English / 简体中文 / 繁體中文 — all interface texts localized; auto-matches system language on first launch |
| 🔄 | **Update Check** | Built-in update checker backed by a fast domestic server (GitHub API as fallback) |

> **v2.3.0** Restored the v2.1.0 liquid glass tab bar with its original lens, press magnification, drag and spring motion. Auto apply in the official build uses the target shown for the selected SIM. With no region or carrier selected it offers JP and NTT docomo. Tap to apply the region, carrier and SIM label. Manual runs check remaining fields even above 80 and report actual readback. SIM status now comes from the selected slot. The underlying SIM identity and network stay unchanged.

<p align="center">
  <img src="docs/krfr-230-config.png" width="245" alt="krfr 2.3.0 · SIM" />
  <img src="docs/krfr-230-night.png" width="245" alt="krfr 2.3.0 · Dark mode" />
</p>

### 📱 (Previous interface) Screenshots

<div align="center">

<img src="docs/krfr-screen-en.jpg" width="280" alt="krfr config screen (English): per-SIM independent MCC/MNC and carrier override" style="border-radius: 34px; border: 9px solid #23262a; box-shadow: 0 18px 40px rgba(20, 32, 28, 0.28);" />

<br/>

*Config screen · per-SIM independent country code & carrier override (SIM1 China Broadnet / SIM2 China Mobile)*

</div>

### 🚀 Quick Start

1. Install and activate **[Shizuku](https://github.com/RikkaApps/Shizuku)** (via wireless debugging or ADB)
2. Download and install the krfr APK (allow "install unknown apps")
3. Open krfr, pick your language (auto-matched to system, English default), then follow the wizard to grant Shizuku permission
4. Select a SIM → change country ISO or carrier name → save
5. Reboot the device or wait for the config to take effect

### 🧩 Editions

| Edition | Package | Distribution | Notes |
|---|---|---|---|
| **Official** | `com.github.krfr` | GitHub Releases · [taiai.asia](https://taiai.asia/krfr.html) | Full feature set, Liquid Glass UI |
| **Open source** | `com.github.krfr.oss` | Built from this repository | Trimmed feature set, native UI only; shows a notice pointing to the official build |

The code in this repository builds both flavors. The **open-source flavor is the default for self-builds**; the official build is what is published on GitHub Releases.

```bash
./gradlew :app:assembleOssRelease       # open-source edition  → app/build/outputs/apk/oss/release/
./gradlew :app:assembleOfficialRelease  # official edition     → app/build/outputs/apk/official/release/
```

### 🛠 Build from Source

**Requirements:** Android Studio (Koala or newer) · **JDK 17** (Gradle 8.9 does not support JDK 25) · Android SDK

```bash
cd krfr
export JAVA_HOME=$HOME/jdk17/Contents/Home
./gradlew :app:assembleOfficialRelease
```

APK output: `app/build/outputs/apk/official/release/app-official-release.apk`

> If `ANDROID_SDK_ROOT` points to a wrong path, run `unset ANDROID_SDK_ROOT` first to avoid conflicts with `ANDROID_HOME`.

### 📁 Project Structure

```
app/src/main/java/com/github/krfr/
├── data/          # Preset data: country codes, carriers, quick presets, settings persistence
├── manager/       # Core logic: CarrierConfig override, SIM status, backup/restore, update check
├── ui/
│   ├── components/  # Shared components (gradient headers, status badges, result banners…)
│   ├── screens/     # Config / SIM status / Quick presets / Settings / About / Personalize
│   ├── theme/       # Theme palettes & switching
│   └── MainScaffold.kt  # Bottom navigation container
└── MainActivity.kt
```

### 🧩 Tech Stack

- **Kotlin + Jetpack Compose** (Material 3)
- **Shizuku** (`rikka.shizuku:api:13.1.5`) + HiddenApiBypass, fully rootless
- Package `com.github.krfr` · Latest version **v2.3.0**
- minSdk 26 / targetSdk 35 / compileSdk 37

### 📄 License

This project is developed based on **[Ackites/Nrfr](https://github.com/Ackites/Nrfr)** under the **Apache-2.0** license.

Upstream license: [Ackites/Nrfr LICENSE](https://github.com/Ackites/Nrfr/blob/master/LICENSE)

### ⚠️ Disclaimer

This tool is for learning and research purposes only. Modifying carrier configuration may affect network, roaming and region detection. Use at your own risk.

---

<div align="center">

**Made by [KinsonStudio](https://github.com/kinsonstudio)** · 基於 Nrfr 開源 · Apache-2.0

</div>
