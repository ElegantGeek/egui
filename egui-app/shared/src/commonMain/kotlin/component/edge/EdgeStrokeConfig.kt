// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package component.edge

import com.elegantgeek.egui.i18n.tr

import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.EdgeStrokes

internal object EdgeStrokeConfig {

    enum class Container(val displayName: String) {
        Disabled(tr("Disabled")),
        Large(tr("Large Container")),
        Medium(tr("Medium Container")),
        Small(tr("Small Container")),
    }

    fun get(container: Container, isDark: Boolean): EdgeStroke? = when (container) {
        Container.Disabled -> null
        Container.Large -> if (!isDark) EdgeStrokes.BigLight else EdgeStrokes.BigDark
        Container.Medium -> if (!isDark) EdgeStrokes.MiddleLight else EdgeStrokes.MiddleDark
        Container.Small -> if (!isDark) EdgeStrokes.SmallLight else EdgeStrokes.SmallDark
    }
}
