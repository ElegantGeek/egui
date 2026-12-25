// EGUI SDK — Compose + Miuix 风格的 EGUI 自有组件库（KMP 库，commonMain，Android 目标）。
// 单模块单 artifact：Maven 坐标 com.elegantgeek.egui:egui:0.8.0；公共 API 名保持 Eg*，
// 包名 / namespace 保持 com.elegantgeek.egui.ext（迁移自原 egui-ext）。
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

    sourceSets {
        commonMain.dependencies {
            api(projects.miuixUi)
            implementation(projects.miuixBlur)
            implementation(projects.miuixGlass)
            implementation(libs.jetbrains.compose.foundation)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}