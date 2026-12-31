<div align="center">

# 📶 krfr

### SIM 卡国家码与运营商配置工具 · Shizuku · 无线调试 · 可选 Root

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

### 📥 下载

> 点击下方按钮，从官网下载页或 GitHub Releases 获取最新版本

<div align="center">

### [🌐 前往官网下载页下载](https://taiai.asia/krfr.html)

### [🚀 前往 GitHub Releases 下载](https://github.com/kinsonstudio/krfr/releases/latest)

</div>

### ✨ 功能亮点

| | 功能 | 说明 |
|---|---|---|
| 🧰 | **TikTok 工具箱** | 官方版配置页左上角新增 TikTok 工具箱，手动检查网络登录、DNS、HTTPS 和网页响应。 检查网页连接，打开 TikTok 应用信息。网页可访问不代表视频一定能播放。 |
| 🌍 | **国家码修改** | 修改 SIM 卡国家 ISO 码与运营商名称，双卡独立覆盖，支持自定义值 |
| 📡 | **SIM 实时状态** | 每张卡的网络类型、信号强度、MCC/MNC、国家/地区、漫游状态、ICCID（脱敏）实时可查 |
| ⚡ | **快捷方案** | 18 个常用「国家码 + 运营商」组合，选定 SIM 一键应用 |
| 💾 | **备份与恢复** | 当前所有卡槽的覆盖配置导出为 JSON，换机 / 重装后一键恢复 |
| 🎨 | **个性化** | **液态玻璃 / MIUI / 原生**界面一键切换、4 套配色主题、明暗模式、上传图片作为应用背景 |
| 🪪 | **SIM 显示名** | 可修改每张 SIM 卡的显示名（状态栏卡名），支持一键还原默认 |
| 🌐 | **三语界面** | 英文 / 简体中文 / 繁體中文，全部界面文字本地化，首次进入自动匹配系统语言 |
| 🔄 | **检查更新** | 内置更新检测，优先走国内服务器（GitHub API 自动兜底） |

> **v2.7.0** 按地区和运营商自动匹配 MCC/MNC，共 79 个预设。未选目标时默认美国 T-Mobile（310260）。自定义名称无法匹配时可继续普通覆盖。
>
> 官方版在 Android 10 及以上可通过 Shizuku 尝试进阶覆盖，Android 11 及以上也可用内置无线调试。保留 Root 选项。设备可能拒绝写入，真机兼容性待验证。
>
> SIM 状态页保留 MNC 前导零。系统读数和订阅记录不同时分别显示。双卡会逐卡备份和回读。
>
> 进阶覆盖可能影响通话、短信、移动数据和 Carrier ID。换卡或卸载前请先还原，免 Root 还原后可能需要重启。通过 Root 写入的配置需要 Root 还原。

<p align="center">
  <img src="docs/krfr-240-wireless.png" width="245" alt="krfr 2.4.0 · Wireless debugging" />
  <img src="docs/krfr-240-dark.png" width="245" alt="krfr 2.4.0 · Dark mode" />
</p>

### 📱 （旧版界面）应用截图

<div align="center">

<img src="docs/krfr-screen-1.jpg" width="280" alt="krfr 配置页：双卡独立配置国家码与运营商" style="border-radius: 34px; border: 9px solid #23262a; box-shadow: 0 18px 40px rgba(20, 32, 28, 0.28);" />

<br/>

*配置页 · 双卡独立配置国家码与运营商（SIM1 中国广电 / SIM2 中国移动）*

</div>

### 🚀 快速开始

1. 安装 krfr。已安装 Shizuku 的用户可先启动它，按提示授权。优先使用 Shizuku，Android 11 及以上支持无线调试。已 Root 设备可主动授权。
2. Android 11 及以上可直接使用内置无线调试。连接可信 Wi-Fi。已配对的设备只需开启无线调试，返回 krfr 即可自动重连。首次配对请点「开始查找本机」，允许通知。
3. 进入开发者选项，开启「无线调试」，点「使用配对码配对设备」，在 krfr 通知中输入系统显示的六位配对码。
4. 若未自动发现，请分屏保留配对弹窗，手动填写弹窗中的端口和配对码。已配对重连时，使用无线调试主页的连接端口。
5. 连接后选择 SIM 卡，保存后核对回读结果。如需撤销调试权限，请在系统的已配对设备中取消 krfr 配对。

### 🧩 版本说明

| 版本 | 包名 | 分发方式 | 说明 |
|---|---|---|---|
| **官方版** | `com.github.krfr` | GitHub Releases · [官网](https://taiai.asia/krfr.html) | 完整功能，液态玻璃界面 |
| **开源版** | `com.github.krfr.oss` | 由本仓库自行构建 | 功能裁剪，仅原生界面；启动时提示前往官方版 |

本仓库的代码可构建出两个 flavor，**自行构建默认得到开源版**；GitHub Releases 上发布的是官方版。

```bash
./gradlew :app:assembleOssRelease       # 开源版 → app/build/outputs/apk/oss/release/
./gradlew :app:assembleOfficialRelease  # 官方版 → app/build/outputs/apk/official/release/
```

### 🛠 从源码构建

**环境要求：** Android Studio（Koala 或更新）· **JDK 17**（Gradle 8.9 不支持 JDK 25）· Android SDK

```bash
cd krfr
export JAVA_HOME=$HOME/jdk17/Contents/Home
./gradlew :app:assembleOfficialRelease
```

APK 输出：`app/build/outputs/apk/official/release/app-official-release.apk`

> 若环境存在 `ANDROID_SDK_ROOT` 且指向错误路径，先 `unset ANDROID_SDK_ROOT`，避免与 `ANDROID_HOME` 冲突。

### 📁 项目结构

```
app/src/main/java/com/github/krfr/
├── data/          # 预设数据：国家码、运营商、快捷方案、设置持久化
├── manager/       # 核心逻辑：CarrierConfig 覆盖、SIM 状态读取、备份恢复、更新检测
├── ui/
│   ├── components/  # 公共组件（渐变页头、状态徽章、结果横幅等）
│   ├── screens/     # 配置 / SIM 状态 / 快捷方案 / 设置 / 关于 / 个性化
│   ├── theme/       # 主题色板与切换
│   └── MainScaffold.kt  # 底部导航容器
└── MainActivity.kt
```

### 🧩 技术栈

- **Kotlin + Jetpack Compose**（Material 3）
- **Shizuku**（`rikka.shizuku:api:13.1.5`）+ HiddenApiBypass
- [libadb-android 3.1.1](https://github.com/MuntashirAkon/libadb-android/tree/3.1.1) · [Wireless debugging dependencies](app/src/main/assets/wireless-notices.txt)
- 包名 `com.github.krfr` · 最新版本 **v2.7.0**
- minSdk 26 / targetSdk 35 / compileSdk 37

### 📄 许可证

本项目基于 **[Ackites/Nrfr](https://github.com/Ackites/Nrfr)** 开发，遵循 **Apache-2.0** 许可证。

上游许可证：[Ackites/Nrfr LICENSE](https://github.com/Ackites/Nrfr/blob/master/LICENSE)

### ⚠️ 免责声明

本工具仅供学习研究。修改运营商配置可能影响网络、漫游与区域识别，请自行承担使用风险。

---

<div align="center">

**Made by [KinsonStudio](https://github.com/kinsonstudio)** · 基於 Nrfr 開源 · Apache-2.0

</div>
