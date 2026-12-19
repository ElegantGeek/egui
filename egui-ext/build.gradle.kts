// EGUI Ext — Compose + Miuix 风格的 EGUI 自有扩展（Miuix 化后的设计 token / 主题 / 组件）
plugins {
    id("com.android.library")
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.elegantgeek.egui.ext"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 26
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = false
        resValues = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    api(project(":egui-native"))
    api(project(":miuix-ui"))
    api(project(":miuix-preference"))
    api(project(":miuix-material"))
    implementation(project(":miuix-glass"))
    implementation(project(":miuix-blur"))
    implementation(project(":miuix-squircle"))
    implementation(libs.jetbrains.compose.foundation)
}
