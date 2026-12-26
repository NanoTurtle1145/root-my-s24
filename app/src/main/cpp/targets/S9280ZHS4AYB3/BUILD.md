# S9280ZHS4AYB3 (SM-S9280, e3q) 98260 target

- 内核：`6.1.75-android14-11-29543898-abS9280ZHS4AYB3`（One UI 6.1；issue #77 提供 boot.img）
- 来源：`vmlinux-to-elf` 101,415 符号；BTF 核对 `k_itimer.it_signal=0x60`、
  `task_struct.cred=0x838`、`workqueue_struct.dfl_pwq=0xb0`、`cred`/`pipe`/`work_struct` 与 6.1.162 相同
- 站点：timer `0xffffffc008194eb4`、cred `0xffffffc0080e8260`、task `0xffffffc0080af960`
- 静态符号：`selinux_state=0xffffffc00a320710`、`panic_on_warn=0xffffffc00a05ae10`、
  `kdp_enable=0xffffffc00964def0`、`system_unbound_wq=0xffffffc00a05ae68`、
  `call_usermodehelper_exec_work=0xffffffc0080d6c8c`、`anon_pipe_buf_ops=0xffffffc009125990`、
  `creds_fast_hash=0xffffffc00a368438`、`root_user=0xffffffc00a081a48` 等
- 载荷：`-DRMS_PHYS_SCAN=1`，464,416 B，sha256 `69a3ed82…`
- 状态：untested（all/exp），UMH 模式（6.1.75 早于 UMH 变更）
