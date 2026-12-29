# S9280ZCS6EZL2（国行 S24 Ultra / e3q）98260 target build

- 固件：`S9280ZCS6EZL2`（One UI 9.0 / Android 17，2026-12-21 构建），`/proc/version`：
  `Linux version 6.1.162-android14-11-3610365-abS9280ZCS6EZL2 ... #1 SMP PREEMPT Mon Dec 21 09:36:28 UTC 2026`
- `boot.img` 来自 `SAMFW.COM_SM-S9280_CHC_S9280ZCS6EZL2_fac.zip` 的 AP 包；boot header v4，内核在偏移 `0x1000`，
  大小 `0x245fa00`（38,140,416 B），sha256 `473bd68482bdb8ff1b64de2125e3596628732e7b28146951693ae94614aa6897`。
- `vmlinux-to-elf`：107,608 symbols，base `0xffffffc008000000`。
- **与 S9280ZCU6EZK5 同一套常量**（构建号同为 `3610365`，12-21 重建）：
  - timer site `0xffffffc00819395c`、cred site `0xffffffc0080e5324`、task site `0xffffffc0080ac27c`
  - `UMH_EXEC_WORK_STATIC 0xffffffc0080d3bfc`，全部静态数据符号（selinux_state / panic_on_warn /
    system_unbound_wq / creds_fast_hash / kdp_enable / root_user / init_user_ns / init_ucounts /
    init_groups / anon_pipe_buf_ops）与 EZIF/EZK1/EZK5 相同
  - BTF：task_struct 0x12c0、cred@0x838、loginuid@0x8f8、cred 0xb0、k_itimer 0x108、
    signal_struct.posix_cputimers 0x120、workqueue dfl_pwq 0xb0、pipe bufs 0xa8（均一致）
- 98260 仍在：`begin_new_exec` 仍按 exec_mmap → posix_cpu_timers_exit → exit_itimers →
  flush_itimer_signals 的顺序清理（未回灌 de_thread 修复）。
- 与 EZK5 的差异：镜像 38.1 MB 中约 6.4 MB 字节不同（LTO 重排/局部改动）；helper 函数
  （memmove/memset/timerqueue_del/spinlock 等）整体位移 +0xF8/+0x100，`esp4_init`/`esp6_init`
  的行号 +1；七个关键函数的调用目标仍解析到同名函数，载荷不依赖这些地址。

## 载荷

**直接复用** `targets/S9280ZCU6EZK5/libtimer`（mrlihx EZK5 std 构建，63,816 B，
sha256 `6759f4acd67393130271f6dbb0499ae4d50441adbaaac1e3b3b8788997d33a6`），按设备构建号
（`ro.build.version.incremental = S9280ZCS6EZL2`）自动选中。运行模式 `umhpipe`，
ksud 用公共 `ksud-32525`。

> 如果没有这个 target 目录，App 会按构建号把 EZL2 匹配到 `S9280EZK5` 条目，
> 却因 `targets/S9280ZCS6EZL2/libtimer` 缺失而回退到公共 `samtimer/libtimer`
> （EZIF 常量，三处地址差 0x1c）→ 不要依赖回退。

## 状态

- **已真机验证**（SM-S9280 国行 / S9280ZCS6EZL2，2026-12-29）：umhpipe（本 target libtimer，
  sha256 `6759f4ac…`）+ KernelSU 3.2.5（32525）成功；`su -c id` → `uid=0 … context=u:r:ksu:s0`，
  `getenforce`=Enforcing，`/proc/modules` 有 `kernelsu`；`/data/adb/ksu/.allowlist` 与模块沿用。
- 对应 issue：#80 后续（S9280ZCS6EZL2）。
