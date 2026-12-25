// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.dokka)
    id("module.spotless")
}

// One documentation site covering every published Miuix module.
dependencies {
    dokka(project(":miuix-core"))
    dokka(project(":miuix-ui"))
    dokka(project(":miuix-preference"))
    dokka(project(":miuix-icons-symbol"))
    dokka(project(":miuix-material"))
    dokka(project(":miuix-blur"))
    dokka(project(":miuix-squircle"))
    dokka(project(":miuix-glass"))
    dokka(project(":miuix-nav"))
    dokka(project(":miuix-window"))
}