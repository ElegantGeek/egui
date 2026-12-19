// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalScrollBarApi::class)

import com.elegantgeek.egui.ext.EgCardRow
import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.LocalEgPopupDeck
import com.elegantgeek.egui.i18n.EgLocale
import com.elegantgeek.egui.i18n.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import misc.VersionInfo
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import utils.AdaptiveTopAppBar
import utils.BlurredBar
import utils.pageContentPadding
import utils.pageScrollModifiers
import utils.rememberBlurBackdrop

/** 生成一张示例弹出卡片并压入牌堆。 */
private fun pushSampleCard(
    deck: EgPopupDeckState,
    number: Int,
    onAction: (String) -> Unit,
) {
    val zh = EgLocale.isChinese
    val statusOn = if (zh) "已开启" else "On"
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
                status = statusOn,
            ),
            EgCardRow(
                title = tr("Wi-Fi"),
                subtitle = if (zh) "已连接 EG-5G" else "Connected to EG-5G",
                status = statusWifi,
            ),
            EgCardRow(
                title = if (zh) "开关行" else "Switch row",
                subtitle = if (zh) "整行可点、右侧状态文字" else "Whole row is clickable with trailing status",
                status = statusOn,
            ),
            EgCardRow(
                title = if (zh) "版本" else "Version",
                subtitle = "EGUI ${VersionInfo.VERSION_NAME} · Compose + Miuix",
                status = "v${VersionInfo.VERSION_NAME}",
            ),
            EgCardRow(
                title = if (zh) "提示" else "Hint",
                subtitle = if (zh) "顶卡任意位置左右滑切上一张/下一张；横条上拉展开；卡身上滑关闭；点空白收起/恢复" else "Swipe anywhere on the top card for previous/next; pull the handle up to expand; swipe up the body to dismiss; tap blank to hide/restore",
                status = "↕",
            ),
        ),
        cancelText = tr("Cancel"),
        confirmText = tr("Confirm"),
        onCancel = { onAction(if (zh) "已取消卡片 #$number" else "Cancelled card #$number") },
        onConfirm = { onAction(if (zh) "已确认卡片 #$number" else "Confirmed card #$number") },
    )
}

/** EGUI 独立页：仅展示 `EgPopupDeck` 牌堆演示与交互说明。 */
@Composable
fun EguiPage(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val contentUnderTopBar by remember(lazyListState) {
        computedStateOf { lazyListState.canScrollBackward }
    }

    val deck = LocalEgPopupDeck.current
    var nextNumber by remember { mutableIntStateOf(1) }
    var lastAction by remember { mutableStateOf("") }
    val count = deck?.count ?: 0
    val zh = EgLocale.isChinese

    // 浮层工具条的「再叠一张」与本页本卡生成同一类示例卡片。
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

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface

    Scaffold(
        modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier,
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    title = tr("EGUI"),
                    showTopAppBar = appState.showTopAppBar,
                    isWideScreen = isWideScreen,
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = contentUnderTopBar,
                    color = barColor,
                )
            }
        },
    ) { innerPadding ->
        val contentPadding = pageContentPadding(innerPadding, padding)
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.pageScrollModifiers(
                    appState.enableScrollEndHaptic,
                    appState.showTopAppBar,
                    topAppBarScrollBehavior,
                ),
                overscrollEffect = null,
                contentPadding = contentPadding,
            ) {
                item(key = "eguiDeckDemo") {
                    SmallTitle(text = tr("Popup Deck", "弹出卡片牌堆"))
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = tr(
                                    "Open sample cards from the deck. Later cards sink back with scale, offset and dim; use the buttons below to stack another, dismiss the top card, or close all.",
                                    "从牌堆弹出示例卡片：后层卡片缩放、下移并压暗沉到后台；可用下方按钮再叠一张、关闭最上或全部关闭。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Text(
                                text = (if (zh) "牌堆中：$count 张" else "Cards in deck: $count") +
                                    if (lastAction.isNotEmpty()) "  ·  $lastAction" else "",
                                color = MiuixTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TextButton(
                                    text = tr("Open popup card", "开一张弹出卡片"),
                                    onClick = {
                                        deck?.let { pushSampleCard(it, nextNumber) { lastAction = it } }
                                        nextNumber++
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    text = tr("Add another card", "再叠一张"),
                                    onClick = {
                                        deck?.let { pushSampleCard(it, nextNumber) { lastAction = it } }
                                        nextNumber++
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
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

                item(key = "eguiDeckGuide") {
                    SmallTitle(text = tr("Interaction Guide", "交互说明"))
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = tr(
                                    "· Swipe left/right anywhere on the current top card (outside the top handle) to switch between the previous/next card; both ends bounce back with overscroll.",
                                    "· 在当前顶卡（除顶部横条外）任意位置左右滑切换上一张/下一张，两端 overscroll 回弹。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Text(
                                text = tr(
                                    "· Pull the top handle up: the top card scales up proportionally to fill the screen, then cross-fades to normal-size adaptive full-screen content.",
                                    "· 顶部横条上拉：当前牌堆顶卡等比放大铺满屏幕，随后交叉淡变到正常字号自适应全屏内容。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Text(
                                text = tr(
                                    "· Back closes only the top card, or collapses the expanded card first; swipe up on the card body to dismiss; tap blank to hide the deck, and tap again to restore.",
                                    "· 返回键只关闭最上一张（展开态先收起展开）；卡身上滑关闭；点空白收起整副牌、再点恢复。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                }

                item(key = "eguiBottomSpacer") { Spacer(modifier = Modifier.height(12.dp)) }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(lazyListState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = contentPadding,
                topAppBarScrollBehavior = topAppBarScrollBehavior.takeIf { appState.showTopAppBar },
            )
        }
    }
}
