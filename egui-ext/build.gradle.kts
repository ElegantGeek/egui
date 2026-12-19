// EGUI Ext — Compose + Miuix 风格的 EGUI 自有扩展（KMP 库，commonMain，Android 目标）
plugins {
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinMultiplatform)
}

group = BuildConfig.LIBRARY_ID

kotlin {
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
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.miuixUi)
            api(projects.miuixPreference)
            api(projects.miuixMaterial)
            implementation(projects.miuixBlur)
            implementation(projects.miuixGlass)
            implementation(projects.miuixSquircle)
            implementation(projects.miuixIconsSymbol)
            implementation(libs.jetbrains.compose.foundation)
        }
    }
}
