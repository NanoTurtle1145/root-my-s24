# S921EXXS3DZK1 (SM-S921E, e1q) 98260 target

- 内核：`6.1.162-android14-11-34343818-abS921EXXS3DZK1`，2026-11-18 构建（issue #66）
- `vmlinux-to-elf`（`/home/nt/固件/fw_s921e_dzk1/vmlinux_s921e_dzk1.elf`）：
  - timer site `0xffffffc00819395c`、cred site `0xffffffc0080e5324`、task site `0xffffffc0080ac27c`
  - `UMH_EXEC_WORK` `0xffffffc0080d3bfc`，其余 `.data` 符号与 EZIF 同址
  - 与 S928B EZK1 的常量**完全一致** → 直接复用 EZK1 定标结果
- 载荷：`libtimer` = EZK1 重建版（464,416 B，sha256 `e766e87a…`，`-DRMS_PHYS_SCAN=1`，
  含 PR #75 的“命中即停止扫描”）
- 状态：untested；走 fake 通道（该 11 月内核对 UMH 路径会静默丢 exec）
