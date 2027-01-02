# RootMyS24 v3.8.0-beta.380

beta 预发布（机型/固件适配预览）。本版合并社区 PR #86，并接入两项目前**尚未真机验证**的载荷
（按约定只在 `all` / `exp` 测试包分发，且默认隐藏，需在设置里打开「未经测试的载荷」才显示）。

## 新增 / 变更

### PR #86：SM-S9280 国行 One UI 9.0（内核 6.1.162-3610365）98260 target

- **S9280ZCU6EZK5（EZK5）**、**S9280ZCS6EZL2（EZL2）**：与 EZK1 同套 98260 定标（三处调用点 +0x1c），
  载荷使用 `umhpipe` 模式 + KernelSU 3.2.5。PR 作者已真机验证：
  `su -c id` 返回 `uid=0 context=u:r:ksu:s0`。两条目 `tested=true`，进入 `s24` / `all` / `exp`。
- 自动推荐增加构建码精确匹配优先（同构建号的 EZK5 / EZL2 不会互相盖过）。
- `SamTimerUserService` 合入 3.2.5 软重启修复（`post-fs-data` + `services` + `ctl.restart zygote` + `boot-completed`），
  日志页「软重启（加载模块）」在 3.2.5 上也可用。
- 98260 成功日志补充软重启提示。

### S9260 港版 S24+ CZC1：98260 定标（未实测）

- 新增 `S9260ZHS5CZC1` 的 98260 载荷（内核 6.1.128 / `31999054`）：按社区提供的 CZC1 定标报告，
  将 17 个常量移植到当前 `timer_samtimer.c`（保留 `RMS_PHYS_SCAN` 与 `safe_unlink_held` 修复）。
- 条目 `S9260CZC1_98260`（`tested=false`，仅 `all` / `exp`）；原 GhostLock 条目保留不变。
- **未真机验证**；且随附 ksud 的 vermagic 未必匹配 `31999054`，首次触发存在失败甚至 panic 风险。

### CVE-2026-99491：Wacom HID `touch_input` UAF 新引擎（未实测）

- 新增独立引擎 `WACOM_HID_99491`（CVE-2026-99491，影响 6.1.162、6.1.193 修复），
  用户态载荷 `cve-2026-99491` 运行时从 `/proc/kallsyms` 解析符号，无硬编码内核地址。
- 实验条目 `S9280EZL2_99491`（`tested=false`，仅 `all` / `exp`）与 98260 的 `S9280EZL2` 并存，互不替代。
- **未真机验证**：触发 Wacom HID UAF 可能 panic，默认不推荐、需手动启用未经测试的载荷。

## 已知问题

- 上列「未实测」条目均未在真机上运行；`all` / `exp` 默认隐藏，开启测试载荷开关后可见。
- 99491 引擎使用 KSU 3.3.2（`ksud-332-99491`），与 98260 的 3.2.5 不同。

## 兼容性

- 签名与正式版一致（官方 keystore），可直接覆盖安装。
- 支持机型 / 固件列表其余部分与 v3.8.0 相同。
