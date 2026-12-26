# SM-S921B (Galaxy S24) 98260 payload port

> Status: **calibrated + device-verified** — the `fake` endgame reaches
> `KSU_LOADED` (KernelSU 32525) on `S921BXXSJEZK1`.

## Target

| Item | Value |
|---|---|
| Device | SM-S921B (Galaxy S24, `e1s`, Exynos 2400, EUX) |
| Firmware | `S921BXXSJEZK1` (One UI 9.0 / Android 17, security patch 2026-11) |
| Kernel | `6.1.162-android14-11` (no `-<build>-ab<suffix>`), built 2026-11-10 |
| Payload | Engine 98260 (posix-cpu-timers UAF); CVE fixed in 6.1.191, present here |

## Calibration (reproduced from the FE recipe)

1. `vmlinux-to-elf` over the EZK1 boot.img kernel: 115,742 symbols,
   base `0xffffffc008000000`.
2. BTF dump of the kernel image (`k_itimer`, `cred`, `task_struct`, `page`,
   `pipe_inode_info`, `pipe_buffer`, `pool_workqueue`, `workqueue_struct`,
   `worker_pool`, `work_struct`, `subprocess_info`, `completion`).
3. Disassemble the three `kmem_cache_alloc` call sites.

### Results vs the S24 FE (S721BXXUEEZIF) template

| Constant | FE | EZK1 (e1s) | Note |
|---|---|---|---|
| `STATIC_TIMER_SITE` | `...8194fe0` | `...8194ffc` | call at +0xa4 in both |
| `CRED_SITE_STATIC` | `...80e5e70` | `...80e5e8c` | call at +0x1c in both |
| `TASK_SITE_STATIC` | `...80acb7c` | `...80acb7c` | identical |
| `WQ_DFL_PWQ_OFF` | `0x110` | **`0xb0`** | Samsung added `wq_dev`; `name` is a pointer |
| 8/11 static symbols | — | identical | same kernel family |
| `KDP_ENABLE_STATIC` | `...97edf18` | `...97eef18` | shifted |
| `UMH_EXEC_WORK_STATIC` | `...80d4584` | `...80d45a0` | shifted |
| `ANON_PIPE_BUF_OPS_STATIC` | `...921ea10` | `...921ead0` | shifted |
| all other struct offsets | — | identical | BTF-verified |

## On-device findings (SM-S921B EZK1)

1. **Phys-base scan panic.**  The RMS_PHYS_SCAN loop kept scanning after its
   first verified hit; a false candidate pointer then caused a pipe-read
   fault into an unmapped VA hole and the kernel panicked right after the
   hit log line.  Fix: break after the first verified hit (the
   wq->dfl_pwq->pool + pwq->wq round-trip is unambiguous).
2. **Empty `modprobe_path`.**  `/proc/sys/kernel/modprobe` is empty on this
   firmware, so `request_module()` never queues a UMH and the
   system_unbound_wq pool never wakes (`UMHPIPE_MISSING` even with every
   net family swept).  No fix is included here: the umhpipe endgame is
   blocked on this firmware regardless (finding 3), so priming
   `modprobe_path` would add a per-build constant and a kernel write for an
   endgame that never completes.  Documented for anyone porting the umhpipe
   flow to another device.
3. **UMH endgame does not complete.**  With fixes 1+2 the fake work is
   dequeued and processed (verified by post-wake memory readback:
   `list_del_init` ran, work data rewritten, `completion.done=1`), but the
   exec produces no process and no filesystem effects — `kernel_execve`
   returns 0 without any image ever running (Samsung's usermodehelper exec
   gating; not DEFEX — no denial logged, and a `/system/bin/sh` target
   behaves the same as `touch`).  The workqueue-injection endgame is
   therefore dead on this firmware.
4. **`fake` endgame works.**  The default real-cred plant fails because the
   child's cred is a KDP `ro-cred` (0xd0 slab) whose uid write is dropped.
   The `fake` endgame zeroes `kdp_enable` via the linear-map alias first,
   installs a full-capability fake cred, and the child reaches uid 0 —
   `KSU_LOADED`, `su` module live (see `targets/S921BXXSJEZK1/BUILD.md`).
5. **Panic rate.**  The UAF trigger itself panics on roughly 3 in 10 runs
   (uncontrolled reaped node); retry on reboot.  After success the payload
   parks with held zombies and the kernel eventually panics (minutes);
   reboot reverts to stock, rerun to re-root.  The `safe_unlink_held()`
   constants are calibrated (`k_itimer.it_signal=0x60`,
   `signal_struct.posix_cputimers=0x120`), but the fake flow does not set
   up the pipe primitive (`physrw not ready`), so the safe-unlink skip path
   is taken — wiring the pipe setup into the fake flow is the known next
   improvement toward a clean exit.

## Region scope and app integration

- **Region: EUX only.**  These offsets are calibrated for the European S921B.
  A different region with the same `S921BXXSJEZK1` build tag can ship a
  different kernel (see AGENTS.md).  The app must region-gate this target;
  do not reuse the table without re-deriving it.
- **App not wired yet.**  `SamTimerUserService.runChain()` hardcodes
  `./libtimer umhpipe`, and `Region` has no Europe entry, so the app cannot
  select or run this target yet.  The verified path is `./libtimer fake`,
  used by the companion repo's `reroot.sh`.  Wiring the app (a `fake`
  endgame flag + an EUX firmware entry + a region gate) is a follow-up.

## Files

- `app/src/main/cpp/targets/S921BXXSJEZK1/offsets.h` — per-build constants
- `app/src/main/cpp/targets/S921BXXSJEZK1/BUILD.md` — build + run recipe
- `app/src/main/assets/samtimer/targets/S921BXXSJEZK1/libtimer` — prebuilt
  payload (NDK r29 / API 34, static aarch64)
- Reuses the common `samtimer/` assets (`uhexec`, `umh_action*.sh`,
  `ksud-32525`)
