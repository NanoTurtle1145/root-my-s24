# RootMyS24 v3.8.0-beta.359

beta 预发布。**纯 Material 3 Expressive 界面重构**（仅 UI，漏洞引擎 / 载荷 / 驱动未改动）。

> 从 `refactor/md3e` 分支构建，`target_commitish` 指向该分支。功能与 v3.8.0-beta.1 一致，
> 变更仅限界面表现层。签名与正式版相同（`CN=S9280Root`），可直接覆盖安装。

## UI：纯 MD3E

主题层此前已是 `MaterialExpressiveTheme` + `MotionScheme.expressive()` + 8 档 expressive 形状；
本版把**屏幕组件层**也接入 Expressive 语言：

- **首页状态徽章**：`root complete` 由静态圆角盒改为 `MaterialShapes` + `Morph` 形状变形
  （Circle → Cookie9Sided），走 spatial 动效通道
- **设置页「常用 / 高级」切换**：由两枚独立 `FilterChip` 改为相连的 `ToggleButton`
  （connected leading/trailing shapes），选中项 morph 成药丸，共享同一容器边缘
- **关于页主标题**：改用 `titleLargeEmphasized` 字阶（editable emissive 重量），版本号保持等宽
- **引导页步进**：`AnimatedContent` 共享轴转场（水平 slide + fade），动效规格取自 `motionScheme`
- **语言切换 / 日志页软重启按钮**：手写 `tween` 改为 expressive effects/spatial 通道
- **日志页**：列表项加 `animateItem()`；顶部 6 个操作按钮改 `FlowRow` 自动换行，
  修复窄屏下末尾「Clear」被挤出屏幕、文字竖排裁切的问题

保留的设计语言：ambience 粒子背景、列表行的 20→4 关节圆角（品牌识别，review §6 的取舍），
splash 与 snackbar 进度条因与时序门/线性倒计时耦合，保留原手写动效。

## 兼容性

- 引擎、载荷、KSU 驱动、统计上报端点均未改动
- 支持机型 / 固件列表与 v3.8.0-beta.1 相同
- versionCode 359，s24 / all / fold / exp 四个 flavor

## 验证

- 真机 SM-S9280 / S9280ZHS6EZJ1（One UI 9.0, Android 17）装机：首页 / 设置 / 关于 / 日志
  暗色 + AMOLED 下渲染正常，无截断、无重叠、无崩溃
- 各 flavor 由 `tools/release_flavors.py` 校验版本与签名
