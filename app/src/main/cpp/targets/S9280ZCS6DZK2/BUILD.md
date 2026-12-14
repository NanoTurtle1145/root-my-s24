# DZK2 98260 target build

目标：`S9280ZCS6DZK2` / `S9210ZCS6DZK2`（6.1.145-android14-11-3254743，2026-11-19 重编）。
e1q/e3q 的 DZK2 内核符号集相同（仅 7 个 rodata 符号差 0x3b），共用同一份 `libtimer`。

来源：`app/src/main/cpp/timer_samtimer.c` + `offsets.h`（DZK2 站点常量），编译：

```bash
aarch64-linux-android34-clang -O2 -static -pthread -s -Wl,--build-id=none \
  -DRMS_PHYS_SCAN=1 -o libtimer timer_samtimer.c
```

- libtimer：464,544 B
- sha256：`9b388dc0e91e2b68…`（完整值见资产）
- 关键常量：timer site 0x8193520、cred site 0x80e5158、task site 0x80ac27c、umh work 0x80d3a88、kdp_enable 0x97b0f18
- 状态：untested，先放 all/exp，等 #62 真机验证
