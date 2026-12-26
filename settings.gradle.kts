// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI: hard fork of Miuix; independent project repository.

@file:Suppress("UnstableApiUsage")

// 根项目名避开 SDK 子项目 `:egui`，否则类型安全访问器 getEgui() 与根项目访问器冲突。
rootProject.name = "egui-root"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
enableFeaturePreview("NO_IMPLICIT_LOOKUP_IN_PARENT_PROJECTS")
enableFeaturePreview("ENHANCED_GRAPH_ORDERING")

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        if (System.getenv("CI") == "true") {
            maven("https://maven-central.storage-download.googleapis.com/maven2")
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        if (System.getenv("CI") == "true") {
            maven("https://maven-central.storage-download.googleapis.com/maven2")
        }
        mavenCentral()
    }
}

includeBuild("build-logic")

// ---- 完整上游 Miuix 0.9.5 基线（只做加法，原封不动整体保存在同仓库；包名 top.yukonga.miuix.*）----
include(":miuix-core")
include(":miuix-ui")
include(":miuix-preference")
include(":miuix-material")
include(":miuix-blur")
include(":miuix-glass")
include(":miuix-squircle")
include(":miuix-icons-symbol")
include(":miuix-nav")
include(":miuix-window")

// ---- EGUI 插件层（独立于 Miuix 的加法组件包，不含 Demo / 示例 app；egui-native 为独立历史 View 模块）----
include(":egui-native")
include(":egui")
