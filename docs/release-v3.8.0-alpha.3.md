# RootMyS24 v3.8.0-alpha.3

预发布（alpha）。重点：**EZK1（2026-11 重建内核）按 boot.img 重新定标，恢复 98260 支持**。

## EZK1 支持（#53/#63）

不再把 EZK1 当作"98260 已修复"永久拦截。用 p1pkin 提供的
`S928U1UES6EZK1` boot.img 恢复 vmlinux 后对比 EZIF：

| 项 | EZIF (Sep 19) | EZK1 (Nov 9) |
|---|---|---|
| `k_itimer` 大小 / `it_signal` | 0x108 / 0x60 | 0x108 / 0x60（同） |
| `cred` 大小 / `uid` | 0xb0 / 0x4 | 0xb0 / 0x4（同） |
| `task_struct.cred` | 0x838 | 0x838（同） |
| `SELINUX_STATE` / `PANIC_ON_WARN` | 同 | 同 |
| `do_timer_create` 分配点 | 0x8193940 | **0x819395c（+0x1c）** |
| `prepare_creds` 分配点 | 0x80e5308 | **0x80e5324（+0x1c）** |
| `call_usermodehelper_exec_work` | 0x80d3be0 | **0x80d3bfc（+0x1c）** |

结论：EZK1 只是重编导致三处地址 +0x1c，结构体布局没变。已生成：

- `targets/S928BXXS6EZK1/libtimer`
- `targets/S928WVLU6EZK1/libtimer`
- `targets/S928U1UES6EZK1/libtimer`
- `targets/S928USQU6EZK1/libtimer`
- 条目 `S928BEZK1`（**untested，先进 all/exp**，等真机反馈后转 s24）

安全网：未放 target 的 EZK1 变体（未来新构建串）会在开跑前被拦下
（`hasPerTargetLibtimer` 守卫），不会回退到 e3q 旧载荷重启。

## 已知问题

- EZK1 载荷来自 `timer_samtimer.c` + 上述常量，启用 `RMS_PHYS_SCAN`；尚未真机验证
- S24 FE UFEZJ6 载荷仍需按 BTF diff 重编（alpha.2 说明）
- M56 / DZK2 待定标
