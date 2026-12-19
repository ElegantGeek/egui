# NOTICE — egui-native

`egui-native` 中的源代码、单元测试与 `docs/` 来自 **Elegant Geek UI** 项目
（用户提供，原作者 ElegantGeek；包名 `com.elegantgeek.egui`，类前缀 `Eg*`）。

- 保留其完整源码、测试、文档与设计 token；本仓库仅做了构建版本对齐
  （compileSdk/targetSdk 37、minSdk 26、AGP 9.5.3、JDK 17 字节码目标），未改动绘制逻辑。
- 该框架采用纯 Kotlin + Android 原生 `View` 实现（Canvas 自绘、手势状态机、玻璃/星芒 shader），
  在 EGUI 中作为「不能 Miuix 化」的原生层保留，可通过 `AndroidView` 嵌入 Compose。
- 如需 Miuix 风格的 Compose 版本，请使用 `egui-ext`（`com.elegantgeek.egui.ext`）。
