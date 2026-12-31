# RootMyS24 v3.8.0

> **2026 岁末正式版**。相较 v3.7.2，本版完成客户端向 **MochiUI 0.7.0 液态玻璃架构**的全面迁移，大幅扩展 **posix-cputimers 98260** 覆盖范围并接入 `fake` 通道与 PR #75 扫描修复，同时在 `all` / `exp` 测试包中实验性引入 **CVE-2026-99491（Wacom HID `touch_input` UAF）** 引擎。

## ✨ 主要更新

### 1. 界面全面迁移至 MochiUI 0.7.0
- **液态玻璃视觉与统一导航**：采用 `MochiTabScaffold` + `MochiNav3Display` 作为唯一导航体系，移除旧版悬浮球与双导航切换冲突；底栏、面板与弹窗支持 AGSL 液态玻璃及顶栏滚动模糊。
- **保留品牌横幅**：完整保留主页全出血 `StatusHeader`（`Ambience` 粒子背景、状态变形徽章、外观/语言快捷入口），并改为 `FlowRow` 自适应换行，修复英文长状态词挤压右侧图标的问题。
- **全新 Mochi 外观与导航面板**：外观面板迁移为原生 `MochiSheet`，新增 **Monet / iOS 26** 配色切换、**液态玻璃**、**顶栏滚动模糊**、**AMOLED 纯黑**、**滚动收起底栏**及**面板顺序与显隐管理**，切换配色平滑过渡不再重建界面树。
- **分段选择器暗色对比度修复**：修正深色/AMOLED 模式下 `MochiSegmentedControl` 底槽与滑块亮度反相的问题。
- **日志页与关于页细节**：
  - 日志页顶部标题、状态元信息（运行指示、行数、可点击复制的日志编号）与 6 个带图标的操作按钮常驻固定，日志区改为紧凑分组终端行距。
  - 关于页新增 **「使用到的开源项目」** 列表（共 12 项，含 MochiUI `Apache-2.0`、Lucide Icons `ISC`、Shizuku `Apache-2.0` 等）与离线完整许可证查看器。
  - 独立子 Activity（固件选择、历史运行日志）启用从左向右横向平推退出转场。

### 2. posix-cputimers 98260 引擎扩展与 `fake` 通道
- 接入 **PR #75 `RMS_PHYS_SCAN` 扫描停止修复**并重建 EZK1 / S24 FE 载荷（issue #79）。
- 接入 **`fake` 通道**（伪造 full-capability cred → worker 直接 late-load ksud），解决 11 月新构建中 UMH exec 被内核静默丢弃的问题，App 按条目 `samtimerMode` 自动选择。
- 相对于 v3.7.2，新增或更新以下 98260 target：
  - **已实测 / 推荐**：`W9025DZJ1`、`F9560DZJ1`
  - **新增（`untested`，仅 `all` / `exp` 渠道）**：`S921B EZK1`（e1s Exynos，PR #75 验证 `fake` 可 `KSU_LOADED`）、`S921E DZK1`（#66）、`S926B/N EZK1`（#60/#72）、`S926N EZJB`（#60）、`S9260 DZI1`（#69）、`F956N EZK1`、`S9280 AYB3`（6.1.75 / One UI 6.1，#77）、`S9280 / S9210 DZK2`（#62，mrlihx e1q 载荷）、`S928B/W/U1/U EZK1`、`S721B S24 FE`（EZJ6 / EZIF，#49/#51）

### 3. 实验引擎：CVE-2026-99491（Wacom HID `touch_input` UAF）
- 新增 `WacomHid99491UserService`（Shizuku UserService 常驻进程）与 `S9280EZL2` 条目（**`tested = false`，仅随 `all` / `exp` 分发**）。
- 载荷无硬编码内核地址，通过 `/proc/kallsyms` 运行时解析，自带 KernelSU 3.3.2 late-load。

### 4. 匹配、工程与文档
- 固件条目新增 **`Build.MODEL` 校验**，避免跨机型误配（issue #76）。
- 按设备构建号优先选择 per-firmware 载荷（issue #65）。
- **实测状态单一事实源**：载荷 `tested` 状态仅以本地代码 `RootViewModel.FirmwareVersion.tested` 为准，不再读写 VPS 快照。
- 全面美化并同步四语 README（简体中文 / 繁體中文（台灣） / 繁體中文（香港） / English），新增 Mermaid 双引擎架构图与开源依赖表。

## ⚠️ 已知限制与注意事项

- **98260 引擎一次开机只跑一次**：失败或软重启后务必先重启手机再试。
- **6.1.162 固定使用 KSU `3.2.5 (32525)` 驱动**：`3.3.0` 在 6.1.162 上可能导致 `system_server` 崩溃循环。
- **CVE-2026-99491 尚未在本 App 真机验证**：触发 UAF 存在 panic / 重启风险，仅在 `all` / `exp` 包提供，切勿作为默认推荐。
- **切勿在 KernelSU 管理器内点击「安装 / 刷入」**：那是永久写 `boot` 操作，锁定 BL 上有变砖风险。

## 📦 分系列安装包与校验

| 文件 | 适用范围 |
| :--- | :--- |
| `RootMyS24-v3.8.0-build<code>.apk` | 全量包（`all`，兼容旧入口与全部载荷） |
| `RootMyS24-v3.8.0-build<code>-s24.apk` | S24 系列已实测载荷（体积最小，推荐） |
| `RootMyS24-v3.8.0-build<code>-fold.apk` | 折叠屏已实测载荷 |
| `RootMyS24-v3.8.0-build<code>-exp.apk` | 全量包，默认开启「未经测试的载荷」供测试者使用 |

全部 flavor `versionCode` 与签名一致，可互相覆盖安装。完整 SHA-256 校验值见 Release 附带的 `SHA256SUMS.txt` 或服务器清单 `latest.json`。
