<p align="center">
  <img src="docs/banner.png" alt="RootMyS24" width="100%">
</p>

<h1 align="center">RootMyS24</h1>

<p align="center">
  免解锁 Bootloader 的三星临时 Root 工具 · 不写 <code>boot</code>、不熔断 KNOX、重启即还原<br>
  双内核引擎：<strong>CVE-2026-98260</strong>（One UI 9.0 / 6.1.162）&nbsp;·&nbsp;<strong>CVE-2026-43499</strong>（6.1.145 及更早）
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
  <b>简体中文</b> ·
  <a href="README.zh-TW.md">繁體中文（台灣）</a> ·
  <a href="README.zh-HK.md">繁體中文（香港）</a> ·
  <a href="README.en.md">English</a>
</p>

<p align="center">
  <a href="#quick-start">快速开始</a> ·
  <a href="#supported-devices">支持设备</a> ·
  <a href="#architecture">引擎架构</a> ·
  <a href="#caveats">注意事项</a> ·
  <a href="#building">构建与渠道</a> ·
  <a href="#docs">文档中心</a> ·
  <a href="#releases">版本历史</a> ·
  <a href="#telemetry">项目数据</a> ·
  <a href="#credits">开源致谢</a>
</p>

> [!CAUTION]
> **安全与免责声明**：本项目仅用于安全研究与自有设备维护。利用内核漏洞提权存在系统崩溃、数据丢失或设备变砖的风险，使用前请务必备份重要数据，后果自负，切勿用于非法用途。
>
> 运行日志共享为**可选项**；上报内容、匿名安装标识与 IP 处理规则请参见[隐私政策](docs/PRIVACY.md)。

---

<a id="overview"></a>
## 核心特性

RootMyS24 是面向三星 Galaxy 设备（以 S24 系列及折叠屏为主）的**临时 Root** 工具，通过一次 App 执行完成提权并 late-load KernelSU 驱动。

<table>
  <tr>
    <td width="50%" valign="top">
      <strong>免解锁 · 零侵入</strong><br>
      不刷写 Bootloader、不修改 <code>boot</code> / <code>init_boot</code> 等持久化分区，<code>ro.boot.flash.locked</code> 始终保持 <code>1</code>。
    </td>
    <td width="50%" valign="top">
      <strong>KNOX 零熔断</strong><br>
      不触发 KNOX e-fuse，<code>warranty_bit</code> 保持 <code>0</code>；每次重启即恢复至干净的官方状态，重新运行一次即可再次启用。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>双内核引擎覆盖</strong><br>
      新固件走 <strong>posix-cputimers 98260</strong>（不写 cred，绕开 KDP/RKP/DEFEX），旧固件走 <strong>GhostLock 43499</strong>，覆盖 5.10–6.12 多代内核。
    </td>
    <td width="50%" valign="top">
      <strong>KernelSU 生态 · 原生质感界面</strong><br>
      拿到 Root 后直接 late-load KernelSU LKM，支持 Zygisk Next / LSPosed / KnoxPatch；客户端支持 MochiUI 液态玻璃与多语言。
    </td>
  </tr>
</table>

### 双引擎对比

| 引擎 | CVE 漏洞 | 适用固件 / 内核 | 技术特征 |
| :--- | :--- | :--- | :--- |
| **posix-cputimers 98260** | `CVE-2026-98260`<br><sub>`exec: Cleanup POSIX timers right after de_thread()`</sub> | One UI 9.0 / `6.1.162`（及部分 `6.1.145` 新构建） | 参考 [SamTimer v1.3](https://github.com/RiosWesley/SamTimer) 实现；UMH / `fake` 双通道，**不写 cred**，不撞 KDP/RKP/DEFEX |
| **GhostLock 43499** | `CVE-2026-43499`<br><sub>rtmutex / futex waiter 内核栈 UAF</sub> | `6.1.145` 及更早 | 本项目原始引擎；较新固件已修复 |

> [!NOTE]
> **命名说明**：98260 引擎的正式名称是 **posix-cputimers 98260**（CVE-2026-98260）。[SamTimer](https://github.com/RiosWesley/SamTimer) 是实现参考项目，而非本项目或本引擎的名称。

---

<a id="quick-start"></a>
## 快速开始

<table>
  <tr>
    <td width="33%" align="center" valign="top">
      <strong>01 · 选机型固件</strong><br>
      <sub>在机型页确认并选择当前设备的完整构建号</sub>
    </td>
    <td width="33%" align="center" valign="top">
      <strong>02 · 选引擎与驱动</strong><br>
      <sub>One UI 9.0 选 <code>98260 UAF</code> + 驱动 <code>3.2.5</code><br>旧固件选 <code>GhostLock</code>（默认驱动）</sub>
    </td>
    <td width="33%" align="center" valign="top">
      <strong>03 · 开始 Root</strong><br>
      <sub>熄屏等待完成，安装匹配版本的官方 KernelSU 管理器即可使用 <code>su</code></sub>
    </td>
  </tr>
</table>

### 环境要求

| 项 | 要求 |
| :--- | :--- |
| **设备与固件** | 必须位于下方[支持设备](#supported-devices)或[完整支持矩阵](docs/support-matrix.md)范围内 |
| **授权方式** | **Shizuku**（推荐，UserService 常驻不易被回收）或 App 内**无线调试**直连 |
| **KernelSU 管理器** | 必须使用与所选驱动版本严格匹配的**官方签名**管理器 |
| **运行环境** | 建议熄屏运行、关闭省电模式、保持低负载，一轮完成前不要切换后台 |

### 驱动与官方管理器版本对应

| App 内选择的驱动 | 需安装的官方管理器 | 说明 |
| :--- | :--- | :--- |
| **`3.2.5 (32525)`** — 98260 默认 | 官方 **v3.2.5 (32525)** | **推荐**；`--ephemeral` 模式，稳定性最好 |
| `3.3.0 (32601)` — 实验 | 官方 **v3.3.0 (32601)** | 仅推荐旧固件 GhostLock；6.1.162 不建议使用 |

> [!WARNING]
> **切勿点击 KernelSU 管理器中的「安装 / 刷入」**：那是修改 `boot` 的永久安装方案，在锁定 Bootloader 的设备上存在变砖风险。安装模块请仅使用「模块」页面。
>
> 驱动只校验**官方签名**：重签名或第三方 fork 版管理器、或版本不匹配时，即使终端 `su` 可用，管理器也会显示「未安装」或无法安装模块。

> [!IMPORTANT]
> **98260 引擎三条硬规则**
> 1. **一次开机只跑一次**：失败或软重启后务必先重启手机再试；在脏内核状态下继续运行会在 plant 阶段 panic（v3.6.2 起 App 已自动拦截）。
> 2. **6.1.162 上勿用 `3.3.0` 驱动**：该驱动会触发 `system_server` 崩溃循环（RescueParty → 整机重启），请固定使用 **`3.2.5`**。
> 3. **遇到 `parking without reap (zombie held)` 请直接重启**：这是保护动作（parked 进程锁住已释放页防止 panic），切勿强杀该进程。

> [!TIP]
> **反馈问题最有效的方式**：进入 App **运行日志 → 复制编号**（v3.6.3 起），将**日志编号**粘贴到 Issue 中即可；模板会自动引导填写机型、固件、内核、引擎与驱动信息。没有编号时也可贴出完整日志。

---

<a id="supported-devices"></a>
## 支持设备

完整 83 条目清单（**已实测 20 · 待验证 63**）见 **[docs/support-matrix.md](docs/support-matrix.md)**（2026-12-26 更新）。

### ✅ 已实测成功（Verified）

| 机型 | 固件构建 | 内核 | 引擎 / 载荷 | 状态与来源 |
| :--- | :--- | :--- | :--- | :--- |
| **SM-S9280**（港版/国行 S24 Ultra · One UI 9.0） | `S9280ZHU6EZIF` | `6.1.162` | **98260 UAF**（参考 SamTimer v1.3） | ✅ 已实测（2026-11-07，KSU 3.2.5） |
| **SM-S9280**（港版/国行 S24 Ultra · EZJ1） | `S9280ZHS6EZJ1` | `6.1.162` | **98260 UAF**（专用 EZJ1 条目） | ✅ 已实测（云日志 4 个独立 install） |
| **SM-S928B**（欧版 S24 Ultra · EZJ1 / EZJB / EZJD） | `S928BXXS6EZJ1` / `…EZJB` / `…EZJD` | `6.1.162` | **98260 UAF**（同 `34343818` 内核） | ✅ 已实测（issue #32 / #45） |
| **SM-S921E**（国际版 S24 · One UI 9.0） | `S921EXXU3DZIF` | `6.1.162` | **98260 UAF**（同 `34343818` 内核） | ✅ 已实测（2026-11-07，issue #33） |
| **SM-S9280 / SM-S9210**（国行 S24 全系 · DZJ3） | `S9280ZCS6DZJ3` · `S9210ZCS6DZJ3` | `6.1.145` | **98260 UAF**（`targets/{S9280,S9210}ZCS6DZJ3`） | ✅ 已实测（PR #44 + mrlihx e1q 验证） |
| **W9025**（国行 心系天下 W25 · DZJ1） | `W9025ZCS4DZJ1` | `6.1.145` | **98260 UAF**（复用 `W9025ZCS4DZJ1`） | ✅ issue #58 手动 staging 通过；App 路径待确认 |
| **SM-S928B**（欧版 S24 Ultra · One UI 9.0） | `S928BXXU6EZIF` | `6.1.162` | `cve-2026-43499-S928BXXU6EZIF` | ✅ 已实测（2026-10-23） |
| **SM-F956N**（韩版 Z Fold6 · EZIH） | `F956NKSU4EZIH` | `6.1.162` | 共用 S928B EZIF 载荷 | ✅ 已实测（云日志 6 个独立 install） |
| **SM-S9280**（国行 S24 Ultra · DZF2） | `S9280ZCS6DZF2` | `6.1.145` | `cve-2026-43499-S9280ZCS6DZF2` | ✅ 基线，已实测 |
| **SM-S9280**（国行 S24 Ultra · DZG1 / DZH3） | `S9280ZCS6DZG1` / `…DZH3` | `6.1.145` | 共用国行 DZF2 载荷 | ✅ 已实测（DZH3 支持 KSU 3.3.0） |
| **SM-S9280**（港版/台版 S24 Ultra · DZE2 / DZH3） | `S9280ZHS6DZE2` / `…DZH3` | `6.1.145` | `cve-2026-43499-dze2` | ✅ 已实测（港台同构建号共用） |
| **SM-S9210**（国行 S24 · DZI1） | `S9210ZCS6DZI1` | `6.1.145` | `cve-2026-43499-S9210ZCS6DZI1` | ✅ 已实测（attempt 1/24，e1q） |
| **SM-S9260**（台版 S24+ · DZG1） | `S9260ZHS6DZG1` | `6.1.145` | 共用港台 DZE2 载荷 | ✅ 单设备实测（issue #3） |
| **SM-F741N**（韩版 Z Flip6 · DZE1） | `F741NKSS4DZE1` | `6.1.145` | `cve-2026-43499-F741NKSS4DZE1` | ✅ 已实测（beta.191，issue #16） |
| **SM-F9580**（国行 Z Fold6） | 共用 DZF2 | `6.1.145` | 共用国行 DZF2 载荷 | ✅ 酷安用户实测成功 |
| **SM-F9560**（港版 Z Fold6 · DZH5） | `F9560ZCS4DZH5` | `6.1.145` | 共用国行 DZF2 载荷 | ✅ 已实测（10 个独立 install + issue #36） |
| **W9025**（国行 心系天下 W25 · DZG3 / DZH5） | `W9025ZCS4DZG3` / `…DZH5` | `6.1.145` | 共用国行 DZF2 载荷 | ✅ 已实测（云日志 4 + 3 个独立 install） |

<details>
<summary><strong>🧪 2026-12 新增 98260 target（untested，仅 <code>all</code> / <code>exp</code> 渠道）</strong></summary>
<br>

| 机型 | 固件 / 内核 | 通道模式 | 备注 |
| :--- | :--- | :--- | :--- |
| **S24 Ultra EZK1**（S928B / W / U1 / U） | `S928BXXS6EZK1` 等 · `6.1.162` | `fake` | 按 `S928U1UES6EZK1` boot.img 定标（三处 +0x1c），PR #75 `RMS_PHYS_SCAN` 修复后重建 |
| **SM-S721B** 欧版 S24 FE（EZJ6 / EZIF） | `S721BXXUFEZJ6` / `S721BXXUEEZIF` · `6.1.162` | `umhpipe` | 同一份 r12s 内核，2026-12-19 按 FEZJ6 重做（issue #49 / #51） |
| **SM-S921B** 欧版 S24 (EUX) | `S921BXXSJEZK1` · `6.1.162`（Nov 10） | `fake` | PR #75 真机验证 `fake` 可 `KSU_LOADED` |
| **SM-S921E** 国际版 S24 | `S921EXXS3DZK1` · `6.1.162-34343818`（Nov 18） | `fake` | issue #66；常量与 EZK1 相同 |
| **SM-S926B** 欧版 S24+ | `S926BXXSJEZK1` · `6.1.162`（Nov 10） | `fake` | issue #72 |
| **SM-S926N** 韩版 S24+ | `S926NKS4EZK1` · `6.1.162`（Nov 9） | `fake` | issue #60 |
| **SM-S926N** 韩版 S24+ | `S926NKS4EZJB` · `6.1.162`（Oct 19） | `umhpipe` | issue #60 |
| **SM-S9260** 国行 S24+ | `S9260ZCS6DZI1` · `6.1.145-3254743`（Sep 22） | `umhpipe` | issue #69（由原 GhostLock 条目切换为 98260） |
| **SM-F956N** 韩版 Z Fold6 | `F956NKSS4EZK1` · `6.1.162-34343818`（Nov 5） | `fake` | 常量同 S928B EZK1 |
| **SM-S9280** 港版 S24 Ultra | `S9280ZHS4AYB3` · `6.1.75`（One UI 6.1） | `umhpipe` | issue #77 |
| **SM-S9280 / SM-S9210** 国行 DZK2 | `DZK2` · `6.1.145-3254743` | `fake` | issue #62；载荷来自 mrlihx，e1q 实机验证 |

> 11 月构建（EZK1 / DZK2 / S921B / S926B / S926N / F956N EZK1）的 UMH exec 会被内核静默丢弃（work 完成但无进程），因此这些目标改用 **`fake`** 通道（伪造 full-capability cred → worker 直接 late-load ksud）。App 侧通过 `samtimerMode` 按条目自动选择。

</details>

<details>
<summary><strong>已定标、待真机验证（GhostLock 43499 历史代际 · 9 条）</strong></summary>
<br>

| 机型 | 固件构建 | 内核 | 载荷 | 备注 |
| :--- | :--- | :--- | :--- | :--- |
| SM-S9280（港版/台版 CZA1） | `S9280ZHS4CZA1` | `6.1.128` | `cve-2026-43499-cza1` | 港台共用 |
| SM-S9280（国行 CZA1） | `S9280ZCS4CZA1` | `6.1.128` | `cve-2026-43499-cza1-chc` | 数据段偏移 `+0x10000` |
| SM-S9280（国行 CZB2） | `S9280ZCS4CZB2` | `6.1.128` | `cve-2026-43499-czb2` | 独立定标 + 32525 ksud |
| SM-S9210（国行 BYH7 · One UI 7） | `S9210ZCU4BYH7` | `6.1.99` | `cve-2026-43499-byh7` | 6.1.145 之前代际 |
| SM-S9310 / S9360 / S9380（国行 S25 · One UI 8.5） | `…ZCSCCZG1` | `6.6.98` | `cve-2026-43499-czg1` | Android 15 内核线，独立载荷 |
| SM-S928B（欧版 · One UI 8.0） | `S928BXXS4CZA1` | `6.1.128` | `cve-2026-43499-S928BXXS4CZA1` | 与港版 CZA1 同构建号但 `.rodata` 差 8 字节，**不可互换** |
| SM-S928B（欧版 · One UI 7.0） | `S928BXXU4BYD9` | `6.1.99` | `cve-2026-43499-S928BXXU4BYD9` | 独立定标 |
| SM-S928B（欧版 · One UI 6.1） | `S928BXXU4AXK5` | `6.1.75` | `cve-2026-43499-S928BXXU4AXK5` | 本 App 支持的最早 6.1 代际 |
| W9023N（国行 心系天下 W23） | `W9023ZCSAIZF1` | `5.10.236` | `cve-2026-43499-W9023ZCSAIZF1` | cape / SM8450，Android 12，beta |

</details>

<details>
<summary><strong>RootMyGalaxy 移植载荷（未实测 · 需开启「显示未经测试的载荷」）</strong></summary>
<br>

以下条目由 RootMyGalaxy 移植，运行时按 KASLR 定标，默认隐藏：

| 系列 | 平台 / 内核 | 覆盖范围 |
| :--- | :--- | :--- |
| **S23**（S9110 / S9160 / S9180） | `5.15` | 国行 FZE3 / FZG1，港版 FZE3+ |
| **S24**（S9210 / S9260 / S9280） | `6.1.145` | 国行 DZE2 / DZF2 / DZG1，港台 DZG1 |
| **S25**（S9310 / S9360 / S9370 / S9380） | `6.6` | 国行 BZA1 / BZC1 / CZF1 / CZG1，港版 CZG1 |
| **S26**（S9420 / S9470 / S9480） | `6.12` | 国行 AZG1 |
| **折叠屏** | `5.15` / `6.1` / `6.6` | Z Flip5 / 6 / 7、Z Fold5 / 6 / 7 国行，F956U 美版，F966B 欧版 |
| **心系天下** | `6.1` / `6.6` | W25 DZF2 / DZG3，W26 BZG3 / BZF1 |

</details>

> [!NOTE]
> **内核匹配与共享载荷规则**
> - 同平台（e3q / e1q）同内核构建号符号一致，可直接通用（港台同构建号共用载荷）；跨平台即使同构建号也可能有偏移差异（e3q 与 e1q 相差 11 项），详见 [known-kernel-builds.md](docs/known-kernel-builds.md)。
> - **EZIF 条目自动覆盖同内核构建号 `34343818` 的 EZJ1 / EZJB / EZJD**（仅 userspace 更新）；内核换了才需要新 target。
> - **国行 DZF2 载荷自 v3.5.0 起覆盖 DZE2–DZH3**；外版 DZE2 载荷覆盖 DZE2–DZG1。

> [!WARNING]
> **美版 S24 系列（`SM-S921U` / `SM-S926U1` / `SM-S928U` / `SM-S928U1`）暂不支持**：美版 DZF2 内核构建号与国行不同（`kmalloc_caches` `0x176c6f8` vs `0x176cbb8`）。`S926U1/XAA DZE2` 已完成定标（`cve-2026-43499-dze2-xaa`）但缺真机实测暂未随包发布；`S928U/U1` 尚未取得 boot 镜像。

---

<a id="architecture"></a>
## 引擎架构与技术原理

```mermaid
flowchart LR
    A["Shizuku / 无线调试<br/>(uid 2000 shell)"] --> B{"内核构建<br/>安全闸门"}
    B -->|"One UI 9.0 / 6.1.162<br/>及部分新构建"| C["posix-cputimers 98260<br/>(timer UAF → pipe R/W)"]
    B -->|"6.1.145 及更早"| D["GhostLock 43499<br/>(rtmutex stack UAF)"]
    C -->|"umhpipe / fake"| E["KernelSU LKM<br/>late-load"]
    D -->|"phys R/W → helper"| E
    E --> F["临时 Root 就绪<br/>BL locked=1 · KNOX=0"]
```

- **常驻 UserService 隔离**：98260 exploit 运行在 Shizuku UserService 常驻进程中，App 切到后台不会中断执行。
- **保护性停靠（Safe Park）**：失败时打印 `parking without reap (zombie held)` 为刻意保护行为，让 victim 保持 zombie 避免走入 panic 清理路径。
- **安全拆除（Safe Unlink）**：自 v3.6.2 起，parked 前会将 held victim 的 3 个 CPU-clock timerqueue 树根置空，软重启不再演变成硬重启（补丁已回提上游 [SamTimer PR #2](https://github.com/RiosWesley/SamTimer/pull/2)）。
- **按内核构建号覆盖**：判断只看 `uname -r` 中的构建号（如 `6.1.162-android14-11-34343818-abS928BXXU6EZJB` → `34343818`），userspace 小更新无需重复新增条目；内核换代时 App 会在启动前拦截提示。

### 驱动版本

| 驱动版本 | 适用场景 | 说明 |
| :--- | :--- | :--- |
| **`3.2.5 (32525)`** | 98260 引擎（默认） | **推荐**。`--ephemeral` late-load：不写 `/data/adb`、不跑 module stage、不自动打开管理器、不软重启 |
| `3.3.0 (32601)` | GhostLock 旧固件 / 实验 | 支持 SELinux 隐藏；6.1.162 上偶发 `system_server` 崩溃循环，98260 引擎**不推荐** |

驱动清单由服务端在线下发，仅对提供该驱动的固件生效，不适用时自动回退并提示。

<details>
<summary><strong>98260 载荷 per-target 目录约定（<code>targets/&lt;TAG&gt;/</code>）</strong></summary>
<br>

公共载荷为 `samtimer/libtimer`（覆盖 EZIF / EZJ1）。其他构建号按以下结构叠加，**不改动公共载荷**：

```text
app/src/main/assets/samtimer/targets/<TAG>/libtimer   # 必需：按构建号编译的载荷
app/src/main/assets/samtimer/targets/<TAG>/uhexec     # 可选：与公共版本不同才放
app/src/main/assets/samtimer/targets/<TAG>/ksud       # 可选：公共 3.2.5 无法加载时才放
```

- `<TAG>` 为完整构建号大写（如 `S9280ZCS6DZJ3`），运行时优先加载 `targets/` 目录，缺失时回退公共载荷。
- 已合入代表：`S9280ZCS6DZJ3`、`S9210ZCS6DZJ3`（社区 PR #44 + mrlihx e1q 移植，v3.7.2 起进入 `s24` 官方包）。
- 完整适配流程与 PR 规范见 [CONTRIBUTING.md](CONTRIBUTING.md)。

</details>

<details>
<summary><strong>BakaSU 实验内核模式（仅 DZH3 实测）</strong></summary>
<br>

设置中的「BakaSU 内核（实验）」开关（默认关闭）可改用三星适配的 BakaSU LKM：

- 仅在 **SM-S9280 / `S9280ZCS6DZH3`（6.1.145）** 实测通过
- 每次开机需重跑；**不要点管理器里的「安装 / 刷入」**
- 详见 [docs/bakasu-kernel-mode.md](docs/bakasu-kernel-mode.md) 及构建仓库 [BakaSU-S9280](https://github.com/NanoTurtle1145/BakaSU-S9280)

</details>

<details>
<summary><strong>技术原理详解（98260 UAF &amp; GhostLock 43499）</strong></summary>
<br>

- **posix-cputimers 98260**：`exec: Cleanup POSIX timers right after de_thread()` 的时序缺陷导致 posix-cpu-timers `timerqueue_node` 产生 UAF。通过 pipe 读写原语伪造 workqueue → `call_usermodehelper` 以 root 执行 `uhexec`，在私有 mount namespace 中 bind-mount KDP ksud 后完成 late-load（11 月新构建使用 `fake` 通道）。**全程不写 cred**，绕开 KDP/RKP/DEFEX 的凭据保护。
- **GhostLock 43499**：rtmutex 内核栈 UAF。PI futex 链死锁回滚触发错误清理路径，留下指向已释放内核栈的悬垂指针；复用该栈伪造 `rt_mutex_waiter` 获得物理内存读写，绕过 KASLR、降级 SELinux、以 root 执行 helper，最终 late-load KernelSU。

两条链路均不改动持久化分区，Bootloader 保持锁定、KNOX e-fuse 不熔断。详见 [docs/technical-principles.md](docs/technical-principles.md)。

</details>

---

<a id="caveats"></a>
## 注意事项

- **停留在已适配固件**：系统升级可能修补内核漏洞，更新前请先核对支持矩阵。
- **失败处理策略不同**：GhostLock 失败可重试多次；**98260 失败必须先重启手机**。
- **保持低负载与熄屏**：运行期间别切后台、别开省电模式，高负载会导致成功率骤降。
- **每次重启需重跑**：临时 Root 不持久化，重启后重新点击「开始 Root」。
- **用完即重启**：exploit 完成后 parked 进程会持续持有内核页，避免长期高负载（游戏 / 频繁锁屏 / 大量后台）。
- **管理器匹配官方签名**：版本错配或重签名管理器均无法正常管理模块。
- **环境隐藏副作用**：`设置 → 高级与诊断 → 隐藏 su 兼容模式` 会在 Root 后关闭 `su_compat` 以隐藏 `/system/bin/su`；副作用是 adb / Termux 中的 `su` 也会失效，直到下次重启恢复。
- **避开 6.1.162 + 3.3.0 组合**：该组合会导致 `system_server` 崩溃循环并触发整机重启。

---

<a id="building"></a>
## 构建、分系列包与发布渠道

```sh
./gradlew :app:assembleDebug    # 调试包
./gradlew :app:assembleRelease  # 发布包（需自行配置签名）
```

版本号由 Git 动态推导（`versionCode` = 提交数，`versionName` = 最近 tag），预发布渠道通过属性指定：

```sh
./gradlew :app:assembleRelease -Prms24Channel=alpha1   # 引擎 / 框架试验包
./gradlew :app:assembleRelease -Prms24Channel=beta1    # 机型 / 固件适配预览
./gradlew :app:assembleRelease -Prms24Channel=nightly  # 每日自动构建（滚动 pre-release）
./gradlew :app:assembleRelease -Prms24Channel=stable   # 正式发布
```

产物命名格式：`RootMyS24-v{版本}-{渠道}-build{versionCode}.apk`

| 分系列包（Flavor） | 说明 |
| :--- | :--- |
| `all` | 全量包（默认回退 / 旧设备入口） |
| `s24` / `s25` / `s23` / `s26` / `fold` / `w` | 仅打包对应系列已实测的载荷与驱动，体积更小 |
| `exp` | 全量载荷 + 默认开启「显示未经测试的载荷」，供测试者验证新目标 |

推送 `v*` tag 会自动触发 `.github/workflows/release.yml` 完成签名构建并发布 Release（详见 [docs/ci-release.md](docs/ci-release.md) 与 [docs/separate-builds.md](docs/separate-builds.md)）。载荷（exploit / root helper / ksud）已随仓库置于 `app/src/main/assets/`。

> [!IMPORTANT]
> **Fork 后自行编译提醒**：请在动工前阅读 [AGENTS.md](AGENTS.md) 中的「如果你是 fork 后自行编译」章节，修改统计上报端点（或置空）并使用你自己的签名 keystore，避免占用官方服务资源。

---

<a id="docs"></a>
## 项目结构与文档中心

| 目录 | 职责 |
| :--- | :--- |
| `app/src/main/kotlin/.../rootmy/` | 双引擎调度、Shizuku / 无线调试授权、载荷与驱动选择、late-load 与日志存储 |
| `app/src/main/kotlin/.../ui/` | Compose 界面（MochiUI 液态玻璃架构 + Vector `StatusHeader` 品牌横幅） |
| `app/src/main/cpp/` | Exploit 与载荷源码（按构建号存放 `targets/<TAG>/offsets.h`） |
| `app/src/main/assets/` | 随包分发的二进制载荷、脚本与开源许可证文本 |
| `manager-ui/` | 复用型管理器 UI 模块（`StatusHeader` / `Ambience` / 主题与配色） |
| `services/manager-service/` | 前台服务模块 |
| `server/` | 服务端接口（公告、载荷清单、论坛、动态 SVG 统计） |
| `tools/` | 发布流水线辅助脚本（`ci_release` / `release_flavors` / `split_assets`） |
| `docs/` | 发布说明、定标报告、技术原理、UI 规范与隐私政策 |

<details>
<summary><strong>展开完整目录树</strong></summary>
<br>

```text
RootMyS24/
├── app/                         主 App（Kotlin + Jetpack Compose + MochiUI）
│   └── src/main/
│       ├── kotlin/cn/nanoturtle/rootmys9280/manager/
│       │   ├── rootmy/          提权核心（RootViewModel / 引擎 / UserService / 载荷选择）
│       │   ├── ui/              Compose 界面（首页 / 机型页 / 设置 / 日志 / 关于 / 开源许可）
│       │   ├── data/            日志解析与偏好存储
│       │   ├── net/             服务端接口（公告 / 载荷清单 / 日志上报）
│       │   └── ipc/、di/        进程通信与依赖注入
│       ├── cpp/                 exploit 源码
│       │   ├── timer_samtimer.c       98260 UAF 公共载荷（含 safe unlink）
│       │   └── targets/<TAG>/         按构建号的 offsets.h（如 S9280ZCS6DZJ3）
│       ├── aidl/                UserService 接口（IRootService / IRootCallback）
│       ├── assets/
│       │   ├── cve-2026-43499*        GhostLock 载荷与 root helper
│       │   ├── licenses/              随包许可证全文
│       │   └── samtimer/              98260 引擎（libtimer / uhexec / 脚本 / ksud）
│       │       └── targets/<TAG>/     per-target 载荷
│       ├── res/                 多语言资源（20+ 语言）
│       └── AndroidManifest.xml
├── manager-ui/                  管理器 UI 复用模块
├── services/manager-service/    前台服务模块
├── server/                      自建接口（公告 / 载荷清单 / 论坛 / 统计）
├── tools/                       构建与发布脚本
├── docs/                        文档中心
├── .github/workflows/           CI：签名构建 + GitHub Release
└── .github/ISSUE_TEMPLATE/      Issue 模板（Bug / 成功反馈 / 功能建议）
```

</details>

### 文档导航（完整索引见 [docs/README.md](docs/README.md)）

| 分类 | 文档 |
| :--- | :--- |
| **入门** | [快速开始](#quick-start) · [贡献指南](CONTRIBUTING.md) · [授权方案](docs/auth-plan.md) · [隐私政策](docs/PRIVACY.md) |
| **支持与构建** | [机型支持矩阵](docs/support-matrix.md) · [已知内核构建](docs/known-kernel-builds.md) · [分系列构建](docs/separate-builds.md) · [CI 与发布](docs/ci-release.md) |
| **设计** | [UI 设计规范](docs/UI-GUIDELINES.md)（改界面前必读） |
| **原理** | [技术原理](docs/technical-principles.md) · [研究仓库 VULNERABILITY_ANALYSIS.md](https://github.com/NanoTurtle1145/samsung-root-research/blob/main/VULNERABILITY_ANALYSIS.md) |
| **适配方法** | [完整适配指南](docs/adaptation-guide-full.md) · [适配方法论](docs/adaptation-guide.md) |
| **定标报告** | [DZJ3 (98260)](docs/port-98260-S9280ZCS6DZJ3.md) · [S9210 DZI1](docs/port-e1q-S9210ZCS6DZI1.md) · [DZE2](docs/dze2-target-complete.md) · [CZA1](docs/cza1-target-complete.md) · [DZG1](docs/dzg1-target-complete.md) · [F741N DZE1](docs/f741n-dze1-target-complete.md) · [S928B EZIF](docs/s928b-ezif-target-complete.md) · [BYH7](docs/byh7-target-complete.md) |
| **日志与排障** | [运行日志判读](docs/run-log-analysis.md) · [成功率整理](docs/run-log-success-analysis.md) · [SM-S9380 实战](docs/sm-s9380-rmg-root-experience.md) |
| **实验** | [BakaSU 内核模式](docs/bakasu-kernel-mode.md) · [DirtyFrag 引擎规划](docs/dirtyfrag-engine-plan.md) |

---

<a id="releases"></a>
## 版本历史

| 版本 | 日期 | 要点 |
| :--- | :--- | :--- |
| [v3.8.0](docs/release-v3.8.0.md) | 2026-12-31 | **正式版**：MochiUI 0.7.0 全面迁移、98260 `fake` 通道与新 targets、实验性 CVE-2026-99491 |
| [v3.8.0-beta.359](docs/release-v3.8.0-beta.359.md) | 2026-12-12 | 纯 UI 重构预览（`refactor/md3e` 分支，引擎与载荷不变） |
| [v3.8.0-beta.1](docs/release-v3.8.0-beta.1.md) | 2026-12-05 | 撤回 alpha.4 错误拦截；EZK1 / F9560 / W9025 支持 |
| [v3.7.2](docs/release-v3.7.2.md) | 2026-11-28 | DZJ3 提升为已实测并进入 `s24` 官方包；扩展至 SM-S9210（e1q） |
| [v3.7.0](docs/release-v3.7.0.md) | 2026-11-28 | 正式版：KernelSU 3.3.1 KDP、S24 FE 定标、内核构建安全闸门、页面重构 |
| [v3.6.3](docs/release-v3.6.3.md) | 2026-11-10 | 运行日志本机存档 + 日志编号、独立历史日志页 |
| [v3.6.0](docs/release-v3.6.0.md) | 2026-11-07 | 新增 posix-cputimers 98260 引擎（双引擎切换） |

<details>
<summary><strong>查看更多历史版本</strong></summary>
<br>

| 版本 | 日期 | 要点 |
| :--- | :--- | :--- |
| [v3.8.0-alpha.3](docs/release-v3.8.0-alpha.3.md) | 2026-12-05 | EZK1 重新定标（三处 `+0x1c`），恢复 98260 支持（untested） |
| [v3.8.0-alpha.2](docs/release-v3.8.0-alpha.2.md) | 2026-12-05 | 新增 SM-F9560 Z Fold6 DZJ1；UFEZJ6 载荷待重编 |
| [v3.8.0-alpha.1](docs/release-v3.8.0-alpha.1.md) | 2026-12-01 | 引擎更名 posix-cputimers 98260 + 强制引导；W9025 DZJ1 / S24 FE UFEZJ6 |
| [v3.7.1](docs/release-v3.7.1.md) | 2026-11-28 | 修复 3.7.0 载荷打包：补回 DZJ3 / S24 FE 等 9 条目到 `all` / `exp` |
| [v3.7.0-alpha.1](docs/release-v3.7.0-alpha.1.md) | 2026-11-20 | alpha：KernelSU 3.3.1 KDP（含 One UI 9）、机型页自动检测 |
| [v3.6.4-beta.1](docs/release-v3.6.4-beta.1.md) | 2026-11-14 | 预发布：per-target 载荷（首个 DZJ3）、#35 禁用模块改 `disable` 标记 |
| [v3.6.2](docs/release-v3.6.2.md) | 2026-11-08 | 安全拆除（软重启不再硬重启）、一次开机一次尝试强制 |
| [v3.5.x](docs/README.md#二发布说明) | 2026-10 | KSU 3.3.0 适配、欧版 EZIF 支持、BakaSU 实验、地区分组等 |

</details>

完整发布归档见 [docs/README.md — 发布说明](docs/README.md#二发布说明)。

---

<a id="telemetry"></a>
## 项目数据

> [!NOTE]
> 以下为匿名聚合统计（来自 App 内可选的运行日志共享）：不含 IP、城市或任何设备标识；图表由项目服务器约每 30 分钟动态生成。

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=summary" alt="使用统计" width="100%">
</p>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=outcome" alt="运行结果构成" width="100%">
</p>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=firmware" alt="固件构建分布" width="100%">
</p>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=overview" alt="仓库概览" width="100%">
</p>

<details>
<summary><strong>更多图表（地区分布 / Star 增长 / Issue-PR 历史 / Release 下载量）</strong></summary>
<br>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=country" alt="用户地区分布" width="100%">
</p>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=stars" alt="Star 增长历史" width="100%">
</p>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=activity" alt="Issue / PR 历史" width="100%">
</p>

<p align="center">
  <img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=downloads" alt="Release 下载量" width="100%">
</p>

</details>

---

<a id="credits"></a>
## 开源组件与致谢

### 安全研究与 Root 生态

- [CVE-2026-43499](https://github.com/NebuSec/CyberMeowfia/tree/main/IonStack/CVE-2026-43499) 安全研究（IonStack / NebuSec）
- [SamTimer](https://github.com/RiosWesley/SamTimer) — 98260 引擎参考实现（安全拆除补丁已回提 [PR #2](https://github.com/RiosWesley/SamTimer/pull/2)）
- [mrlihx/galaxy-s24-e1q-dzj3-temp-root](https://github.com/mrlihx/galaxy-s24-e1q-dzj3-temp-root) — DZJ3 在 SM-S9210（e1q）上的移植与真机验证
- [Root-My-Galaxy](https://github.com/BuSung-dev/Root-My-Galaxy) / [Root-My-Galaxy-Payloads](https://github.com/BuSung-dev/Root-My-Galaxy-Payloads) — 免解锁 Root 参考工程与载荷（Apache-2.0）
- [KernelSU](https://github.com/tiann/KernelSU)（GPL-2.0 / GPL-3.0）· [Zygisk-Next](https://github.com/Dr-TSNG/ZygiskNext) · [LSPosed](https://github.com/LSPosed/LSPosed)（GPL-3.0）· [KnoxPatch](https://github.com/salvogiangri/KnoxPatch)
- 感谢所有提交 Issue、日志与协助测试新固件的社区用户

### 客户端主要开源依赖

| 项目 | 用途 | 许可证 |
| :--- | :--- | :--- |
| [MochiUI (`mochi-compose`)](https://github.com/feice11/mochi-compose) | 液态玻璃 Compose 组件库、统一导航与转场 | `Apache-2.0` |
| [Lucide Icons](https://lucide.dev) | 矢量图标集（经 `mochi-icons` 打包） | `ISC` |
| [Vector](https://github.com/JingMatrix/Vector) | `StatusHeader` 品牌横幅与外观框架来源 | `GPL-3.0` |
| [Shizuku](https://github.com/RikkaApps/Shizuku) | ADB / Shell 授权通道与 UserService 绑定 | `Apache-2.0` |
| [AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) | 无线调试 TLS 所需的隐藏 API 解除库 | `Apache-2.0` |
| [AndroidX &amp; Jetpack Compose](https://developer.android.com/jetpack/compose) | Core、Lifecycle、WebKit、Material 3、Navigation 3 | `Apache-2.0` |
| [Kotlin &amp; kotlinx](https://github.com/JetBrains/kotlin) | 协程与序列化运行时 | `Apache-2.0` |
| [OkHttp &amp; DoH](https://square.github.io/okhttp/) · [Coil 3](https://coil-kt.github.io/coil/) · [Gson](https://github.com/google/gson) | 网络请求、DoH 解析、图片加载、JSON 解析 | `Apache-2.0` |
| [Bouncy Castle](https://www.bouncycastle.org/) | 无线调试 TLS 自签名 X.509 证书与加密 | `MIT` |

> App 内「**关于 → 使用到的开源项目**」可离线查看完整许可证全文。

---

## License

本项目采用 **[GNU General Public License v3.0](LICENSE)** 许可证发布。第三方组件许可证详见 App 内开源许可页面、[docs/README.md](docs/README.md) 以及各载荷目录中的声明。
