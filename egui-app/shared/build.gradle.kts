// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI shared UI module (forked from Miuix example:shared; Android target only).

import com.mikepenz.aboutlibraries.plugin.AboutLibrariesTask

plugins {
    alias(libs.plugins.aboutLibraries)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    id("module.kotlin-jvm-toolchain")
    id("module.spotless")
}

val generatedSrcDir: Provider<Directory> = layout.buildDirectory.dir("generated/miuix-example")

val generateSymbolIcons =
    tasks.register<GenerateSymbolIconsTask>("generateSymbolIcons") {
        description = "Generates the EGUI app's icon catalog from the variable symbol sources."
        val symbols = rootProject.layout.projectDirectory.dir("miuix-icons-symbol/src/commonMain/kotlin/top/yukonga/miuix/kmp/icon/symbol")
        symbolFiles.from(symbols.asFileTree.matching { include("*.kt") })
        outputDir.set(generatedSrcDir.map { it.dir("symbols") })
    }

group = BuildConfig.LIBRARY_ID

kotlin {
    android {
        androidResources.enable = true
        buildToolsVersion = BuildConfig.BUILD_TOOLS_VERSION
        compileSdk {
            version =
                release(BuildConfig.COMPILE_SDK) {
                    minorApiLevel = BuildConfig.COMPILE_SDK_MINOR
                }
        }
        minSdk = BuildConfig.MIN_SDK
        namespace = BuildConfig.APPLICATION_SHARED_ID
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateSymbolIcons)
            kotlin.srcDir(generatedSrcDir.map { it.dir("kotlin") })
            dependencies {
                api(projects.miuixUi)
                api(projects.miuixPreference)
                api(projects.miuixMaterial)
                api(projects.egui)
                api(libs.jetbrains.compose.components.resources)
                implementation(projects.miuixBlur)
                implementation(projects.miuixGlass)
                implementation(projects.miuixSquircle)
                implementation(projects.miuixIconsSymbol)
                implementation(projects.miuixNav)
                implementation(libs.androidx.navigationevent)
                implementation(libs.aboutlibraries.core)
                implementation(libs.kotlinx.serialization.core)
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.metrics.performance)
            implementation("androidx.core:core-ktx:1.19.0")
        }
    }
}

compose.resources {
    publicResClass = true
}

val generateVersionInfo =
    tasks.register<GenerateVersionInfoTask>("generateVersionInfo") {
        description = "GenerateVersionInfoTask"
        versionName.set(BuildConfig.APPLICATION_VERSION_NAME)
        versionCode.set(17)
        outputFile.set(generatedSrcDir.map { it.file("kotlin/misc/VersionInfo.kt") })
    }

aboutLibraries {
    export {
        outputFile = file("src/commonMain/composeResources/files/aboutlibraries.json")
        prettyPrint = true
    }
}

tasks.named("generateComposeResClass").configure {
    dependsOn(generateVersionInfo)
}
