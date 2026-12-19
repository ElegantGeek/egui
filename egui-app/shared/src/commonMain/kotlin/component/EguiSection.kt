// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0
// EGUI 风格扩展组件自然融入现有 demo 页面（不单独开页）。

package component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.elegantgeek.egui.ext.EgActionBar
import com.elegantgeek.egui.ext.EgCardRow
import com.elegantgeek.egui.ext.EgInfoCard
import com.elegantgeek.egui.ext.EgSectionCard
import com.elegantgeek.egui.ext.EgSectionLabel
import com.elegantgeek.egui.ext.EgSettingRow
import com.elegantgeek.egui.ext.EgSwitchRow
import com.elegantgeek.egui.ext.EgTokens
import com.elegantgeek.egui.ext.LocalEgPopupDeck
import com.elegantgeek.egui.i18n.EgLocale
import com.elegantgeek.egui.i18n.tr
import misc.VersionInfo
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 生成一张示例弹出卡片并压入牌堆。 */
private fun pushSampleCard(deck: com.elegantgeek.egui.ext.EgPopupDeckState, number: Int, onAction: (String) -> Unit) {
    val zh = EgLocale.isChinese
    val statusOpen = if (zh) "已开启" else "On"
    val statusWifi = if (zh) "已连接" else "Connected"
    deck.push(
        badge = "#$number",
        title = if (zh) "示例卡片 #$number" else "Sample Card #$number",
        subtitle = if (zh) "EGUI 弹出卡片 · 28dp 圆角 · Miuix Card" else "EGUI popup card · 28dp radius · Miuix Card",
        rows = listOf(
            EgCardRow(
                title = if (zh) "标题行" else "Title row",
                subtitle = if (zh) "可滚动正文行，超出高度时自动滚动" else "Scrollable body row, scrolls when content overflows",
                status = if (zh) "第 $number 张" else "Card $number",
            ),
            EgCardRow(
                title = if (zh) "状态行" else "Status row",
                subtitle = if (zh) "单一强调色状态点" else "Single accent status dot",
                status = statusOpen,
            ),
            EgCardRow(
                title = if (zh) "Wi-Fi" else "Wi-Fi",
                subtitle = if (zh) "已连接 EG-5G" else "Connected to EG-5G",
                status = statusWifi,
            ),
            EgCardRow(
                title = if (zh) "开关行" else "Switch row",
                subtitle = if (zh) "整行可点、右侧状态文字" else "Whole row is clickable with trailing status",
                status = if (zh) "已开启" else "On",
            ),
            EgCardRow(
                title = if (zh) "版本" else "Version",
                subtitle = "EGUI ${VersionInfo.VERSION_NAME} · Compose + Miuix",
                status = "v${VersionInfo.VERSION_NAME}",
            ),
            EgCardRow(
                title = if (zh) "提示" else "Hint",
                subtitle = if (zh) "横条上拉展开为完整窗口，卡身上滑关闭；点空白收起/再点恢复；屏幕左右边缘滑动切上一张/下一张" else "Pull the handle up to expand, swipe up on the card body to dismiss; tap blank to hide/restore; swipe from screen edges for previous/next",
                status = "↕",
            ),
        ),
        cancelText = tr("Cancel", "取消"),
        confirmText = tr("Confirm", "确认"),
        onCancel = { onAction(if (zh) "已取消卡片 #$number" else "Cancelled card #$number") },
        onConfirm = { onAction(if (zh) "已确认卡片 #$number" else "Confirmed card #$number") },
    )
}

/** Home 页上的 EGUI 弹出卡片 demo：开一张 / 再叠一张 / 关闭最上 / 全部关闭。 */
fun LazyListScope.eguiPopupCardSection() {
    item(key = "eguiPopupCards") {
        val deck = LocalEgPopupDeck.current
        var nextNumber by remember { mutableIntStateOf(1) }
        var lastAction by remember { mutableStateOf("") }
        val count = deck?.count ?: 0
        val zh = EgLocale.isChinese

        // 浮层工具条的「再叠一张」与 Home 本卡生成同一类示例卡片。
        SideEffect {
            if (deck != null) {
                deck.addCardAction = {
                    pushSampleCard(deck, nextNumber) { lastAction = it }
                    nextNumber++
                }
            }
        }
        DisposableEffect(deck) {
            onDispose { deck?.addCardAction = null }
        }

        SmallTitle(text = tr("EGUI Popup Cards", "EGUI 弹出卡片"))
        EgSectionCard(
            modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp),
            title = tr("Deck · Miuix Card", "牌堆 · Miuix 卡片"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = tr(
                        "Tap to pop cards from the deck. Stack several cards with the top toolbar; lower cards sink back with scale, offset and dim. Back closes only the top card; swipe up on the card body (not the top handle) to dismiss; pull the top handle up to expand into a full window; tap blank to hide and tap again to restore; swipe from the left/right screen edge for previous/next with overscroll at both ends.",
                        "点击从牌堆弹出卡片：顶部工具条可继续「再叠一张」，后层卡片缩放、下移并压暗沉到后台；返回键只关最上卡片；卡身（除顶部横条外）上滑关闭，横条上拉展开为完整窗口；点空白收起整副牌、再点恢复；从屏幕左右边缘滑动切换上一张/下一张，两端带 overscroll 回弹。",
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = EgTokens.Caption,
                )
                Text(
                    text = (if (zh) "牌堆中：$count 张" else "Cards in deck: $count") + if (lastAction.isNotEmpty()) "  ·  $lastAction" else "",
                    color = MiuixTheme.colorScheme.primary,
                    fontSize = EgTokens.Label,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EgActionBar(
                    primaryText = tr("Open popup card", "开一张弹出卡片"),
                    onPrimaryClick = {
                        deck?.let { pushSampleCard(it, nextNumber, { lastAction = it }) }
                        nextNumber++
                    },
                    secondaryText = tr("Add another card", "再叠一张"),
                    onSecondaryClick = {
                        deck?.let { pushSampleCard(it, nextNumber, { lastAction = it }) }
                        nextNumber++
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        text = tr("Dismiss top", "关闭最上"),
                        onClick = {
                            deck?.dismissTop()
                            lastAction = tr("Dismissed the top card", "已关闭最上卡片")
                        },
                        modifier = Modifier.weight(1f),
                        enabled = count > 0,
                    )
                    TextButton(
                        text = tr("Close all", "全部关闭"),
                        onClick = {
                            deck?.clear()
                            lastAction = tr("Closed all cards", "已全部关闭")
                        },
                        modifier = Modifier.weight(1f),
                        enabled = count > 0,
                    )
                }
            }
        }
    }
}

/** Button 页里的 EGUI 药丸按钮行（Miuix TextButton 重画）。 */
fun LazyListScope.eguiPillButtonDemo() {
    item(key = "eguiPillButtons") {
        var clicks by remember { mutableIntStateOf(0) }
        EgInfoCard(
            modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp),
        ) {
            EgSectionLabel(tr("EGUI Pill Buttons", "EGUI 药丸按钮"))
            Text(
                text = tr("Miuix TextButton with EGUI pill radius and single accent", "Miuix TextButton + EGUI 药丸圆角 + 单一强调色") +
                    (if (clicks > 0) " · " + (if (EgLocale.isChinese) "已点击 $clicks 次" else "Clicked $clicks×") else ""),
                modifier = Modifier.padding(bottom = 10.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = EgTokens.Caption,
            )
            EgActionBar(
                primaryText = tr("Confirm", "确认"),
                onPrimaryClick = { clicks++ },
                secondaryText = tr("Cancel", "取消"),
                onSecondaryClick = { clicks++ },
            )
        }
    }
}

/** Switch 页里的 EGUI 设置行 / 开关行（Miuix BasicComponent + SwitchPreference）。 */
fun LazyListScope.eguiRowsDemo() {
    item(key = "eguiRows") {
        var wifi by remember { mutableStateOf(true) }
        var notify by remember { mutableStateOf(false) }
        val zh = EgLocale.isChinese
        EgSectionCard(
            modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp),
            title = tr("EGUI Settings Rows", "EGUI 设置行"),
        ) {
            EgSettingRow(
                title = tr("Wi-Fi", "Wi-Fi"),
                subtitle = if (zh) "已连接 EG-5G" else "Connected to EG-5G",
                status = if (wifi) (if (zh) "已开启" else "On") else (if (zh) "未开启" else "Off"),
                statusColor = if (wifi) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                onClick = { wifi = !wifi },
            )
            EgSwitchRow(
                title = tr("Notifications", "通知"),
                subtitle = tr("Miuix SwitchPreference restyled by EGUI", "Miuix SwitchPreference 的 EGUI 风格设置行"),
                checked = notify,
                onCheckedChange = { notify = it },
            )
        }
    }
}
