# 内核构建号 ≠ 内核身份（EZK1 事故）

## 结论

`uname -r` 里的 `-<build>-` 数字**不能唯一标识内核**。三星会在不改变这个数字的情况下重编内核：

| 固件 | `uname -r` | 构建时间（/proc/version） | 98260 可用？ |
|---|---|---|---|
| S928BXXU6EZIF | `6.1.162-android14-11-34343818-abS928BXXU6EZIF` | **Sep 19 08:12 UTC 2026** | ✅ 已实测 |
| S9280ZHS6EZJ1 | `6.1.162-android14-11-34343818-abS9280ZHS6EZJ1` | **Oct 21 07:29 UTC 2026** | ✅ 已实测 |
| S928BXXS6EZK1 | `6.1.162-android14-11-34343818-abS928BXXS6EZK1` | **Nov  9 00:05 UTC 2026** | ❌ 实测 4 秒重启 |

三者的版本串只有机型后缀不同、构建号完全相同，但 EZK1 是 11 月重编的内核；
从行为看大概率 backport 了 posix-cpu-timers 的修复，98260 载荷打上去会硬重启。

## App 的处理

`RootViewModel` 里加了两道闸门（`coversBuild`）：

1. **构建码黑名单** `KNOWN_BAD_BUILD_CODES = {"EZK1"}` —— 从 `getprop` 拿，任何情况下都生效
2. **内核构建日期黑名单** `KNOWN_BAD_KERNEL_BUILD_DATES = {"2026-11-09"}` ——
   日期从 shell 侧 `cat /proc/version` 解析（app 域读不到该文件，走 `shellExecutor`），
   在机型页 `refreshKernelBuildDate()` 刷新

任一命中 → 98260 条目对该设备不可选，机型页顶部显示红色提示：
「当前内核构建（…）已知无法使用 98260：EZK1 实测 4 秒重启，请勿重试」。

机型页同时会显示 `Kernel build 2026-10-21` 这样的日期，便于用户反馈时直接对照。

## 以后加新固件

- 同一个构建号出现**新的构建日期**时，先当作「未知内核」：不要直接复用旧载荷
- 拿到该固件的 `boot.img` 后做 vmlinux diff（`do_timer_create`、`posix_cpu_timer_del` …），
  确认 98260 是否还在，再决定定标还是标为不支持
- 若确认不可用，把构建码加进 `KNOWN_BAD_BUILD_CODES`，把日期加进 `KNOWN_BAD_KERNEL_BUILD_DATES`

## 更正（2026-12-01）：EZK1 **没有**修复 98260

此前（11-30）根据"EZK1 打 EZIF 载荷 4 秒重启"判断 98260 已被修复，这个结论是**错的**。
p1pkin 在 #53 指出 XDA 上已有 98260/SamTimer 在 EZK1 上成功的案例；重新分析后确认：

- EZK1 是 **重建内核**（`#1 SMP PREEMPT Mon Nov 9 00:05:06 UTC 2026`，EZIF 是 `Sep 19`）
- 旧 EZIF 载荷的静态地址与 EZK1 不匹配 → 写错地址 → 4 秒重启，**不是漏洞被修**
- 因此 EZK1 只需要 **per-build 定标**（和 S24 FE 一样），定标后 98260 可以恢复支持

当前处理：

- App 仍按构建码 `EZK1` 临时拦截 98260（防止用户用旧 EZIF 载荷触发重启），
  提示文案改为"专用载荷正在定标"
- 拿到 `S928BXXS6EZK1` 的 `boot.img` 后：kallsyms + BTF + 三处 `kmem_cache_alloc`
  调用点重新定标 → `targets/S928BXXS6EZK1/libtimer` → 解除拦截
- 此前"降级 EZJ1"的建议作废：不需要降级

> 教训：同构建号 + 不同构建日期只能说明"内核被重编"，不能直接推断"漏洞被修复"；
> 必须看 vmlinux 或真机验证，再用 XDA/社区证据交叉验证。

## 国行（CHC）DZJ3 之后的固件：两条链都已修复（2026-12-05 补充）

维护者确认：**国行固件从 DZJ3 之后（不含 DZJ3 本身）开始，98260（posix-cputimers）和
43499（GhostLock）两条链都被修复**，包括但不限于：

| 构建 | 内核 release | 说明 |
|---|---|---|
| S9280ZCS6DZK1 / S9280ZCS6DZK2 | 6.1.145-…-3254743 | 修复，无法 root |
| S9210ZCS6DZK2 | 6.1.145-…-3254743 | 修复，无法 root |

关键补充：**rev bit 仍然是 4**，也就是 bootloader 不会阻止回滚 —— 可以 Odin 刷回同 CSC 的
DZJ3 固件后再用本工具。App 从 v3.8.0-alpha.4 起对这类机器：

- 不再展示任何 98260 / GhostLock 条目（`coversBuild` 直接判不覆盖）
- 在机型页显示明确提示：已修复两条链，只能回滚到 DZJ3

> 注意：国际版 EZK1（S928BXXS6EZK1 / S928WVLU6EZK1 / S928U1UES6EZK1）是重建内核，
> 98260 未被修复，**不属于**本节的「已修复」范畴，仍按 EZK1 专用 target 支持。
