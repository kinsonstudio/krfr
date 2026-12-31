<div align="center">

# 📶 krfr

### SIM Country & Carrier Configuration Tool · Shizuku · Wireless debugging · Optional root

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
| 🌍 | **Country code override** | Change SIM card country ISO code and carrier name, per-SIM independent override with custom values |
| 📡 | **Live SIM Status** | Network type, signal strength, MCC/MNC, country/region, roaming state, masked ICCID for every SIM in real time |
| ⚡ | **Quick Presets** | 18 common "country code + carrier" combos, apply to any SIM with one tap |
| 💾 | **Backup & Restore** | Export all override configs as JSON; restore after switching devices or reinstalling |
| 🎨 | **Personalize** | **Liquid Glass / MIUI / Native** interface switch, 4 color themes, light & dark modes, upload your own background image |
| 🪪 | **SIM Display Name** | Edit each SIM's display name (status bar card name) with one-tap restore to default |
| 🌐 | **Trilingual UI** | English / 简体中文 / 繁體中文 — all interface texts localized; auto-matches system language on first launch |
| 🔄 | **Update Check** | Built-in update checker backed by a fast domestic server (GitHub API as fallback) |

> **v2.7.0** krfr matches MCC/MNC automatically for 79 carrier presets. An empty selection defaults to T-Mobile USA (310260). Standard mode remains available for unmatched custom names.
>
> The official build can request advanced overrides via Shizuku on Android 10+ or wireless debugging on Android 11+. Root remains optional. Devices may reject requests. Physical device compatibility is unverified.
>
> SIM status preserves leading zeros in MNCs and shows both system and subscription values when they differ. Each SIM has its own backup and readback.
>
> Advanced changes can affect calls, messages, mobile data and Carrier ID. Reset before swapping SIMs or uninstalling. A reboot may be needed after a non-root reset. Changes made with root require root to restore.

<p align="center">
  <img src="docs/krfr-240-wireless.png" width="245" alt="krfr 2.4.0 · Wireless debugging" />
  <img src="docs/krfr-240-dark.png" width="245" alt="krfr 2.4.0 · Dark mode" />
</p>

### 📱 (Previous interface) Screenshots

<div align="center">

<img src="docs/krfr-screen-en.jpg" width="280" alt="krfr config screen (English): per-SIM independent MCC/MNC and carrier override" style="border-radius: 34px; border: 9px solid #23262a; box-shadow: 0 18px 40px rgba(20, 32, 28, 0.28);" />

<br/>

*Config screen · per-SIM independent country code & carrier override (SIM1 China Broadnet / SIM2 China Mobile)*

</div>

### 🚀 Quick Start

1. Install krfr. If Shizuku is installed, start it and grant access when prompted. Use Shizuku, wireless debugging on Android 11+, or root on a rooted device.
2. On Android 11+, connect to trusted Wi-Fi. If already paired, enable Wireless debugging and return to krfr for automatic reconnection. For first-time pairing, follow these steps. Tap **Find this phone** and allow notifications.
3. In Developer options, enable Wireless debugging. Tap **Pair device with pairing code** and enter the six digits in the krfr notification.
4. If necessary, use split screen to enter the port and code from the pairing dialog. For subsequent connections use the port on the main Wireless debugging page.
5. Once connected, select a SIM and verify the saved values. To revoke debugging access, forget krfr in the system pairing list.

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
- **Shizuku** (`rikka.shizuku:api:13.1.5`) + HiddenApiBypass
- [libadb-android 3.1.1](https://github.com/MuntashirAkon/libadb-android/tree/3.1.1) · [Wireless debugging dependencies](app/src/main/assets/wireless-notices.txt)
- Package `com.github.krfr` · Latest version **v2.7.0**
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
