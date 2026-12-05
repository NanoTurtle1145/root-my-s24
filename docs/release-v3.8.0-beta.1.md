# RootMyS24 v3.8.0-beta.1

beta 预发布。**撤回 v3.8.0-alpha.4 的错误结论与拦截**，恢复正常可用状态。

## 撤回：国行 DZJ3 之后"已修复"的判断有误

alpha.4 曾按"国行 DZJ3 之后 98260 / 43499 都已修复"加入硬拦截，并删除了 alpha.4 Release。
该结论**不成立**：

- 实际下载 `S9280ZCS6DZK2` 的 boot.img（partial-zip 取 boot.img.lz4）并与 DZH3（6.1.145 / 3254743）逐函数对比
- `do_timer_create`、`prepare_creds`、`dup_task_struct`、`exit_itimers`、`posix_cpu_timers_exit(_group)`、
  `begin_new_exec` 的调用顺序、futex/rtmutex 路径 **全部逐字节相同**
- 唯一可见变化是三星 dma-buf 加固；DZK2 只是重编后的偏移不同
  （timer `0x8193520`、cred `0x80e5158`、task `0x80ac27c`）

因此本版移除了「国行 DZJ3 之后一律拦截」的逻辑与 UI 提示。
DZK2 是否真的可打需要真机验证；专用 target 正在准备，暂不含在本 beta。

## 本版包含

- **EZK1 支持**（按 `S928U1UES6EZK1` boot.img 定标：三处调用点 +0x1c）
  - targets：`S928BXXS6EZK1`、`S928WVLU6EZK1`、`S928U1UES6EZK1`、`S928USQU6EZK1`
  - 条目 `S928BEZK1`（untested，all/exp）
- **SM-F9560 国行 Z Fold6 · DZJ1**（复用 W9025/DZJ3 载荷，tested）
- **W9025 国行 心系天下 W25 · DZJ1**（issue #58，tested）
- **S24 FE 欧版 S721BXXUFEZJ6**（untested，all/exp；载荷仍需 BTF diff 重编）
- 引擎正式名称 **posix-cputimers 98260**（SamTimer 仅为实现参考）
- 98260 强制引导：检测推荐 98260 却选 GhostLock → 开跑前拦截

## 已知问题

- DZK2：代码分析显示未修复，等待真机验证后再决定 target/拦截
- S24 FE UFEZJ6：`OFF_KITIMER_IT_SIGNAL` 不匹配，需重编载荷
- SM-M566B：boot.img 已获取，待定标
- EZK1：target 待真机反馈后转 tested
