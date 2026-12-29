# S9280ZCU6EZK5（国行 S24 Ultra / e3q）98260 target build

- 固件：`S9280ZCU6EZK5`（One UI 9.0 / Android 17，2026-11-30 构建），`/proc/version`：
  `Linux version 6.1.162-android14-11-3610365-abS9280ZCU6EZK5 ... #1 SMP PREEMPT Mon Nov 30 07:33:09 UTC 2026`
- `boot.img` 来自 `SAMFW.COM_SM-S9280_CHC_S9280ZCU6EZK5_fac.zip` 的 AP 包；boot header v4，内核在偏移 `0x1000`，
  大小 `0x245fa00`（38,140,416 B），sha256 `9e59d07b…6753189`。
- `vmlinux-to-elf`：107,609 symbols，base `0xffffffc008000000`。
- 3 处 `kmem_cache_alloc` 返回地址（capstone 反汇编）：
  - timer site `0xffffffc00819395c`（do_timer_create+0xa8，`bl kmem_cache_alloc` @ `…193958`）
  - cred site `0xffffffc0080e5324`（prepare_creds，`bl` @ `…0e5320`）
  - task site `0xffffffc0080ac27c`（dup_task_struct，`bl kmem_cache_alloc_node` @ `…0ac278`）
- 与 EZIF/EZK1 的关系：三处调用点与 `S928BXXS6EZK1` **完全相同**（相对 EZIF 为 +0x1c），
  `call_usermodehelper_exec_work` = `0xffffffc0080d3bfc`，全部静态数据符号一致
  （selinux_state / panic_on_warn / system_unbound_wq / creds_fast_hash / kdp_enable /
  root_user / init_user_ns / init_ucounts / init_groups / anon_pipe_buf_ops）；
  BTF：task_struct 0x12c0、cred@0x838、loginuid@0x8f8、cred 0xb0、k_itimer 0x108、
  signal_struct.posix_cputimers 0x120、workqueue dfl_pwq 0xb0、pipe bufs 0xa8 均与 EZIF 一致。
- 98260 仍在：`begin_new_exec` 的清理顺序为 exec_mmap → posix_cpu_timers_exit → exit_itimers
  → flush_itimer_signals（未回灌上游 de_thread 修复）。
- 备注：EZK5 与 EZK1 镜像并非逐字节相同（do_timer_create 内 posix_clocks 表基址 0x4d0 vs 0x4d8，LTO 布局
  有数处小差异），但载荷用到的所有地址/结构偏移一致，载荷不依赖该表偏移。

## 载荷

用 [mrlihx/galaxy-s24-root](https://github.com/mrlihx/galaxy-s24-root) 的 **EZK5 profile**
（`native/timer-dzj3-apk.c` + `native/offsets_ezk5.h`，其 `offsets_ezk5.h` 与本文件常量逐项相同）
构建的 **std** 载荷：

```
libtimer = libtimer_std_ezk5.so
  63,816 B, sha256 6759f4acd67393130271f6dbb0499ae4d50441adbaaac1e3b3b8788997d33a6
  编译：aarch64-linux-android34-clang -O2 -fPIE -fno-stack-protector -pie -s \
        -Wl,--build-id=none -DROOT_OFFSETS_HEADER='"offsets_ezk5.h"'   (NDK r28c)
```

- 运行模式 `umhpipe`：伪造 work_struct → `system_unbound_wq` → `/system/bin/sh` +
  `umh_action.sh`（脚本由 payload 自己写入 `/data/local/tmp/samtimer/`）→ 把 ksud
  bind-mount 到 `/system/bin/logcat` → late-load。**不写 kdp_enable**。
- 复用公共 `ksud-32525`（4,879,856 B，sha256 `1b92611d…75015b`）、公共 uhexec 与 App 的 staging。
- 上游相关许可：SamTimer（MIT）/ RootMyGalaxy-Payloads（Apache-2.0）/ KernelSU（GPL-3.0），
  见 mrlihx 仓库 `THIRD_PARTY_NOTICES.md`。

## 为什么不用 `fake` 通道

同一份定标在 `fake` 载荷（`timer_samtimer.c`，启用 `RMS_PHYS_SCAN=1`）上会在
`kdp_enable_alias` 阶段 panic：fake 路径要把 `kdp_enable` 清零（走 linear-map 别名
`0xffffff7f80000000 + 0xa8000000 + slide + 0x17c5f18`），EZK5（与 EZK1 相同）在这个
8 字节写下时内核直接重启，日志停在 plant 的 `burst hit=1` 与 `reaped` 之间。
EZK1 的 issue #79 日志是同一签名（`alias=0xffffff80298c5f18`，slide 0x100000）。

## 状态

- **已真机验证**（SM-S9280 国行 / S9280ZCU6EZK5，2026-12-28）：umhpipe + KernelSU 3.2.5（32525）
  成功拿到 root（`su -c id` → `uid=0(root) … context=u:r:ksu:s0`，SELinux Enforcing，
  `/proc/modules` 有 `kernelsu` 模块，管理器 v3.2.5 正常显示；超级用户列表与模块沿用原有
  `/data/adb`，不写 boot、BL 仍锁定）。
- 对应 issue：#80。
