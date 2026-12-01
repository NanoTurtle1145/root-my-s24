# RootMyS24 v3.8.0-alpha.1

预发布（alpha）。三块内容：**引擎更名 + 强制引导 98260**、**新增 W9025 DZJ1 / S24 FE UFEZJ6 支持**、**EZK1 结论更正**。

## 1. 引擎更名：posix-cputimers 98260

98260 引擎的正式名称统一为 **posix-cputimers 98260**（CVE-2026-98260 / posix-cpu-timers UAF）。

- 引擎选择、运行日志、README/文档里的旧名 `SamTimer` / `98260 UAF` 全部替换
- `SamTimer` 仅保留为**实现参考**的致谢，不再是引擎/项目名
- 内部枚举同步改为 `POSIX_CPUTIMERS_98260`（日志里写 `引擎: posix-cputimers 98260`）

## 2. 强制引导 98260（普及）

云端统计（8,030 条运行日志）显示：

| 引擎 | 运行 | 执行成功率 |
|---|---:|---:|
| GhostLock 43499 | 6,385 | **37.0%** |
| posix-cputimers 98260 | 1,483 | **95.3%** |

且在新内核上 GhostLock 已基本失效：DZJ3 0%、EZJ1 2.7%、EZJB 5.1%。

因此：

- **开跑前硬拦截**：自动检测推荐 98260、用户却选了 GhostLock → 直接报错并提示回机型页用「推荐配置」，不会触发 exploit
- **引擎选项卡劝退**：该固件有 98260 标定载荷时选 GhostLock，界面显示红色提示「该内核的 GhostLock 43499 已修复/基本不可用（云端实测 0%–5%）」

## 3. 新增机型支持

### W9025 国行 心系天下 W25 · DZJ1（issue #58）

社区实测 `W9025ZCS4DZJ1` 与 `S9280ZCS6DZJ3` 是同一份内核二进制
（107,299 符号、BTF 5,982,931 B、关键符号偏移一致）：

- 新增 `targets/W9025ZCS4DZJ1/libtimer`（复用 DZJ3 载荷）
- 条目：**W9025 国行 心系天下 W25 · DZJ1**（posix-cputimers 98260 / 3.2.5，`tested=true`）
- 43499 在该内核已修复，只走 98260

### S24 FE 欧版 · S721BXXUFEZJ6（issue #51）

用户提供 boot.img，恢复 vmlinux 后确认其 kallsyms / BTF 与
`S721BXXUEEZIF`（已定标的 r12s 目标）**完全一致**，只是 2026-10-19 重编：

- 新增 `targets/S721BXXUFEZJ6/libtimer`（复用 r12s 载荷）
- 条目：**SM-S721B 欧版 S24 FE · EZJ6**（目前 `tested=false`，先放 all/exp 观察）
- 此前失败原因：没有该 target 目录 → 回退到 e3q 公共 libtimer

## 4. EZK1 结论更正（重要）

此前 3.7.0-alpha.4 起把 **EZK1 判定为"98260 已修复"并永久拦截**，这个结论是**错的**：

- EZK1 是**重建内核**（`Mon Nov 9 00:05:06 UTC 2026`），旧 EZIF 载荷地址不匹配 → 4 秒重启
- XDA 已有 98260/SamTimer 在 EZK1 上成功的案例（社区反馈）
- 因此 EZK1 只是**需要 per-build 定标**，不是漏洞被修

本版处理：

- App 仍按构建码 `EZK1` **临时拦截** 98260（避免用户继续用旧 EZIF 载荷触发重启），
  但文案改为「EZK1 是重建内核，现有载荷地址不匹配会重启，专用载荷正在定标」
- 撤回「降级到 EZJ1」的建议
- 拿到 `S928BXXS6EZK1` boot.img 后按 FE 流程定标，随后解除拦截

## 5. 其他

- 撤回 `KNOWN_BAD_KERNEL_BUILD_DATES` 里的 2026-11-09（错误结论）
- 已关闭/重开的 issue：#53/#59 重开等待定标；#54/#55 更正说明

## 已知问题

- EZK1：等 boot.img 定标
- SM-M566B（Exynos 1480）：98260 链能跑到 plant，但缺 M56 target，定标中
- S24 FE r12s：物理基址需要 `RMS_PHYS_SCAN` 扫描（alpha.3 起），仍需真机确认
- DZJ3 cred 写入未生效（#52）：cred 选择逻辑待改
