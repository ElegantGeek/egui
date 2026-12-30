// EGUI SDK — 基于 Miuix 的插件层 / 上层组件包（KMP 库，commonMain，Android 目标；不改 Miuix 源码，只做加法）。
// 单模块单 artifact：Maven 坐标 com.elegantgeek.egui:egui:0.25.0；公共 API 名保持 Eg*，
// 包名 / namespace 保持 com.elegantgeek.egui.ext。
plugins {
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinMultiplatform)
    id("module.kotlin-jvm-toolchain")
    id("module.egui-publication")
}

kotlin {
    withSourcesJar(true)

    android {
        androidResources.enable = false
        buildToolsVersion = BuildConfig.BUILD_TOOLS_VERSION
        compileSdk {
            version =
                release(BuildConfig.COMPILE_SDK) {
                    minorApiLevel = BuildConfig.COMPILE_SDK_MINOR
                }
        }
        minSdk = BuildConfig.MIN_SDK
        namespace = "com.elegantgeek.egui.ext"
        withHostTest {}
    }

    jvm("desktop")

    sourceSets {
        named("desktopTest") {
            dependencies {
                implementation(libs.jetbrains.compose.ui.test)
            }
        }

        commonMain.dependencies {
            api(projects.miuixUi)
            api(projects.miuixBlur)
            api(projects.miuixGlass)
            implementation(libs.jetbrains.compose.foundation)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}