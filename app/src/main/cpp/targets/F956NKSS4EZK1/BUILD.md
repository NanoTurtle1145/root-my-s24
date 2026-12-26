# SM-F956N 韩版 Z Fold6 — 98260 target

- Kernel: EZK1 2026-11-05
- Payload: reuses the rebuilt S928B EZK1 libtimer (constants identical: timer/cred/umh +0x1c vs EZIF, task site same)
  (`-DRMS_PHYS_SCAN=1`), 464,416 B
- Mode: fake (fake = UMH exec is dropped on Nov builds; umhpipe = UMH path)
- Status: untested (all/exp)
