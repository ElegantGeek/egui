// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

package com.elegantgeek.egui.i18n

import android.content.res.Resources
import java.util.Locale

actual fun systemIsChinese(): Boolean {
    val language = runCatching {
        val locales = Resources.getSystem().configuration.locales
        if (locales.isEmpty) Locale.getDefault().language else locales[0].language
    }.getOrElse { Locale.getDefault().language }
    return isChineseLanguageTag(language)
}
