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

// ---- Miuix 源码（硬分叉基线，保持原样；内部包名 top.yukonga.miuix.*）----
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

// ---- EGUI 自有 SDK（只交付组件库，不含 Demo / 示例 app）----
include(":egui-native")
include(":egui")
