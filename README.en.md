<p align="center">
  <img src="docs/banner.png" alt="RootMyS24" width="100%">
</p>

<h1 align="center">RootMyS24</h1>

<p align="center">
  Temporary root for Samsung Galaxy without unlocking the bootloader — nothing written to <code>boot</code>, KNOX intact, clean after reboot.<br>
  Dual engine: <strong>CVE-2026-98260</strong> (One UI 9.0 / 6.1.162) &nbsp;·&nbsp; <strong>CVE-2026-43499</strong> (6.1.145 and older)
</p>

<p align="center">
  <a href="https://github.com/NanoTurtle1145/root-my-s24/releases"><img src="https://img.shields.io/badge/release-v3.8.0-1E88E5?style=flat-square" alt="Release v3.8.0"></a>
  <a href="https://github.com/NanoTurtle1145/root-my-s24/releases"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?badge=downloads" alt="Downloads"></a>
  <a href="https://github.com/NanoTurtle1145/root-my-s24/stargazers"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?badge=stars" alt="Stars"></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/engines-98260%20%7C%2043499-455A64?style=flat-square" alt="Engines 98260 | 43499"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-1E88E5?style=flat-square" alt="GPL-3.0"></a>
  <a href="CONTRIBUTING.md"><img src="https://img.shields.io/badge/contributing-welcome-00897B?style=flat-square" alt="Contributing"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="README.zh-TW.md">繁體中文（台灣）</a> ·
  <a href="README.zh-HK.md">繁體中文（香港）</a> ·
  <b>English</b>
</p>

<p align="center">
  <a href="#quick-start">Quick Start</a> ·
  <a href="#supported-devices">Supported Devices</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#caveats">Caveats</a> ·
  <a href="#building">Building</a> ·
  <a href="#docs">Docs</a> ·
  <a href="#releases">Releases</a> ·
  <a href="#telemetry">Data</a> ·
  <a href="#credits">Credits</a>
</p>

> [!CAUTION]
> **Disclaimer**: For security research and your own devices only. Kernel exploitation can crash the system, lose data, or brick the device. Back up your data and proceed at your own risk; do not use it on devices you do not own.
>
> Run-log sharing is **optional**; see the [Privacy Policy](docs/PRIVACY.md) for what is uploaded and how anonymous install IDs and IPs are handled.

---

<a id="overview"></a>
## Highlights

RootMyS24 is a one-tap **temporary root** tool for Samsung Galaxy devices (primarily the S24 series and foldables), escalating privileges and late-loading KernelSU in a single run.

<table>
  <tr>
    <td width="50%" valign="top">
      <strong>No Bootloader Unlock</strong><br>
      No flashing and no writes to <code>boot</code> / <code>init_boot</code> or other persistent partitions. <code>ro.boot.flash.locked</code> stays <code>1</code>.
    </td>
    <td width="50%" valign="top">
      <strong>KNOX Intact</strong><br>
      The e-fuse is never tripped (<code>warranty_bit</code> stays <code>0</code>). Every reboot returns to a clean stock state; re-run once per boot to re-enable.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>Dual Kernel Engines</strong><br>
      New firmware uses <strong>posix-cputimers 98260</strong> (never writes creds, avoids KDP/RKP/DEFEX); older builds use <strong>GhostLock 43499</strong>.
    </td>
    <td width="50%" valign="top">
      <strong>KernelSU Late-Load &amp; MochiUI</strong><br>
      Late-loads the KernelSU LKM for Zygisk Next / LSPosed / KnoxPatch, wrapped in a MochiUI Liquid Glass interface.
    </td>
  </tr>
</table>

### Engine Comparison

| Engine | CVE | Firmware / Kernel | Key Characteristics |
| :--- | :--- | :--- | :--- |
| **posix-cputimers 98260** | `CVE-2026-98260`<br><sub>`exec: Cleanup POSIX timers right after de_thread()`</sub> | One UI 9.0 / `6.1.162` (and select `6.1.145` builds) | Reference: [SamTimer v1.3](https://github.com/RiosWesley/SamTimer); UMH / `fake` channels, **never writes creds**, bypasses KDP/RKP/DEFEX |
| **GhostLock 43499** | `CVE-2026-43499`<br><sub>rtmutex / futex waiter kernel-stack UAF</sub> | `6.1.145` and older | Original project engine; patched on newer firmware |

> [!NOTE]
> **Naming note**: The formal name of the 98260 engine is **posix-cputimers 98260** (CVE-2026-98260). [SamTimer](https://github.com/RiosWesley/SamTimer) is the reference implementation, not the name of this project or engine.

---

<a id="quick-start"></a>
## Quick Start

<table>
  <tr>
    <td width="33%" align="center" valign="top">
      <strong>01 · Select Firmware</strong><br>
      <sub>Pick your device's exact build string on the model screen</sub>
    </td>
    <td width="33%" align="center" valign="top">
      <strong>02 · Choose Engine &amp; Driver</strong><br>
      <sub>One UI 9.0 → <code>98260 UAF</code> + driver <code>3.2.5</code><br>Older builds → <code>GhostLock</code> (default)</sub>
    </td>
    <td width="33%" align="center" valign="top">
      <strong>03 · Start Root</strong><br>
      <sub>Turn off the screen, wait for completion, and install the matching official KernelSU manager</sub>
    </td>
  </tr>
</table>

### Requirements

| Item | Requirement |
| :--- | :--- |
| **Device &amp; Build** | Must be listed in [Supported Devices](#supported-devices) or the full [Support Matrix](docs/support-matrix.md) |
| **Authorization** | **Shizuku** (recommended — persistent UserService) or in-app **Wireless Debugging** |
| **KernelSU Manager** | **Officially signed** manager whose version matches the selected driver |
| **Environment** | Screen off, power saving off, low system load; do not background the app mid-run |

### Driver ↔ Official Manager Pairing

| Driver selected in app | Manager to install | Notes |
| :--- | :--- | :--- |
| **`3.2.5 (32525)`** — default for 98260 | Official **v3.2.5 (32525)** | **Recommended**; `--ephemeral` mode for best stability |
| `3.3.0 (32601)` — experimental | Official **v3.3.0 (32601)** | Legacy GhostLock builds only; avoid on 6.1.162 |

> [!WARNING]
> **Never tap "Install / Update" inside the KernelSU manager** — that writes the `boot` image (permanent install) and can brick a bootloader-locked device. Only use the **Modules** page.
>
> Only the **officially signed** manager is accepted. Re-signed/forked builds or version mismatches show "Not installed" and cannot manage modules even if `su` works in a terminal.

> [!IMPORTANT]
> **Three hard rules for the 98260 engine**
> 1. **One attempt per boot** — after a failure or soft reboot, reboot before retrying; running on dirty kernel state panics mid-plant (enforced by the app since v3.6.2).
> 2. **Do not use driver `3.3.0` on `6.1.162`** — it can crash-loop `system_server` (RescueParty → reboot). Use **`3.2.5`**.
> 3. **Reboot if you see `parking without reap (zombie held)`** — this is intentional protection keeping freed pages pinned; never force-kill the parked process.

> [!TIP]
> **Reporting issues**: Open **Logs → Copy log ID** (v3.6.3+) and paste the **log ID** into a GitHub issue. Templates collect device, build, kernel, engine, and driver automatically.

---

<a id="supported-devices"></a>
## Supported Devices

See the full 83-entry matrix (**20 verified · 63 awaiting test**) in **[docs/support-matrix.md](docs/support-matrix.md)** (updated 2026-12-26).

### ✅ Verified on Real Devices

| Model | Build | Kernel | Engine / Payload | Status |
| :--- | :--- | :--- | :--- | :--- |
| **SM-S9280** (HK/CHC S24 Ultra · One UI 9.0) | `S9280ZHU6EZIF` | `6.1.162` | **98260 UAF** (ref: SamTimer v1.3) | ✅ Verified (2026-11-07, KSU 3.2.5) |
| **SM-S9280** (HK/CHC S24 Ultra · EZJ1) | `S9280ZHS6EZJ1` | `6.1.162` | **98260 UAF** (dedicated EZJ1 entry) | ✅ Verified (4 independent installs) |
| **SM-S928B** (EU S24 Ultra · EZJ1 / EZJB / EZJD) | `S928BXXS6EZJ1` / `…EZJB` / `…EZJD` | `6.1.162` | **98260 UAF** (same `34343818` kernel) | ✅ Verified (issue #32 / #45) |
| **SM-S921E** (Global S24 · One UI 9.0) | `S921EXXU3DZIF` | `6.1.162` | **98260 UAF** (same `34343818` kernel) | ✅ Verified (issue #33) |
| **SM-S9280 / SM-S9210** (CHC S24 · DZJ3) | `S9280ZCS6DZJ3` · `S9210ZCS6DZJ3` | `6.1.145` | **98260 UAF** (`targets/{S9280,S9210}ZCS6DZJ3`) | ✅ Verified (PR #44 + mrlihx e1q test) |
| **W9025** (CHC W25 · DZJ1) | `W9025ZCS4DZJ1` | `6.1.145` | **98260 UAF** (`targets/W9025ZCS4DZJ1`) | ✅ Manual staging verified (issue #58) |
| **SM-S928B** (EU S24 Ultra · One UI 9.0) | `S928BXXU6EZIF` | `6.1.162` | `cve-2026-43499-S928BXXU6EZIF` | ✅ Verified (2026-10-23) |
| **SM-F956N** (KR Z Fold6 · EZIH) | `F956NKSU4EZIH` | `6.1.162` | Shared S928B EZIF payload | ✅ Verified (6 independent installs) |
| **SM-S9280** (CHC S24 Ultra · DZF2) | `S9280ZCS6DZF2` | `6.1.145` | `cve-2026-43499-S9280ZCS6DZF2` | ✅ Baseline, verified |
| **SM-S9280** (CHC S24 Ultra · DZG1 / DZH3) | `S9280ZCS6DZG1` / `…DZH3` | `6.1.145` | Shared CHC DZF2 payload | ✅ Verified (DZH3 supports KSU 3.3.0) |
| **SM-S9280** (HK/TW S24 Ultra · DZE2 / DZH3) | `S9280ZHS6DZE2` / `…DZH3` | `6.1.145` | `cve-2026-43499-dze2` | ✅ Verified (HK/TW shared) |
| **SM-S9210** (CHC S24 · DZI1) | `S9210ZCS6DZI1` | `6.1.145` | `cve-2026-43499-S9210ZCS6DZI1` | ✅ Verified (attempt 1/24, e1q) |
| **SM-S9260** (TW S24+ · DZG1) | `S9260ZHS6DZG1` | `6.1.145` | Shared HK/TW DZE2 payload | ✅ Single device verified (issue #3) |
| **SM-F741N** (KR Z Flip6 · DZE1) | `F741NKSS4DZE1` | `6.1.145` | `cve-2026-43499-F741NKSS4DZE1` | ✅ Verified (beta.191, issue #16) |
| **SM-F9580** (CHC Z Fold6) | shares DZF2 | `6.1.145` | Shared CHC DZF2 payload | ✅ Community verified |
| **SM-F9560** (HK Z Fold6 · DZH5) | `F9560ZCS4DZH5` | `6.1.145` | Shared CHC DZF2 payload | ✅ Verified (10 installs + issue #36) |
| **W9025** (CHC W25 · DZG3 / DZH5) | `W9025ZCS4DZG3` / `…DZH5` | `6.1.145` | Shared CHC DZF2 payload | ✅ Verified (4 + 3 independent installs) |

<details>
<summary><strong>🧪 New 98260 targets (2026-12, untested — <code>all</code> / <code>exp</code> flavors only)</strong></summary>
<br>

| Model | Build / Kernel | Channel Mode | Notes |
| :--- | :--- | :--- | :--- |
| **S24 Ultra EZK1** (S928B / W / U1 / U) | `S928BXXS6EZK1` etc. · `6.1.162` | `fake` | Calibrated from `S928U1UES6EZK1` (+0x1c); rebuilt with PR #75 `RMS_PHYS_SCAN` fix |
| **SM-S721B** EU S24 FE (EZJ6 / EZIF) | `S721BXXUFEZJ6` / `S721BXXUEEZIF` · `6.1.162` | `umhpipe` | Shared r12s kernel; redone from FEZJ6 boot.img (issue #49 / #51) |
| **SM-S921B** EU S24 (EUX) | `S921BXXSJEZK1` · `6.1.162` (Nov 10) | `fake` | PR #75 device-tested `fake` → `KSU_LOADED` |
| **SM-S921E** Global S24 | `S921EXXS3DZK1` · `6.1.162-34343818` (Nov 18) | `fake` | issue #66; same constants as EZK1 |
| **SM-S926B** EU S24+ | `S926BXXSJEZK1` · `6.1.162` (Nov 10) | `fake` | issue #72 |
| **SM-S926N** KR S24+ | `S926NKS4EZK1` · `6.1.162` (Nov 9) | `fake` | issue #60 |
| **SM-S926N** KR S24+ | `S926NKS4EZJB` · `6.1.162` (Oct 19) | `umhpipe` | issue #60 |
| **SM-S9260** CHC S24+ | `S9260ZCS6DZI1` · `6.1.145-3254743` (Sep 22) | `umhpipe` | issue #69 (switched from GhostLock to 98260) |
| **SM-F956N** KR Z Fold6 | `F956NKSS4EZK1` · `6.1.162-34343818` (Nov 5) | `fake` | Same constants as S928B EZK1 |
| **SM-S9280** HK S24 Ultra | `S9280ZHS4AYB3` · `6.1.75` (One UI 6.1) | `umhpipe` | issue #77 |
| **SM-S9280 / SM-S9210** CHC DZK2 | `DZK2` · `6.1.145-3254743` | `fake` | issue #62; mrlihx payload, e1q verified |

> November builds (EZK1 / DZK2 / S921B / S926B / S926N / F956N EZK1) silently drop UMH exec in-kernel, so they use the **`fake`** channel (forged full-capability cred → worker late-loads ksud directly). The app selects `samtimerMode` per entry.

</details>

<details>
<summary><strong>Calibrated, awaiting device verification (GhostLock 43499 · 9 entries)</strong></summary>
<br>

| Model | Build | Kernel | Payload | Notes |
| :--- | :--- | :--- | :--- | :--- |
| SM-S9280 (HK/TW CZA1) | `S9280ZHS4CZA1` | `6.1.128` | `cve-2026-43499-cza1` | HK/TW shared |
| SM-S9280 (CHC CZA1) | `S9280ZCS4CZA1` | `6.1.128` | `cve-2026-43499-cza1-chc` | Data offset `+0x10000` |
| SM-S9280 (CHC CZB2) | `S9280ZCS4CZB2` | `6.1.128` | `cve-2026-43499-czb2` | Standalone + 32525 ksud |
| SM-S9210 (CHC BYH7 · One UI 7) | `S9210ZCU4BYH7` | `6.1.99` | `cve-2026-43499-byh7` | Pre-6.1.145 generation |
| SM-S9310 / S9360 / S9380 (CHC S25 · One UI 8.5) | `…ZCSCCZG1` | `6.6.98` | `cve-2026-43499-czg1` | Android 15 kernel line |
| SM-S928B (EU · One UI 8.0) | `S928BXXS4CZA1` | `6.1.128` | `cve-2026-43499-S928BXXS4CZA1` | Differs by 8 bytes in `.rodata` from HK CZA1 — **not interchangeable** |
| SM-S928B (EU · One UI 7.0) | `S928BXXU4BYD9` | `6.1.99` | `cve-2026-43499-S928BXXU4BYD9` | Standalone calibration |
| SM-S928B (EU · One UI 6.1) | `S928BXXU4AXK5` | `6.1.75` | `cve-2026-43499-S928BXXU4AXK5` | Earliest supported 6.1 generation |
| W9023N (CHC W23) | `W9023ZCSAIZF1` | `5.10.236` | `cve-2026-43499-W9023ZCSAIZF1` | cape / SM8450, Android 12, beta |

</details>

<details>
<summary><strong>RootMyGalaxy ported payloads (unverified — enable "Show untested payloads")</strong></summary>
<br>

| Series | Platform / Kernel | Coverage |
| :--- | :--- | :--- |
| **S23** (S9110 / S9160 / S9180) | `5.15` | CHC FZE3 / FZG1, HK FZE3+ |
| **S24** (S9210 / S9260 / S9280) | `6.1.145` | CHC DZE2 / DZF2 / DZG1, HK/TW DZG1 |
| **S25** (S9310 / S9360 / S9370 / S9380) | `6.6` | CHC BZA1 / BZC1 / CZF1 / CZG1, HK CZG1 |
| **S26** (S9420 / S9470 / S9480) | `6.12` | CHC AZG1 |
| **Foldables** | `5.15` / `6.1` / `6.6` | Z Flip5 / 6 / 7, Z Fold5 / 6 / 7 CHC, F956U US, F966B EU |
| **W-series** | `6.1` / `6.6` | W25 DZF2 / DZG3, W26 BZG3 / BZF1 |

</details>

> [!NOTE]
> **Matching rules**: Payloads match by **kernel build number**, not model name or region. Same platform + same build number shares symbols (HK/TW share theirs); different platforms with the same build number can still differ (e3q vs e1q differ in 11 offsets — see [known-kernel-builds.md](docs/known-kernel-builds.md)). **EZIF entries automatically cover EZJ1 / EZJB / EZJD** on kernel `34343818`; **CHC DZF2 covers DZE2–DZH3**; **HK/TW DZE2 covers DZE2–DZG1**.

> [!WARNING]
> **US S24 models (`SM-S921U` / `SM-S926U1` / `SM-S928U` / `SM-S928U1`) are not supported yet.** US builds differ from CHC (`kmalloc_caches` `0x176c6f8` vs `0x176cbb8`). `S926U1/XAA DZE2` is calibrated (`cve-2026-43499-dze2-xaa`) pending a device test; `S928U/U1` boot images have not been extracted yet.

---

<a id="architecture"></a>
## Architecture &amp; Technical Summary

```mermaid
flowchart LR
    A["Shizuku / Wireless ADB<br/>(uid 2000 shell)"] --> B{"Kernel Build<br/>Safety Gate"}
    B -->|"One UI 9.0 / 6.1.162<br/>&amp; select builds"| C["posix-cputimers 98260<br/>(timer UAF → pipe R/W)"]
    B -->|"6.1.145 &amp; older"| D["GhostLock 43499<br/>(rtmutex stack UAF)"]
    C -->|"umhpipe / fake"| E["KernelSU LKM<br/>late-load"]
    D -->|"phys R/W → helper"| E
    E --> F["Temporary Root Ready<br/>BL locked=1 · KNOX=0"]
```

- **Persistent UserService**: 98260 runs inside a Shizuku UserService process so backgrounding the app does not kill it.
- **Safe Park**: `parking without reap (zombie held)` keeps the victim as a zombie so the kernel never walks the panicking cleanup path.
- **Safe Unlink**: Since v3.6.2, the three CPU-clock timerqueue roots are nulled before parking so soft reboots do not escalate into hard reboots ([SamTimer PR #2](https://github.com/RiosWesley/SamTimer/pull/2)).
- **Kernel build matching**: Only the build number from `uname -r` (e.g., `34343818`) matters; userspace-only OTA updates stay covered automatically.

### Driver Versions

| Version | Use | Notes |
| :--- | :--- | :--- |
| **`3.2.5 (32525)`** | 98260 engine (default) | **Recommended.** `--ephemeral` late-load: no `/data/adb` writes, no module stage, no soft reboot |
| `3.3.0 (32601)` | Legacy GhostLock / exp | Supports SELinux hiding; unstable on `6.1.162` — **not recommended** for 98260 |

<details>
<summary><strong>98260 per-target layout (<code>targets/&lt;TAG&gt;/</code>)</strong></summary>
<br>

```text
app/src/main/assets/samtimer/targets/<TAG>/libtimer   # required
app/src/main/assets/samtimer/targets/<TAG>/uhexec     # optional
app/src/main/assets/samtimer/targets/<TAG>/ksud       # optional
```

`<TAG>` is the upper-case build code (e.g., `S9280ZCS6DZJ3`). The app prefers `targets/` and falls back to the shared payload. Merged examples include `S9280ZCS6DZJ3` and `S9210ZCS6DZJ3`. See [CONTRIBUTING.md](CONTRIBUTING.md).

</details>

<details>
<summary><strong>BakaSU kernel mode (experimental)</strong></summary>
<br>

An opt-in settings toggle (off by default) loads a Samsung-adapted BakaSU LKM instead of KernelSU. Verified only on **SM-S9280 / `S9280ZCS6DZH3` (`6.1.145`)**. Never tap "Install" inside its manager. See [docs/bakasu-kernel-mode.md](docs/bakasu-kernel-mode.md) and [BakaSU-S9280](https://github.com/NanoTurtle1145/BakaSU-S9280).

</details>

<details>
<summary><strong>How both chains work (summary)</strong></summary>
<br>

- **posix-cputimers 98260**: a timing bug in `exec: Cleanup POSIX timers right after de_thread()` leaves a `timerqueue_node` UAF. A pipe R/W primitive builds a fake workqueue, `call_usermodehelper` runs `uhexec` as root, bind-mounts a KDP-patched ksud in a private mount namespace, and late-loads the driver (November builds use the `fake` channel). Credentials are never forged via direct cred overwrite, avoiding KDP/RKP/DEFEX.
- **GhostLock 43499**: a kernel-stack UAF in rtmutex. Rolling back a PI-futex deadlock leaves a dangling pointer into a freed kernel stack; reusing it as a fake `rt_mutex_waiter` grants physical memory R/W, bypasses KASLR, downgrades SELinux, runs the helper, and late-loads KernelSU.

See [docs/technical-principles.md](docs/technical-principles.md).

</details>

---

<a id="caveats"></a>
## Caveats

- **Stay on a supported build** — OTAs can patch the kernel bugs; verify against the matrix before updating.
- **Failure policy differs**: GhostLock can be retried; **98260 requires a reboot after any failure**.
- Keep the screen off, power saving disabled, and load low during the run.
- Re-run **Start Root** after every reboot (temporary root does not persist).
- **Reboot when done**: the parked process holds kernel pages; avoid long heavy sessions.
- Manager version must match the driver and carry the **official signature**.
- **Hiding `su`**: `Settings → Advanced & diagnostics → Hide su compatibility mode` disables `su_compat` to hide `/system/bin/su`, which also breaks `su` in adb/Termux until reboot.
- Avoid `3.3.0` on `6.1.162` (`system_server` crash loop → reboot).

---

<a id="building"></a>
## Building &amp; Release Channels

```sh
./gradlew :app:assembleDebug    # debug APK
./gradlew :app:assembleRelease  # release APK (configure your own signing)
```

`versionCode` is derived from commit count and `versionName` from the nearest git tag; append a channel suffix with `-Prms24Channel`:

```sh
./gradlew :app:assembleRelease -Prms24Channel=alpha1   # engine / framework experiments
./gradlew :app:assembleRelease -Prms24Channel=beta1    # device / firmware previews
./gradlew :app:assembleRelease -Prms24Channel=nightly  # daily rolling pre-release
./gradlew :app:assembleRelease -Prms24Channel=stable   # formal release
```

Artifact pattern: `RootMyS24-v{version}-{channel}-build{versionCode}.apk`.

| Flavor | Purpose |
| :--- | :--- |
| `all` | Full bundle (fallback / legacy devices) |
| `s24` / `s25` / `s23` / `s26` / `fold` / `w` | Verified payloads &amp; drivers for that series only |
| `exp` | Full bundle with "Show untested payloads" enabled by default |

Pushing a `v*` tag triggers `.github/workflows/release.yml` (see [docs/ci-release.md](docs/ci-release.md) and [docs/separate-builds.md](docs/separate-builds.md)).

> [!IMPORTANT]
> **If you fork and build your own APK**, read the fork section in [AGENTS.md](AGENTS.md) first: change (or clear) the statistics endpoints and use your own signing keystore.

---

<a id="docs"></a>
## Project Layout &amp; Documentation

| Path | Role |
| :--- | :--- |
| `app/src/main/kotlin/.../rootmy/` | Dual-engine orchestration, Shizuku / wireless ADB, payload selection, late-load |
| `app/src/main/kotlin/.../ui/` | Compose UI (MochiUI Liquid Glass + Vector `StatusHeader` banner) |
| `app/src/main/cpp/` | Exploit &amp; payload sources (`targets/<TAG>/offsets.h`) |
| `app/src/main/assets/` | Bundled binaries, scripts, and license texts |
| `manager-ui/` | Shared manager UI module (`StatusHeader`, `Ambience`, theme) |
| `services/manager-service/` | Foreground service module |
| `server/` | Online endpoints (announcements, manifest, forum, SVG telemetry) |
| `tools/` | Build and release scripts |
| `docs/` | Releases, calibration reports, internals, UI guidelines, privacy |

Full documentation index: **[docs/README.md](docs/README.md)**.

| Topic | Links |
| :--- | :--- |
| **Getting Started** | [Quick Start](#quick-start) · [Contributing](CONTRIBUTING.md) · [Authorization](docs/auth-plan.md) · [Privacy](docs/PRIVACY.md) |
| **Support &amp; Builds** | [Support Matrix](docs/support-matrix.md) · [Known Kernel Builds](docs/known-kernel-builds.md) · [Separate Builds](docs/separate-builds.md) · [CI Release](docs/ci-release.md) |
| **Design** | [UI Guidelines](docs/UI-GUIDELINES.md) |
| **Internals** | [Technical Principles](docs/technical-principles.md) · [VULNERABILITY_ANALYSIS.md](https://github.com/NanoTurtle1145/samsung-root-research/blob/main/VULNERABILITY_ANALYSIS.md) |
| **Porting** | [Full Adaptation Guide](docs/adaptation-guide-full.md) · [Adaptation Guide](docs/adaptation-guide.md) |
| **Calibration Reports** | [DZJ3 (98260)](docs/port-98260-S9280ZCS6DZJ3.md) · [S9210 DZI1](docs/port-e1q-S9210ZCS6DZI1.md) · [DZE2](docs/dze2-target-complete.md) · [CZA1](docs/cza1-target-complete.md) · [F741N](docs/f741n-dze1-target-complete.md) · [S928B EZIF](docs/s928b-ezif-target-complete.md) |
| **Logs &amp; Debugging** | [Run-log Analysis](docs/run-log-analysis.md) · [Success Analysis](docs/run-log-success-analysis.md) |
| **Experiments** | [BakaSU Mode](docs/bakasu-kernel-mode.md) · [DirtyFrag Plan](docs/dirtyfrag-engine-plan.md) |

---

<a id="releases"></a>
## Version History

| Version | Date | Highlights |
| :--- | :--- | :--- |
| [v3.8.0](docs/release-v3.8.0.md) | 2026-12-31 | **Stable**: MochiUI 0.7.0 migration, 98260 `fake` channel &amp; new targets, experimental CVE-2026-99491 |
| [v3.8.0-beta.359](docs/release-v3.8.0-beta.359.md) | 2026-12-12 | UI-only preview (`refactor/md3e`; engines &amp; payloads unchanged) |
| [v3.8.0-beta.1](docs/release-v3.8.0-beta.1.md) | 2026-12-05 | Reverted alpha.4 false block; EZK1 / F9560 / W9025 support |
| [v3.7.2](docs/release-v3.7.2.md) | 2026-11-28 | DZJ3 promoted to verified in `s24` flavor; expanded to SM-S9210 (e1q) |
| [v3.7.0](docs/release-v3.7.0.md) | 2026-11-28 | Stable: KernelSU 3.3.1 KDP, S24 FE calibration, kernel safety gate |
| [v3.6.3](docs/release-v3.6.3.md) | 2026-11-10 | Local run-log archive, log IDs, history screen |
| [v3.6.0](docs/release-v3.6.0.md) | 2026-11-07 | Added posix-cputimers 98260 engine (dual-engine switch) |

Full archive: [docs/README.md — Releases](docs/README.md#二发布说明).

---

<a id="telemetry"></a>
## Project Data

> [!NOTE]
> Anonymous aggregate statistics from optional in-app log sharing — no IP, city, or device identifiers. SVGs refresh every ~30 minutes.

<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=summary" alt="Usage" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=outcome" alt="Outcomes" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=firmware" alt="Firmware distribution" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=overview" alt="Repository overview" width="100%"></p>

<details>
<summary><strong>More charts (regions / stars / issue-PR activity / downloads)</strong></summary>
<br>

<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/stats.php?svg=country" alt="Regions" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=stars" alt="Stars" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=activity" alt="Issue / PR activity" width="100%"></p>
<p align="center"><img src="https://blog.nanoturtle.cn/rms24_api/repo.php?svg=downloads" alt="Downloads" width="100%"></p>

</details>

---

<a id="credits"></a>
## Open-Source Stack &amp; Credits

### Security Research &amp; Root Ecosystem

- [CVE-2026-43499](https://github.com/NebuSec/CyberMeowfia/tree/main/IonStack/CVE-2026-43499) research (IonStack / NebuSec)
- [SamTimer](https://github.com/RiosWesley/SamTimer) — reference implementation for the 98260 engine (safe-teardown patch submitted as [PR #2](https://github.com/RiosWesley/SamTimer/pull/2))
- [mrlihx/galaxy-s24-e1q-dzj3-temp-root](https://github.com/mrlihx/galaxy-s24-e1q-dzj3-temp-root) — DZJ3 port &amp; device verification on SM-S9210 (e1q)
- [Root-My-Galaxy](https://github.com/BuSung-dev/Root-My-Galaxy) / [Root-My-Galaxy-Payloads](https://github.com/BuSung-dev/Root-My-Galaxy-Payloads) — reference project &amp; payloads (Apache-2.0)
- [KernelSU](https://github.com/tiann/KernelSU) (GPL-2.0 / GPL-3.0) · [Zygisk-Next](https://github.com/Dr-TSNG/ZygiskNext) · [LSPosed](https://github.com/LSPosed/LSPosed) (GPL-3.0) · [KnoxPatch](https://github.com/salvogiangri/KnoxPatch)
- Everyone who reported devices, logs, and firmware tests

### Key App Dependencies

| Library | Purpose | License |
| :--- | :--- | :--- |
| [MochiUI (`mochi-compose`)](https://github.com/feice11/mochi-compose) | Liquid Glass Compose components &amp; Navigation 3 transitions | `Apache-2.0` |
| [Lucide Icons](https://lucide.dev) | Vector icon set (bundled via `mochi-icons`) | `ISC` |
| [Vector](https://github.com/JingMatrix/Vector) | `StatusHeader` brand banner &amp; appearance framework | `GPL-3.0` |
| [Shizuku](https://github.com/RikkaApps/Shizuku) | ADB / Shell authorization &amp; UserService binding | `Apache-2.0` |
| [AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) | Hidden API bypass for wireless pairing TLS | `Apache-2.0` |
| [AndroidX &amp; Jetpack Compose](https://developer.android.com/jetpack/compose) | Core, Lifecycle, WebKit, Material 3, Navigation 3 | `Apache-2.0` |
| [Kotlin &amp; kotlinx](https://github.com/JetBrains/kotlin) | Coroutines &amp; Serialization runtime | `Apache-2.0` |
| [OkHttp &amp; DoH](https://square.github.io/okhttp/) · [Coil 3](https://coil-kt.github.io/coil/) · [Gson](https://github.com/google/gson) | HTTP, DoH, image loading, JSON parsing | `Apache-2.0` |
| [Bouncy Castle](https://www.bouncycastle.org/) | Self-signed X.509 certificates &amp; TLS crypto | `MIT` |

> Full offline license texts are available inside the app under **About → Open-source libraries**.

---

## License

Released under the **[GNU General Public License v3.0](LICENSE)**. Third-party notices are available inside the app, in [docs/README.md](docs/README.md), and inside each payload directory.
