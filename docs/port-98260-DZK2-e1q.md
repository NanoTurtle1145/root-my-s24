# DZK2 定标记录（SM-S9210 / e1q）

目标设备：SM-S9210 国行（e1q）
固件：`S9210ZCS6DZK2`（2026-12-01 发布，安全补丁 2026-10-05，BL 版本 6）
内核：`6.1.145-android14-11-3254743-abS9210ZCS6DZK2`
内核 Image SHA-256：`756212305e70c7d8b255fedb57e91f2bfda525a9279f1223b67651ef94734153`
内核 Image 大小：38,005,248 B
CVE：CVE-2026-98260

## 与 DZJ3 的关系

同一 LTS（6.1.145）与同一内核 changelist（3254743），但**镜像并非同一份**：

| | DZJ3 | DZK2 |
|---|---|---|
| Image SHA-256 | `ab5fff43ac00…385a99` | `756212305e70…734153` |
| kallsyms 符号数 | 107,299 | 107,303 |
| `.text` 代码地址 | 基准 | 关键点迁移（见下） |
| `.data` 静态符号 | 基准 | **完全一致** |

结论：三星在 `.text` 前段新增了约 0xBC 字节代码，`.data` 起始页对齐吸收了这部分增长，因此数据段符号与结构体布局全部保持不变。

## 比对结果

静态数据符号（BTF / symtab 双验证），全部一致，无需修改：

```
selinux_state        0xffffffc00a521588
panic_on_warn        0xffffffc00a23ae08
system_unbound_wq    0xffffffc00a23ae60
creds_fast_hash      0xffffffc00a5a5c90
root_user            0xffffffc00a260c80
init_user_ns         0xffffffc00a2609f0
init_ucounts         0xffffffc00a262458
init_groups          0xffffffc00a261fa0
anon_pipe_buf_ops    0xffffffc009219d90
```

代码地址（本次更新）：

| 常量 | DZJ3 | DZK2 | 变化 |
|---|---|---|---|
| `STATIC_TIMER_SITE` / `TIMER_SITE_LOW21` | `0x193464` | `0x193520` | +0xBC |
| `CRED_SITE_STATIC` | `0xe509c` | `0xe5158` | +0xBC |
| `TASK_SITE_STATIC` / `TASK_ALLOC_LOW21` | `0xac204` | `0xac27c` | +0x78 |
| `UMH_EXEC_WORK_STATIC` | `0xd39cc` | `0xd3a88` | +0xBC |

结构体（BTF 校验，与 offsets.h 一致）：

| 结构体 / 字段 | 值 |
|---|---|
| `sizeof(struct task_struct)` | `0x12c0` |
| `task_struct::cred` | `0x838` |
| `task_struct::loginuid` / `sessionid` | `0x8f8` / `0x8fc` |
| `sizeof(struct cred)` | `0xb0`（cred_jar alloc `0xc0`） |
| `sizeof(struct k_itimer)` | `0x108` |
| `workqueue_struct::dfl_pwq` | `0xb0` |
| `pool_workqueue::pool/wq/work_color` | `0x0 / 0x08 / 0x10` |
| `pool_workqueue::nr_in_flight/nr_active/max_active` | `0x1c / 0x5c / 0x60` |
| `worker_pool::worklist/nr_idle` | `0x28 / 0x3c` |
| `work_struct::data/entry/func` | `0x0 / 0x08 / 0x18` |
| `pipe_inode_info::bufs` | `0xa8` |
| `pipe_buffer::page/len/ops` | `0x0 / 0xc / 0x10` |
| `subprocess_info` | work `0x0`、complete `0x30`、path `0x38`、argv `0x40`、envp `0x48` |

## 漏洞修复状态

反汇编 `begin_new_exec`（`0xffffffc0083ad6f4`）调用序列：

```
exchange_tids → transfer_pid ×3 → release_task
  → unshare_files → set_mm_exe_file → exec_mmap
  → posix_cpu_timers_exit → exit_itimers → flush_itimer_signals
```

POSIX timer 清理仍在 `exec_mmap` 之后，说明上游修复
`acb03d3881818581052924a9bbbe92b8741ed448`（把清理提前到 `de_thread()` 之后）
**未被回灌**，DZK2 仍可触发 CVE-2026-98260。

## 复现方法

```bash
# 1. 从 AP 取 boot.img
tar -xf AP_S9210ZCS6DZK2_*.tar.md5 boot.img.lz4
lz4 -d boot.img.lz4 boot.img
# boot header v4：内核位于 4096 偏移，长度取 header+8 处的 u32

# 2. 恢复符号
vmlinux-to-elf kernel vmlinux-dzk2.elf

# 3. 定标
VMLINUX=vmlinux-dzk2.elf KERNEL=kernel python3 tools/dzj3_profile_probe.py
```

BTF 位于镜像 `0x180b384`，可直接解析结构体，无需内核源码。

## 内嵌 ko 的 vermagic（已核对，无需改）

`ksud-s25u-kdp` 里的 `kernelsu.ko` 是用 **deflate（raw，无 zlib 头）** 压缩后以
rust-embed 形式存进 `.rodata` 的，所以字符串搜索拿不到明文。解压方法：

```python
d = open('ksud-s25u-kdp','rb').read()
o = zlib.decompressobj(-15)      # 从偏移 0x2d9a0 起
ko = o.decompress(d[0x2d9a0:])   # 369152 B
```

解出的 ko（369,152 B，KMI `android14-6.1`）vermagic 为：

```
6.1.145-android14-11-3254743-abS9260ZCS6DZF2 SMP preempt mod_unload modversions aarch64
```

也就是说它根本不是 DZJ3 的串，而是 S24+（S9260）DZF2 的串——同一个 ko 在
S9210 DZJ3 上能用，已经证明**内核不比较 vermagic 里的版本号前缀**：
内核 `same_magic()` 在 `info->index.versions != 0`（模块带 `__versions` 段）时，
会跳过第一个空格之前的部分，只比对 ` SMP preempt mod_unload modversions aarch64`。

DZK2 内核的 vermagic 尾段与之完全一致，故 **ko 无需重编、ksud 无需重打包**。

其余加载条件已在 DZK2 上核对通过：

- ko 的 206 个未定义符号在 DZK2 的 103,523 个符号里全部命中（缺 0 个）；
- KDP 运行时查找的 `kdp_assign_pgd`、`kdp_usecount_dec_and_test`、
  `kallsyms_lookup_name` 均存在；
- `__versions` 段为空（无 CRC 校验），所以不会因符号版本不一致被拒。