# S24 FE (r12s) 98260 target build

标准流程（2026-12-19 重做）：
- 内核：S721BXXUFEZJ6 boot.img（与 UEEZIF 同一份 `6.1.162-android14-11` r12s）
- `vmlinux-to-elf`：115,697 symbols；关键符号与 3 处 kmem_cache_alloc site 与 `offsets.h` 一致
  （timer site 0x8194fe0 / cred site 0x80e5e70 / task site 0x80acb7c）
- BTF：`k_itimer` (it_signal 0x60)、`signal_struct.posix_cputimers` 0x120、cred/task/pipe/workqueue 与 EZIF 完全相同
- 编译：
```bash
aarch64-linux-android34-clang -O2 -static -pthread -s -Wl,--build-id=none \
  -DRMS_PHYS_SCAN=1 -o libtimer timer_fe.c
```
- libtimer：464,544 B，sha256 `07922da89ca6854b0a021143…`
- **修复**：`rms_find_kphys()` 之前按 2MB 对齐扫描且读 `LINEAR_MAP_BASE+p`，而 `system_unbound_wq`
  变量在 `.data` 偏移 `delta=0x22eac58` 处、且 S24 KASLR slide 是 64KB 对齐 → 改为 64KB 步长、
  读 `LINEAR_MAP_BASE + base + delta`，命中后 `g_kphys_base = base`
- 状态：untested（all/exp），待 FE 用户验证（issue #51）
