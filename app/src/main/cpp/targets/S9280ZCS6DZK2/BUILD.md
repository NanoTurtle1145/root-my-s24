# DZK2 98260 target build（e1q 验证源）

来源：https://github.com/mrlihx/galaxy-s24-e1q-dzj3-temp-root （`native/timer-dzj3-apk.c` + `native/offsets.h`，其 README 声明 S9210ZCS6DZK2 已实测成功）。
e1q/e3q 的 DZK2 内核仅 7 个 rodata 符号差 0x3b，共用同一份 `libtimer`。

编译（NDK r29，PIE 可执行）：

```bash
aarch64-linux-android34-clang -O2 -fPIE -fno-stack-protector \
  -Wno-unused-result -Wno-incompatible-pointer-types \
  -pie -s -Wl,--build-id=none -o libtimer timer-dzj3-apk.c
```

- `libtimer`：61,560 B（PIE 动态可执行，interpreter `/system/bin/linker64`）
- 关键常量：timer site 0x8193520、cred site 0x80e5158、task site 0x80ac27c、umh work 0x80d3a88
- 定标报告：`docs/port-98260-DZK2-e1q.md`
