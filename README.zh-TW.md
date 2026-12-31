<p align="center">
  <img src="docs/banner.png" alt="RootMyS24" width="100%">
</p>

<h1 align="center">RootMyS24</h1>

<p align="center">
  免解鎖 Bootloader 的三星臨時 Root 工具 · 不寫 <code>boot</code>、不熔斷 KNOX、重啟即還原<br>
  雙核心引擎：<strong>CVE-2026-98260</strong>（One UI 9.0 / 6.1.162）&nbsp;·&nbsp;<strong>CVE-2026-43499</strong>（6.1.145 及更早）
</p>

<p align="center">
  <a href="https://github.com/NanoTurtle1145/root-my-s24/releases"><img src="https://img.shields.io/badge/release-v3.8.0-1E88E5?style=flat-square" alt="Release v3.8.0"></a>
  <a href="https://github.com/NanoTurtle1145/root-my-s24/releases"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?badge=downloads" alt="Downloads"></a>
  <a href="https://github.com/NanoTurtle1145/root-my-s24/stargazers"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?badge=stars" alt="Stars"></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/engines-98260%20%7C%2043499-455A64?style=flat-square" alt="Engines 98260 | 43499"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-1E88E5?style=flat-square" alt="GPL-3.0"></a>
  <a href="CONTRIBUTING.md"><img src="https://img.shields.io/badge/contributing-welcome-00897B?style=flat-square" alt="Contributing"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <b>繁體中文（台灣）</b> ·
  <a href="README.zh-HK.md">繁體中文（香港）</a> ·
  <a href="README.en.md">English</a>
</p>

<p align="center">
  <a href="#quick-start">快速開始</a> ·
  <a href="#supported-devices">支援裝置</a> ·
  <a href="#architecture">引擎架構</a> ·
  <a href="#caveats">注意事項</a> ·
  <a href="#building">建置與頻道</a> ·
  <a href="#docs">文件中心</a> ·
  <a href="#releases">版本歷史</a> ·
  <a href="#telemetry">專案資料</a> ·
  <a href="#credits">開源致謝</a>
</p>

> [!CAUTION]
> **安全與免責聲明**：本專案僅供安全研究與自有裝置維護使用。利用核心漏洞提權存在系統崩潰、資料遺失或裝置變磚的風險，使用前請務必備份重要資料，後果自負，切勿用於非法用途。
>
> 執行日誌分享為**可選項**；上報內容、匿名安裝識別碼與 IP 處理規則請參閱[隱私政策](docs/PRIVACY.md)。

---

<a id="overview"></a>
## 核心特色

RootMyS24 是專為三星 Galaxy 裝置（以 S24 系列及摺疊機為主）打造的**臨時 Root** 工具，透過單次 App 執行完成提權並 late-load KernelSU 驅動程式。

<table>
  <tr>
    <td width="50%" valign="top">
      <strong>免解鎖 · 零侵入</strong><br>
      不刷寫 Bootloader、不修改 <code>boot</code> / <code>init_boot</code> 等持久分割區，<code>ro.boot.flash.locked</code> 始終維持 <code>1</code>。
    </td>
    <td width="50%" valign="top">
      <strong>KNOX 零熔斷</strong><br>
      不觸發 KNOX e-fuse，<code>warranty_bit</code> 維持 <code>0</code>；每次重啟即還原至乾淨的官方狀態，重新執行一次即可再次啟用。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>雙核心引擎覆蓋</strong><br>
      新韌體採用 <strong>posix-cputimers 98260</strong>（不寫 cred，避開 KDP/RKP/DEFEX），舊韌體採用 <strong>GhostLock 43499</strong>，涵蓋 5.10–6.12 多代核心。
    </td>
    <td width="50%" valign="top">
      <strong>KernelSU 生態 · 原生質感介面</strong><br>
      取得 Root 後直接 late-load KernelSU LKM，支援 Zygisk Next / LSPosed / KnoxPatch；用戶端支援 MochiUI 液態玻璃與多國語言。
    </td>
  </tr>
</table>

### 雙引擎比較

| 引擎 | CVE 漏洞 | 適用韌體 / 核心 | 技術特徵 |
| :--- | :--- | :--- | :--- |
| **posix-cputimers 98260** | `CVE-2026-98260`<br><sub>`exec: Cleanup POSIX timers right after de_thread()`</sub> | One UI 9.0 / `6.1.162`（及部分 `6.1.145` 新建置） | 參考 [SamTimer v1.3](https://github.com/RiosWesley/SamTimer) 實作；UMH / `fake` 雙通道，**不寫 cred**，不撞 KDP/RKP/DEFEX |
| **GhostLock 43499** | `CVE-2026-43499`<br><sub>rtmutex / futex waiter 核心堆疊 UAF</sub> | `6.1.145` 及更早 | 本專案原始引擎；較新韌體已修補 |

> [!NOTE]
> **命名說明**：98260 引擎的正式名稱為 **posix-cputimers 98260**（CVE-2026-98260）。[SamTimer](https://github.com/RiosWesley/SamTimer) 僅為參考實作專案，並非本專案或本引擎名稱。

---

<a id="quick-start"></a>
## 快速開始

<table>
  <tr>
    <td width="33%" align="center" valign="top">
      <strong>01 · 選機型韌體</strong><br>
      <sub>在機型頁面確認並選擇目前裝置的完整版本號</sub>
    </td>
    <td width="33%" align="center" valign="top">
      <strong>02 · 選引擎與驅動</strong><br>
      <sub>One UI 9.0 選 <code>98260 UAF</code> + 驅動 <code>3.2.5</code><br>舊韌體選 <code>GhostLock</code>（預設驅動）</sub>
    </td>
    <td width="33%" align="center" valign="top">
      <strong>03 · 開始 Root</strong><br>
      <sub>關閉螢幕等待完成，安裝對應版本的官方 KernelSU 管理器即可使用 <code>su</code></sub>
    </td>
  </tr>
</table>

### 環境需求

| 項目 | 需求 |
| :--- | :--- |
| **裝置與韌體** | 須位於下方[支援裝置](#supported-devices)或[完整支援矩陣](docs/support-matrix.md)範圍內 |
| **授權方式** | **Shizuku**（推薦，UserService 常駐不易被回收）或 App 內**無線偵錯**直連 |
| **KernelSU 管理器** | 須使用與所選驅動版本嚴格匹配的**官方簽章**管理器 |
| **執行環境** | 建議關閉螢幕、關閉省電模式、維持低負載，單輪完成前勿切換至背景 |

### 驅動與官方管理器版本對應

| App 內選擇的驅動 | 需安裝的官方管理器 | 說明 |
| :--- | :--- | :--- |
| **`3.2.5 (32525)`** — 98260 預設 | 官方 **v3.2.5 (32525)** | **推薦**；`--ephemeral` 模式，穩定性最佳 |
| `3.3.0 (32601)` — 實驗 | 官方 **v3.3.0 (32601)** | 僅推薦舊韌體 GhostLock；6.1.162 不建議使用 |

> [!WARNING]
> **切勿點擊 KernelSU 管理器中的「安裝 / 刷入」**：那是修改 `boot` 的永久安裝方式，在鎖定 Bootloader 的裝置上有變磚風險。安裝模組請僅使用「模組」頁面。
>
> 驅動只驗證**官方簽章**：重新簽章或第三方 fork 版管理器、或版本不符時，即使終端機 `su` 可用，管理器也會顯示「未安裝」或無法安裝模組。

> [!IMPORTANT]
> **98260 引擎三條硬規則**
> 1. **一次開機只執行一次**：失敗或軟重啟後務必先重新開機再試；在髒核心狀態下繼續執行會在 plant 階段 panic（v3.6.2 起 App 已自動攔截）。
> 2. **6.1.162 上勿用 `3.3.0` 驅動**：該驅動會觸發 `system_server` 崩潰循環（RescueParty → 整機重啟），請固定使用 **`3.2.5`**。
> 3. **看到 `parking without reap (zombie held)` 請直接重啟**：這是保護機制（parked 程序鎖住已釋放頁面避免 panic），切勿強制結束該程序。

> [!TIP]
> **回報問題最有效的方式**：前往 App **執行日誌 → 複製編號**（v3.6.3 起），將**日誌編號**貼入 Issue；範本會自動引導填寫機型、韌體、核心、引擎與驅動資訊。

---

<a id="supported-devices"></a>
## 支援裝置

完整 83 筆清單（**已實測 20 · 待驗證 63**）請見 **[docs/support-matrix.md](docs/support-matrix.md)**（2026-12-26 更新）。

### ✅ 已實測成功（Verified）

| 機型 | 韌體版本 | 核心 | 引擎 / 載荷 | 狀態與來源 |
| :--- | :--- | :--- | :--- | :--- |
| **SM-S9280**（港版/陸版 S24 Ultra · One UI 9.0） | `S9280ZHU6EZIF` | `6.1.162` | **98260 UAF**（參考 SamTimer v1.3） | ✅ 已實測（2026-11-07，KSU 3.2.5） |
| **SM-S9280**（港版/陸版 S24 Ultra · EZJ1） | `S9280ZHS6EZJ1` | `6.1.162` | **98260 UAF**（專用 EZJ1 項目） | ✅ 已實測（4 個獨立 install） |
| **SM-S928B**（歐版 S24 Ultra · EZJ1 / EZJB / EZJD） | `S928BXXS6EZJ1` / `…EZJB` / `…EZJD` | `6.1.162` | **98260 UAF**（同 `34343818` 核心） | ✅ 已實測（issue #32 / #45） |
| **SM-S921E**（國際版 S24 · One UI 9.0） | `S921EXXU3DZIF` | `6.1.162` | **98260 UAF**（同 `34343818` 核心） | ✅ 已實測（2026-11-07，issue #33） |
| **SM-S9280 / SM-S9210**（陸版 S24 全系 · DZJ3） | `S9280ZCS6DZJ3` · `S9210ZCS6DZJ3` | `6.1.145` | **98260 UAF**（`targets/{S9280,S9210}ZCS6DZJ3`） | ✅ 已實測（PR #44 + mrlihx e1q 驗證） |
| **W9025**（陸版 心繫天下 W25 · DZJ1） | `W9025ZCS4DZJ1` | `6.1.145` | **98260 UAF**（`targets/W9025ZCS4DZJ1`） | ✅ issue #58 手動 staging 通過；App 路徑待確認 |
| **SM-S928B**（歐版 S24 Ultra · One UI 9.0） | `S928BXXU6EZIF` | `6.1.162` | `cve-2026-43499-S928BXXU6EZIF` | ✅ 已實測（2026-10-23） |
| **SM-F956N**（韓版 Z Fold6 · EZIH） | `F956NKSU4EZIH` | `6.1.162` | 共用 S928B EZIF 載荷 | ✅ 已實測（6 個獨立 install） |
| **SM-S9280**（陸版 S24 Ultra · DZF2） | `S9280ZCS6DZF2` | `6.1.145` | `cve-2026-43499-S9280ZCS6DZF2` | ✅ 基線，已實測 |
| **SM-S9280**（陸版 S24 Ultra · DZG1 / DZH3） | `S9280ZCS6DZG1` / `…DZH3` | `6.1.145` | 共用陸版 DZF2 載荷 | ✅ 已實測（DZH3 支援 KSU 3.3.0） |
| **SM-S9280**（港版/台版 S24 Ultra · DZE2 / DZH3） | `S9280ZHS6DZE2` / `…DZH3` | `6.1.145` | `cve-2026-43499-dze2` | ✅ 已實測（港台同版本號共用） |
| **SM-S9210**（陸版 S24 · DZI1） | `S9210ZCS6DZI1` | `6.1.145` | `cve-2026-43499-S9210ZCS6DZI1` | ✅ 已實測（attempt 1/24，e1q） |
| **SM-S9260**（台版 S24+ · DZG1） | `S9260ZHS6DZG1` | `6.1.145` | 共用港台 DZE2 載荷 | ✅ 單裝置實測（issue #3） |
| **SM-F741N**（韓版 Z Flip6 · DZE1） | `F741NKSS4DZE1` | `6.1.145` | `cve-2026-43499-F741NKSS4DZE1` | ✅ 已實測（beta.191，issue #16） |
| **SM-F9580**（陸版 Z Fold6） | 共用 DZF2 | `6.1.145` | 共用陸版 DZF2 載荷 | ✅ 社群實測成功 |
| **SM-F9560**（港版 Z Fold6 · DZH5） | `F9560ZCS4DZH5` | `6.1.145` | 共用陸版 DZF2 載荷 | ✅ 已實測（10 個獨立 install + issue #36） |
| **W9025**（陸版 心繫天下 W25 · DZG3 / DZH5） | `W9025ZCS4DZG3` / `…DZH5` | `6.1.145` | 共用陸版 DZF2 載荷 | ✅ 已實測（4 + 3 個獨立 install） |

<details>
<summary><strong>🧪 2026-12 新增 98260 target（untested，僅 <code>all</code> / <code>exp</code> 頻道）</strong></summary>
<br>

| 機型 | 韌體 / 核心 | 通道模式 | 備註 |
| :--- | :--- | :--- | :--- |
| **S24 Ultra EZK1**（S928B / W / U1 / U） | `S928BXXS6EZK1` 等 · `6.1.162` | `fake` | 依 `S928U1UES6EZK1` 定標（+0x1c），PR #75 `RMS_PHYS_SCAN` 修正後重建 |
| **SM-S721B** 歐版 S24 FE（EZJ6 / EZIF） | `S721BXXUFEZJ6` / `S721BXXUEEZIF` · `6.1.162` | `umhpipe` | 共用 r12s 核心；2026-12-19 依 FEZJ6 重做（issue #49 / #51） |
| **SM-S921B** 歐版 S24 (EUX) | `S921BXXSJEZK1` · `6.1.162`（Nov 10） | `fake` | PR #75 實機驗證 `fake` 可 `KSU_LOADED` |
| **SM-S921E** 國際版 S24 | `S921EXXS3DZK1` · `6.1.162-34343818`（Nov 18） | `fake` | issue #66；常數與 EZK1 相同 |
| **SM-S926B** 歐版 S24+ | `S926BXXSJEZK1` · `6.1.162`（Nov 10） | `fake` | issue #72 |
| **SM-S926N** 韓版 S24+ | `S926NKS4EZK1` · `6.1.162`（Nov 9） | `fake` | issue #60 |
| **SM-S926N** 韓版 S24+ | `S926NKS4EZJB` · `6.1.162`（Oct 19） | `umhpipe` | issue #60 |
| **SM-S9260** 陸版 S24+ | `S9260ZCS6DZI1` · `6.1.145-3254743`（Sep 22） | `umhpipe` | issue #69（改由 98260 執行） |
| **SM-F956N** 韓版 Z Fold6 | `F956NKSS4EZK1` · `6.1.162-34343818`（Nov 5） | `fake` | 常數同 S928B EZK1 |
| **SM-S9280** 港版 S24 Ultra | `S9280ZHS4AYB3` · `6.1.75`（One UI 6.1） | `umhpipe` | issue #77 |
| **SM-S9280 / SM-S9210** 陸版 DZK2 | `DZK2` · `6.1.145-3254743` | `fake` | issue #62；mrlihx 載荷，e1q 實機驗證 |

> 11 月建置（EZK1 / DZK2 / S921B / S926B / S926N / F956N EZK1）的 UMH exec 會被核心靜默丟棄，因此改用 **`fake`** 通道（偽造 full-capability cred → worker 直接 late-load ksud）。App 端依 `samtimerMode` 自動選擇。

</details>

<details>
<summary><strong>已定標、待實機驗證（GhostLock 43499 歷史世代 · 9 筆）</strong></summary>
<br>

| 機型 | 韌體版本 | 核心 | 載荷 | 備註 |
| :--- | :--- | :--- | :--- | :--- |
| SM-S9280（港版/台版 CZA1） | `S9280ZHS4CZA1` | `6.1.128` | `cve-2026-43499-cza1` | 港台共用 |
| SM-S9280（陸版 CZA1） | `S9280ZCS4CZA1` | `6.1.128` | `cve-2026-43499-cza1-chc` | 資料段偏移 `+0x10000` |
| SM-S9280（陸版 CZB2） | `S9280ZCS4CZB2` | `6.1.128` | `cve-2026-43499-czb2` | 獨立定標 + 32525 ksud |
| SM-S9210（陸版 BYH7 · One UI 7） | `S9210ZCU4BYH7` | `6.1.99` | `cve-2026-43499-byh7` | 6.1.145 之前世代 |
| SM-S9310 / S9360 / S9380（陸版 S25 · One UI 8.5） | `…ZCSCCZG1` | `6.6.98` | `cve-2026-43499-czg1` | Android 15 核心線 |
| SM-S928B（歐版 · One UI 8.0） | `S928BXXS4CZA1` | `6.1.128` | `cve-2026-43499-S928BXXS4CZA1` | 與港版 CZA1 的 `.rodata` 差 8 位元組，**不可互換** |
| SM-S928B（歐版 · One UI 7.0） | `S928BXXU4BYD9` | `6.1.99` | `cve-2026-43499-S928BXXU4BYD9` | 獨立定標 |
| SM-S928B（歐版 · One UI 6.1） | `S928BXXU4AXK5` | `6.1.75` | `cve-2026-43499-S928BXXU4AXK5` | 支援最早的 6.1 世代 |
| W9023N（陸版 心繫天下 W23） | `W9023ZCSAIZF1` | `5.10.236` | `cve-2026-43499-W9023ZCSAIZF1` | cape / SM8450，Android 12，beta |

</details>

<details>
<summary><strong>RootMyGalaxy 移植載荷（未實測 · 需開啟「顯示未經測試的載荷」）</strong></summary>
<br>

| 系列 | 平台 / 核心 | 涵蓋範圍 |
| :--- | :--- | :--- |
| **S23**（S9110 / S9160 / S9180） | `5.15` | 陸版 FZE3 / FZG1，港版 FZE3+ |
| **S24**（S9210 / S9260 / S9280） | `6.1.145` | 陸版 DZE2 / DZF2 / DZG1，港台 DZG1 |
| **S25**（S9310 / S9360 / S9370 / S9380） | `6.6` | 陸版 BZA1 / BZC1 / CZF1 / CZG1，港版 CZG1 |
| **S26**（S9420 / S9470 / S9480） | `6.12` | 陸版 AZG1 |
| **摺疊機** | `5.15` / `6.1` / `6.6` | Z Flip5 / 6 / 7、Z Fold5 / 6 / 7 陸版，F956U 美版，F966B 歐版 |
| **心繫天下** | `6.1` / `6.6` | W25 DZF2 / DZG3，W26 BZG3 / BZF1 |

</details>

> [!NOTE]
> **核心比對與共用規則**：載荷依**核心版本號**比對。同平台同版本號可共用（港台同版本號共用）；跨平台即使同版本號仍可能有偏移差異（e3q 與 e1q 相差 11 項），詳見 [known-kernel-builds.md](docs/known-kernel-builds.md)。**EZIF 項目自動涵蓋同核心 `34343818` 的 EZJ1 / EZJB / EZJD**；**陸版 DZF2 涵蓋 DZE2–DZH3**；**港台 DZE2 涵蓋 DZE2–DZG1**。

> [!WARNING]
> **美版 S24 系列（`SM-S921U` / `SM-S926U1` / `SM-S928U` / `SM-S928U1`）暫不支援**：美版 DZF2 核心與陸版不同（`kmalloc_caches` `0x176c6f8` vs `0x176cbb8`）。`S926U1/XAA DZE2` 已定標但待實機測試；`S928U/U1` 尚未取得 boot 映像檔。

---

<a id="architecture"></a>
## 引擎架構與技術原理

```mermaid
flowchart LR
    A["Shizuku / 無線偵錯<br/>(uid 2000 shell)"] --> B{"核心版本<br/>安全閘門"}
    B -->|"One UI 9.0 / 6.1.162<br/>及部分新版本"| C["posix-cputimers 98260<br/>(timer UAF → pipe R/W)"]
    B -->|"6.1.145 及更早"| D["GhostLock 43499<br/>(rtmutex stack UAF)"]
    C -->|"umhpipe / fake"| E["KernelSU LKM<br/>late-load"]
    D -->|"phys R/W → helper"| E
    E --> F["臨時 Root 就緒<br/>BL locked=1 · KNOX=0"]
```

- **常駐 UserService 隔離**：98260 exploit 執行於 Shizuku UserService 常駐程序，App 切換至背景不會中斷。
- **保護性停靠**：失敗時顯示 `parking without reap (zombie held)` 為刻意保護機制，讓 victim 維持 zombie 避免進入 panic 清理路徑。
- **安全拆除**：自 v3.6.2 起，parked 前將 3 個 CPU-clock timerqueue 樹根歸零，軟重啟不再演變為硬重啟（補丁已提交上游 [SamTimer PR #2](https://github.com/RiosWesley/SamTimer/pull/2)）。
- **依核心建置號覆蓋**：僅判定 `uname -r` 中的建置號（例如 `34343818`），userspace 更新自動涵蓋；核心更換時 App 會主動攔截提示。

### 驅動版本

| 驅動版本 | 適用情境 | 說明 |
| :--- | :--- | :--- |
| **`3.2.5 (32525)`** | 98260 引擎（預設） | **推薦**。`--ephemeral` late-load：不寫 `/data/adb`、不執行 module stage、不軟重啟 |
| `3.3.0 (32601)` | GhostLock 舊韌體 / 實驗 | 支援 SELinux 隱藏；6.1.162 上偶發 `system_server` 崩潰循環，98260 **不推薦** |

<details>
<summary><strong>98260 載荷 per-target 目錄約定（<code>targets/&lt;TAG&gt;/</code>）</strong></summary>
<br>

```text
app/src/main/assets/samtimer/targets/<TAG>/libtimer   # 必需
app/src/main/assets/samtimer/targets/<TAG>/uhexec     # 選填
app/src/main/assets/samtimer/targets/<TAG>/ksud       # 選填
```

`<TAG>` 為大寫完整版本號（如 `S9280ZCS6DZJ3`），執行期優先載入 `targets/` 目錄，缺失則回退共用載荷。詳細流程見 [CONTRIBUTING.md](CONTRIBUTING.md)。

</details>

<details>
<summary><strong>BakaSU 實驗核心模式（僅 DZH3 實測）</strong></summary>
<br>

設定中的「BakaSU 核心（實驗）」開關（預設關閉）可改用三星適配的 BakaSU LKM，目前僅在 **SM-S9280 / `S9280ZCS6DZH3`（6.1.145）** 實測通過。詳見 [docs/bakasu-kernel-mode.md](docs/bakasu-kernel-mode.md) 及 [BakaSU-S9280](https://github.com/NanoTurtle1145/BakaSU-S9280)。

</details>

<details>
<summary><strong>技術原理詳解（98260 UAF &amp; GhostLock 43499）</strong></summary>
<br>

- **posix-cputimers 98260**：`exec: Cleanup POSIX timers right after de_thread()` 的時序缺陷造成 `timerqueue_node` UAF；透過 pipe 讀寫原語偽造 workqueue → `call_usermodehelper` 執行 `uhexec`，在私有 mount ns 中 bind-mount KDP ksud 完成 late-load（11 月新版本改走 `fake` 通道）。**不寫 cred**，避開 KDP/RKP/DEFEX。
- **GhostLock 43499**：rtmutex 核心堆疊 UAF。PI futex 死鎖回滾觸發錯誤清理路徑留下懸垂指標；復用該堆疊偽造 `rt_mutex_waiter` 取得實體記憶體讀寫，繞過 KASLR、降級 SELinux、執行 helper 並 late-load KernelSU。

詳見 [docs/technical-principles.md](docs/technical-principles.md)。

</details>

---

<a id="caveats"></a>
## 注意事項

- **停留在已支援韌體**：系統更新可能修補漏洞，更新前請先核對支援矩陣。
- **失敗處理方式不同**：GhostLock 失敗可重試；**98260 失敗必須先重新開機**。
- 執行期間建議關閉螢幕、關閉省電模式並保持低負載。
- 每次重啟後皆需重新點擊「開始 Root」。
- **用完即重啟**：parked 程序會持續持有核心頁面，請避免長時間高負載使用。
- 管理器版本須與驅動相符且具備**官方簽章**。
- **環境隱藏副作用**：`設定 → 進階與診斷 → 隱藏 su 相容模式` 會停用 `su_compat` 隱藏 `/system/bin/su`，但 adb / Termux 的 `su` 也會失效直到重啟。
- 避免於 `6.1.162` 使用 `3.3.0` 驅動（易造成 `system_server` 崩潰循環）。

---

<a id="building"></a>
## 建置、分系列封裝與發布頻道

```sh
./gradlew :app:assembleDebug    # 除錯 APK
./gradlew :app:assembleRelease  # 發布 APK（需自行設定簽章）
```

版本號由 Git 自動推導，預發布頻道透過 `-Prms24Channel` 指定：

```sh
./gradlew :app:assembleRelease -Prms24Channel=alpha1   # 引擎 / 框架試驗
./gradlew :app:assembleRelease -Prms24Channel=beta1    # 機型 / 韌體適配預覽
./gradlew :app:assembleRelease -Prms24Channel=nightly  # 每日自動建置（滾動 pre-release）
./gradlew :app:assembleRelease -Prms24Channel=stable   # 正式發布
```

產物命名：`RootMyS24-v{版本}-{頻道}-build{versionCode}.apk`。

| Flavor | 說明 |
| :--- | :--- |
| `all` | 全量包（預設回退 / 舊裝置入口） |
| `s24` / `s25` / `s23` / `s26` / `fold` / `w` | 僅打包該系列已實測的載荷與驅動 |
| `exp` | 全量載荷 + 預設開啟「顯示未經測試的載荷」 |

推送 `v*` tag 會觸發 `.github/workflows/release.yml`（詳見 [docs/ci-release.md](docs/ci-release.md) 與 [docs/separate-builds.md](docs/separate-builds.md)）。

> [!IMPORTANT]
> **Fork 後自行編譯提醒**：請先閱讀 [AGENTS.md](AGENTS.md) 中的 fork 說明，修改（或清空）統計上報位址並使用自己的簽章 keystore。

---

<a id="docs"></a>
## 專案結構與文件中心

| 目錄 | 職責 |
| :--- | :--- |
| `app/src/main/kotlin/.../rootmy/` | 雙引擎排程、Shizuku / 無線偵錯授權、載荷與驅動選擇、late-load |
| `app/src/main/kotlin/.../ui/` | Compose 介面（MochiUI 液態玻璃 + Vector `StatusHeader` 橫幅） |
| `app/src/main/cpp/` | Exploit 與載荷原始碼（`targets/<TAG>/offsets.h`） |
| `app/src/main/assets/` | 隨包分發的二進位載荷、腳本與開源授權條文 |
| `manager-ui/` | 共用管理器 UI 模組（`StatusHeader` / `Ambience` / 主題） |
| `services/manager-service/` | 前景服務模組 |
| `server/` | 線上介面（公告、載荷清單、論壇、SVG 統計） |
| `tools/` | 發布流程輔助腳本 |
| `docs/` | 發布說明、定標報告、技術原理、UI 規範與隱私政策 |

完整索引請見 **[docs/README.md](docs/README.md)**。

| 分類 | 文件 |
| :--- | :--- |
| **入門** | [快速開始](#quick-start) · [貢獻指南](CONTRIBUTING.md) · [授權方案](docs/auth-plan.md) · [隱私政策](docs/PRIVACY.md) |
| **支援與建置** | [機型支援矩陣](docs/support-matrix.md) · [已知核心建置](docs/known-kernel-builds.md) · [分系列建置](docs/separate-builds.md) · [CI 發布](docs/ci-release.md) |
| **設計** | [UI 設計規範](docs/UI-GUIDELINES.md) |
| **原理** | [技術原理](docs/technical-principles.md) · [研究倉庫 VULNERABILITY_ANALYSIS.md](https://github.com/NanoTurtle1145/samsung-root-research/blob/main/VULNERABILITY_ANALYSIS.md) |
| **適配與報告** | [完整適配指南](docs/adaptation-guide-full.md) · [DZJ3 (98260)](docs/port-98260-S9280ZCS6DZJ3.md) · [S9210 DZI1](docs/port-e1q-S9210ZCS6DZI1.md) · [DZE2](docs/dze2-target-complete.md) · [CZA1](docs/cza1-target-complete.md) · [S928B EZIF](docs/s928b-ezif-target-complete.md) |
| **日誌與除錯** | [執行日誌判讀](docs/run-log-analysis.md) · [成功率整理](docs/run-log-success-analysis.md) |
| **實驗** | [BakaSU 核心模式](docs/bakasu-kernel-mode.md) · [DirtyFrag 規劃](docs/dirtyfrag-engine-plan.md) |

---

<a id="releases"></a>
## 版本歷史

| 版本 | 日期 | 重點 |
| :--- | :--- | :--- |
| [v3.8.0](docs/release-v3.8.0.md) | 2026-12-31 | **正式版**：MochiUI 0.7.0 全面遷移、98260 `fake` 通道與新 targets、實驗性 CVE-2026-99491 |
| [v3.8.0-beta.359](docs/release-v3.8.0-beta.359.md) | 2026-12-12 | 純 UI 重構預覽（`refactor/md3e` 分支，引擎與載荷不變） |
| [v3.8.0-beta.1](docs/release-v3.8.0-beta.1.md) | 2026-12-05 | 撤回 alpha.4 錯誤攔截；EZK1 / F9560 / W9025 支援 |
| [v3.7.2](docs/release-v3.7.2.md) | 2026-11-28 | DZJ3 提升為已實測並進入 `s24` 官方包；擴展至 SM-S9210（e1q） |
| [v3.7.0](docs/release-v3.7.0.md) | 2026-11-28 | 正式版：KernelSU 3.3.1 KDP、S24 FE 定標、核心建置安全閘門 |
| [v3.6.3](docs/release-v3.6.3.md) | 2026-11-10 | 本機執行日誌封存、日誌編號與歷史紀錄頁 |
| [v3.6.0](docs/release-v3.6.0.md) | 2026-11-07 | 新增 posix-cputimers 98260 引擎（雙引擎切換） |

完整發布紀錄見 [docs/README.md — 发布说明](docs/README.md#二发布说明)。

---

<a id="telemetry"></a>
## 專案資料

> [!NOTE]
> 匿名彙總統計（來自 App 內可選的執行日誌分享）：不含 IP、城市或任何裝置識別碼；圖表由專案伺服器約每 30 分鐘自動更新。

<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=summary" alt="使用統計" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=outcome" alt="執行結果構成" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=firmware" alt="韌體建置分佈" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=overview" alt="倉庫概覽" width="100%"></p>

<details>
<summary><strong>更多圖表（地區分佈 / Star 成長 / Issue-PR 歷史 / Release 下載量）</strong></summary>
<br>

<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=country" alt="地區分佈" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=stars" alt="Star 成長" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=activity" alt="Issue / PR 歷史" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=downloads" alt="Release 下載量" width="100%"></p>

</details>

---

<a id="credits"></a>
## 開源元件與致謝

### 安全研究與 Root 生態

- [CVE-2026-43499](https://github.com/NebuSec/CyberMeowfia/tree/main/IonStack/CVE-2026-43499) 安全研究（IonStack / NebuSec）
- [SamTimer](https://github.com/RiosWesley/SamTimer) — 98260 引擎參考實作（安全拆除補丁已提交 [PR #2](https://github.com/RiosWesley/SamTimer/pull/2)）
- [mrlihx/galaxy-s24-e1q-dzj3-temp-root](https://github.com/mrlihx/galaxy-s24-e1q-dzj3-temp-root) — DZJ3 在 SM-S9210（e1q）的移植與實機驗證
- [Root-My-Galaxy](https://github.com/BuSung-dev/Root-My-Galaxy) / [Root-My-Galaxy-Payloads](https://github.com/BuSung-dev/Root-My-Galaxy-Payloads) — 免解鎖 Root 參考專案與載荷（Apache-2.0）
- [KernelSU](https://github.com/tiann/KernelSU)（GPL-2.0 / GPL-3.0）· [Zygisk-Next](https://github.com/Dr-TSNG/ZygiskNext) · [LSPosed](https://github.com/LSPosed/LSPosed)（GPL-3.0）· [KnoxPatch](https://github.com/salvogiangri/KnoxPatch)
- 感謝所有提交 Issue、日誌與協助測試新韌體的社群使用者

### 用戶端主要開源相依套件

| 專案 | 用途 | 授權 |
| :--- | :--- | :--- |
| [MochiUI (`mochi-compose`)](https://github.com/feice11/mochi-compose) | 液態玻璃 Compose 元件庫、統一導航與轉場 | `Apache-2.0` |
| [Lucide Icons](https://lucide.dev) | 向量圖示集（經 `mochi-icons` 封裝） | `ISC` |
| [Vector](https://github.com/JingMatrix/Vector) | `StatusHeader` 品牌橫幅與外觀框架來源 | `GPL-3.0` |
| [Shizuku](https://github.com/RikkaApps/Shizuku) | ADB / Shell 授權通道與 UserService 綁定 | `Apache-2.0` |
| [AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) | 無線偵錯 TLS 隱藏 API 解除庫 | `Apache-2.0` |
| [AndroidX &amp; Jetpack Compose](https://developer.android.com/jetpack/compose) | Core、Lifecycle、WebKit、Material 3、Navigation 3 | `Apache-2.0` |
| [Kotlin &amp; kotlinx](https://github.com/JetBrains/kotlin) | 協程與序列化執行階段 | `Apache-2.0` |
| [OkHttp &amp; DoH](https://square.github.io/okhttp/) · [Coil 3](https://coil-kt.github.io/coil/) · [Gson](https://github.com/google/gson) | 網路請求、DoH 解析、圖片載入、JSON 解析 | `Apache-2.0` |
| [Bouncy Castle](https://www.bouncycastle.org/) | 無線偵錯 TLS 自簽 X.509 憑證與加密 | `MIT` |

> App 內「**關於 → 使用到的開源專案**」可離線檢視完整授權全文。

---

## License

本專案採用 **[GNU General Public License v3.0](LICENSE)** 授權發布。第三方元件授權詳見 App 內開源授權頁面、[docs/README.md](docs/README.md) 與各載荷目錄內的聲明。
