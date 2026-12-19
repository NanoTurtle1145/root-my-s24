# S24 (e1s / SM-S921B) 98260 target build

Standard flow for the **S921BXXSJEZK1** firmware (Exynos S24 base):

- Kernel: `6.1.162-android14-11` (no `-<build>-ab<suffix>` suffix), built
  2026-11-10, from the EZK1 boot.img.
- `vmlinux-to-elf`: 115,742 symbols; base `0xffffffc008000000`.
- 3 `kmem_cache_alloc` sites (return addresses):
  - timer site `0xffffffc008194ffc` (do_timer_create+0xa8)
  - cred site  `0xffffffc0080e5e8c` (prepare_creds+0x20)
  - task site  `0xffffffc0080acb7c` (dup_task_struct+0x54)
- BTF: structs match the FE (S721BXXUEEZIF) template **except**
  `workqueue_struct.dfl_pwq` = **0xb0** (Samsung added `wq_dev` and made
  `name` a pointer; FE/e3q have 0x110).  Everything else — k_itimer 0x108,
  cred 0xb0, task_struct 0x12c0 (cred @0x838), pipe, pwq, worker_pool,
  work_struct, subprocess_info — identical.
- 8 of 11 static symbols are byte-identical to the FE build; only
  `UMH_EXEC_WORK_STATIC`, `ANON_PIPE_BUF_OPS_STATIC` and `KDP_ENABLE_STATIC`
  shifted (see `offsets.h`).

Compile (NDK r29).  **Do not compile `timer_samtimer.c` directly** — the
base source carries the e3q/EZIF constants.  Patch the S921BXXSJEZK1 values
in first (from `offsets.h`; the `scripts/patch-payload.py` in the
[s24-ezk1-root](https://github.com/anothertijuano/s24-ezk1-root) companion
repo applies this exact table):

```bash
python3 patch-payload.py timer_samtimer.c timer_s921b.c
aarch64-linux-android34-clang -O2 -static -pthread -s -Wl,--build-id=none \
  -DRMS_PHYS_SCAN=1 -o libtimer timer_s921b.c
```

- Payload: 464,728 B (constants + the scan-stop fix below).
- **Working endgame: `fake`** (`./libtimer fake`).  The umhpipe/workqueue
  endgame does not complete on this firmware: Samsung's UMH exec path
  silently drops the exec (kernel_execve returns success but no image ever
  runs).  The fake-cred endgame reaches `KSU_LOADED` with the KernelSU
  32525 module.

## Region scope (fail closed)

These offsets are calibrated for the **EUX (European) S921B** only.  A
different region can ship a different kernel for the same `S921BXXSJEZK1`
build tag (see AGENTS.md — same build tag, different region = different
`kmalloc_caches`/`nfnetlink_log` offsets).  The app must region-gate this
target before offering it; do not reuse this table for another region
without re-deriving it.

## Runtime fixes required for this device (applied to timer_samtimer.c)

1. **Phys-base scan: stop at the first verified hit.**  The original scan
   loop continues past the first hit and can read a false candidate pointer
   into an unmapped VA hole -> kernel panic right after the scan log line.
   Add `break;` after `g_kphys_base = base;`.

> Note: an empty `/proc/sys/kernel/modprobe` was also observed (so the
> umhpipe pool never wakes), but since the umhpipe endgame is blocked on
> this firmware anyway (see above), no modprobe-path priming is included.

## Verified on device (SM-S921B, EZK1)

- `[+] KSU control verified version=32525 flags=0x5 uapi=2 features=0x5`
- `KSU_LOADED` — reproduced across multiple boots.
- Caveat: the success state parks with held zombies and the kernel panics
  within ~2-15 minutes; reboot reverts to stock, rerun to re-root.
- The UAF trigger itself has a non-zero panic probability per run
  (~3 in 10); a failed run just needs a retry.

## Status

- Calibrated + device-verified on S921BXXSJEZK1 (**EUX only** — fail closed
  for other regions).
- **App integration is not wired yet**: the app's SamTimer flow invokes
  `./libtimer umhpipe` (see `SamTimerUserService.runChain()`), which does
  not complete on this firmware, and `Region` has no Europe entry.  Until
  the app gains a `fake` endgame path + an EUX firmware entry + a region
  gate, this target is for manual use (the companion repo's `reroot.sh`).
- Kernel-family note: 8/11 symbols match S721BXXUEEZIF/UFEZJ6, so future
  e1s/r12s builds of the same family may only need re-deriving the 3
  shifted symbols + the 3 call sites.
