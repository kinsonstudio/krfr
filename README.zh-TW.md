<div align="center">

# 📶 krfr

### SIM 卡國家碼與電訊商配置工具 · Shizuku · 無線偵錯 · 可選 Root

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

### 📥 下載

> 點擊下方按鈕，從官網下載頁或 GitHub Releases 取得最新版本

<div align="center">

### [🌐 前往官網下載頁下載](https://taiai.asia/krfr.html)

### [🚀 前往 GitHub Releases 下載](https://github.com/kinsonstudio/krfr/releases/latest)

</div>

### ✨ 功能亮點

| | 功能 | 說明 |
|---|---|---|
| 🧰 | **TikTok 工具箱** | 官方版設定頁左上角新增 TikTok 工具箱，手動檢查網路登入、DNS、HTTPS 和網頁回應。 檢查網頁連線，開啟 TikTok 應用程式資訊。可存取網頁不代表影片一定能播放。 |
| 🌍 | **國家碼修改** | 修改 SIM 卡國家 ISO 碼與電訊商名稱，雙卡獨立覆蓋，支援自訂值 |
| 📡 | **SIM 實時狀態** | 每張卡的網絡類型、訊號強度、MCC/MNC、國家/地區、漫遊狀態、ICCID（脫敏）實時可查 |
| ⚡ | **快捷方案** | 18 個常用「國家碼 + 電訊商」組合，選定 SIM 一鍵套用 |
| 💾 | **備份與還原** | 當前所有卡槽的覆蓋配置匯出為 JSON，換機 / 重裝後一鍵還原 |
| 🎨 | **個人化** | **液態玻璃 / MIUI / 原生**介面一鍵切換、4 套配色主題、深淺色模式、上傳圖片作為應用程式背景 |
| 🪪 | **SIM 顯示名稱** | 可修改每張 SIM 卡的顯示名稱（狀態欄卡名），支援一鍵還原預設 |
| 🌐 | **三語介面** | 英文 / 简体中文 / 繁體中文，全部介面文字本地化，首次進入自動匹配系統語言 |
| 🔄 | **檢查更新** | 內建更新檢測，優先走國內伺服器（GitHub API 自動兜底） |

> **v2.7.0** 依地區和電訊商自動配對 MCC/MNC，共 79 個預設。未選目標時預設使用美國 T-Mobile（310260）。自訂名稱無法配對時可繼續一般覆寫。
>
> 官方版在 Android 10 以上可透過 Shizuku 嘗試進階覆寫，Android 11 以上也可用內建無線偵錯。保留 Root 選項。裝置可能拒絕寫入，實機相容性待驗證。
>
> SIM 狀態頁保留 MNC 開頭的零。系統讀值和訂閱記錄不同時分開顯示。雙卡會逐卡備份和讀取確認。
>
> 進階覆寫可能影響通話、簡訊、行動數據和 Carrier ID。換卡或解除安裝前請先還原，免 Root 還原後可能需要重新啟動。透過 Root 寫入的設定需要 Root 還原。

<p align="center">
  <img src="docs/krfr-240-wireless.png" width="245" alt="krfr 2.4.0 · Wireless debugging" />
  <img src="docs/krfr-240-dark.png" width="245" alt="krfr 2.4.0 · Dark mode" />
</p>

### 📱 （舊版介面）應用截圖

<div align="center">

<img src="docs/krfr-screen-zhTW.jpg" width="280" alt="krfr 配置頁（繁體）：雙卡獨立配置國家碼與電訊商" style="border-radius: 34px; border: 9px solid #23262a; box-shadow: 0 18px 40px rgba(20, 32, 28, 0.28);" />

<br/>

*配置頁 · 雙卡獨立配置國家碼與電訊商（SIM1 中國廣電 / SIM2 中國移動）*

</div>

### 🚀 快速開始

1. 安裝 krfr。若已安裝 Shizuku，請先啟動並依提示授權。優先使用 Shizuku，Android 11 以上支援無線偵錯。已 Root 裝置可主動授權。
2. Android 11 以上可直接使用內建無線偵錯。連上可信任的 Wi-Fi。已配對的裝置只需開啟無線偵錯，返回 krfr 即可自動重新連線。首次配對請點選「開始尋找本機」並允許通知。
3. 在開發人員選項啟用「無線偵錯」，選擇「使用配對碼配對裝置」，在 krfr 通知中輸入系統顯示的六位配對碼。
4. 若未自動找到裝置，請分割畫面保留配對視窗，手動輸入視窗中的連接埠及配對碼。已配對時，請使用無線偵錯首頁的連線埠重新連線。
5. 連線後選擇 SIM 卡，儲存後核對讀取結果。如需撤銷偵錯權限，請在系統的已配對裝置中取消 krfr 配對。

### 🧩 版本說明

| 版本 | 套件名稱 | 發佈方式 | 說明 |
|---|---|---|---|
| **官方版** | `com.github.krfr` | GitHub Releases · [官網](https://taiai.asia/krfr.html) | 完整功能，液態玻璃介面 |
| **開源版** | `com.github.krfr.oss` | 由本倉庫自行建置 | 功能裁剪，僅原生介面；啟動時提示前往官方版 |

本倉庫的程式碼可建置出兩個 flavor，**自行建置預設得到開源版**；GitHub Releases 上發佈的是官方版。

```bash
./gradlew :app:assembleOssRelease       # 開源版 → app/build/outputs/apk/oss/release/
./gradlew :app:assembleOfficialRelease  # 官方版 → app/build/outputs/apk/official/release/
```

### 🛠 從原始碼建置

**環境要求：** Android Studio（Koala 或更新）· **JDK 17**（Gradle 8.9 不支援 JDK 25）· Android SDK

```bash
cd krfr
export JAVA_HOME=$HOME/jdk17/Contents/Home
./gradlew :app:assembleOfficialRelease
```

APK 輸出：`app/build/outputs/apk/official/release/app-official-release.apk`

> 若環境存在 `ANDROID_SDK_ROOT` 且指向錯誤路徑，先 `unset ANDROID_SDK_ROOT`，避免與 `ANDROID_HOME` 衝突。

### 📁 專案結構

```
app/src/main/java/com/github/krfr/
├── data/          # 預設資料：國家碼、電訊商、快捷方案、設定持久化
├── manager/       # 核心邏輯：CarrierConfig 覆蓋、SIM 狀態讀取、備份還原、更新檢測
├── ui/
│   ├── components/  # 共用元件（漸變頁頭、狀態徽章、結果橫幅等）
│   ├── screens/     # 配置 / SIM 狀態 / 快捷方案 / 設定 / 關於 / 個人化
│   ├── theme/       # 主題色板與切換
│   └── MainScaffold.kt  # 底部導覽容器
└── MainActivity.kt
```

### 🧩 技術棧

- **Kotlin + Jetpack Compose**（Material 3）
- **Shizuku**（`rikka.shizuku:api:13.1.5`）+ HiddenApiBypass
- [libadb-android 3.1.1](https://github.com/MuntashirAkon/libadb-android/tree/3.1.1) · [Wireless debugging dependencies](app/src/main/assets/wireless-notices.txt)
- 套件名稱 `com.github.krfr` · 最新版本 **v2.7.0**
- minSdk 26 / targetSdk 35 / compileSdk 37

### 📄 授權條款

本專案基於 **[Ackites/Nrfr](https://github.com/Ackites/Nrfr)** 開發，遵循 **Apache-2.0** 授權。

上游授權：[Ackites/Nrfr LICENSE](https://github.com/Ackites/Nrfr/blob/master/LICENSE)

### ⚠️ 免責聲明

本工具僅供學習研究。修改電訊商配置可能影響網絡、漫遊與地區識別，請自行承擔使用風險。

---

<div align="center">

**Made by [KinsonStudio](https://github.com/kinsonstudio)** · 基於 Nrfr 開源 · Apache-2.0

</div>
