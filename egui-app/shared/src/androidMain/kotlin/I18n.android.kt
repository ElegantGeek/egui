// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.i18n

import java.util.Locale

actual fun systemIsChinese(): Boolean = Locale.getDefault().language.lowercase().startsWith("zh")
