# CVE-2026-143204 (UAR) 验证记录 — SM-S9280 EZJ1

日期：2026-12-17，真机 SM-S9280 `S9280ZHS6EZJ1`，内核 `6.1.162-android14-11-34343818`（`CONFIG_CFI_CLANG=y`、`RANDOMIZE_BASE=y`、`LTO_NONE`）。

## 结论

- 内核**未含** `CVE-2026-143204` 修复：`unhashed_state` 字段不存在（修复 6.1.195 / 6.6.165 / 6.12.122 才进稳定版）
- 用 `xplicit-dev/CVE-2026-143204-UAR-Android` 模板按 EZJ1 内核填写 `kernel_params.h` 后，`pwn_stage` 可从 adb shell（uid 2000、seccomp 0）正常运行
- **触发阶段未成功**：32 + 256 次尝试均 `RACEPOST root=0`（`pooo=0 rmem=0xffffffff bl=0xffffffff`），从未进入 STAGEA；无 panic、无重启
- 结论：5.10（Nothing Phone 2）调好的 race 时序在 6.1.162 上不直接成立，需要按 6.1 TCP 行为重调触发参数，暂时不能作为 root 方案

## 参数（EZIF/EZJ1 共用内核，源 `vmlinux_s9280_ezif.elf` + BTF）

符号：`sock_rfree=0xffffffc008e31adc`、`__sock_wfree=0xffffffc008e3179c`、`io_rsrc_put_work=0xffffffc0087c6c98`、`io_fallback_req_func=0xffffffc009116d24`、`selinux_state=0xffffffc00a542618`、`anon_pipe_buf_ops=0xffffffc00922ad50`、`fair_sched_class=0xffffffc0097808c8`

结构（BTF）：task_struct stack 56 / sched_class 832 / group_leader 1648 / thread_group 1760 / thread_node 1776 / real_cred 2096 / cred 2104；io_ring_ctx rings 16 / sqes 120 / sq_creds 408 / sq_data 416 / rsrc_put_work.func 856 / fallback_work.func 1080；sk_buff destructor 96、end 212、head 216、truesize 232、users 236、fclone_ref 496；sock sk_prot 40、backlog.rmem_alloc 240、forward_alloc 264；proto memory_allocated 256；cred cap_effective 56；sk_wmem_alloc 340（用于 selinux enforcing 减法）

KASLR：64KB 对齐（0x10000，mask 0xffff，实测 S24 slide 0x30000–0x1b0000），VA 窗口 `[0xffffff7f80000000, 0xffffffc000000000)`。

## 运行

```
/data/local/tmp/uar/pwn_stage   (REBIRTH_PASSES=1 / 8, REBIRTH_EXIT_ON_FAIL)
```

日志：`/data/local/tmp/uar/run.log`（32 attempts）、`run2.log`（256 attempts）。设备保持正常，无 ROOTED_FLAG，SELinux Enforcing。
