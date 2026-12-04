# RootMyS24 v3.8.0-alpha.2

预发布（alpha）。在 alpha.1 基础上新增 **SM-F9560（Z Fold6）DZJ1** 支持，并修正上一版对 S24 FE UFEZJ6 的判断。

## 新增：SM-F9560 国行 Z Fold6 · DZJ1（issue #61）

社区实测 `F9560ZCS4DZJ1`（内核 `6.1.145-android14-11-3254009`，2026-10-15 构建）与
`W9025ZCS4DZJ1` 是同一份内核二进制：

- 复用 `targets/W9025ZCS4DZJ1/libtimer`（与 DZJ3 载荷字节相同）
- 新增 `targets/F9560ZCS4DZJ1/libtimer`
- 条目 **SM-F9560 国行 Z Fold6 · DZJ1**（posix-cputimers 98260 / 3.2.5，`tested=true`）
- fold 包条目 6 条；all/exp 73 条

## S24 FE UFEZJ6：载荷需要重编（issue #51 跟进）

上一版（alpha.1）假设 `S721BXXUFEZJ6` 与 `S721BXXUEEZIF` 内核布局完全一致，直接复用了 r12s 载荷。
社区实测仍失败：

```
[!] safe_unlink: bad it_signal 0 (OFF_KITIMER_IT_SIGNAL wrong?)
```

说明 kallsyms/BTF 大小一致但 `struct k_itimer` 字段布局变了，**必须重新定标并重编载荷**。
本版先保留 `targets/S721BXXUFEZJ6/libtimer` 原样（等同 UEEZIF），下一版会用 BTF diff 后的新载荷替换；
在修好前，EZJ6 条目仍为 `tested=false`（只在 all/exp）。

## EZK1 状态（未变）

EZK1 仍按构建码临时拦截 98260：社区已确认 EZK1 可以用定标后的 SamTimer 成功 root，
但 RootMyS24 尚无 EZK1 专用 target（等 boot.img / fork 常量，见 #53/#63）。

## 其他

- 无其他代码改动；引擎命名、98260 强制引导、W9025/UFEZJ6 条目与 alpha.1 相同
