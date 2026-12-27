# Third-Party Notices

## Miuix
- Upstream: https://github.com/compose-miuix-ui/miuix
- License: Apache License 2.0 (see `LICENSE`)
- Copyright 2025–2026, compose-miuix-ui contributors
- This repository is a hard fork ("EGUI") of Miuix. Library module sources (`miuix-*`), their package names (`top.yukonga.miuix.*`) and copyright/SPDX headers are kept as-is; the original example/demo app and APK packaging have been removed, and all 10 `miuix-*` modules are preserved complete and unmodified from upstream Miuix 0.9.5 (the only build adaptation is removing the baselineprofile plugin/tasks/dependencies from `miuix-ui/build.gradle.kts`).

## EGUI add-on layer
- Copyright ElegantGeek
- Source: `egui/` module (`com.elegantgeek.egui:egui`), the plugin/add-on layer built on top of the complete upstream Miuix baseline.
- Public API uses the `Eg*` prefix and package `com.elegantgeek.egui.ext`; it does not modify Miuix source.
- License: Apache License 2.0 (see `LICENSE`).