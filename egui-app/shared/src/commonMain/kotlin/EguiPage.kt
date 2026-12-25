// Copyright 2026, EGUI contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalScrollBarApi::class)

import com.elegantgeek.egui.ext.EgCardRow
import com.elegantgeek.egui.ext.EgPopupDeckState
import com.elegantgeek.egui.ext.LocalEgPopupDeck
import com.elegantgeek.egui.i18n.EgLocale
import com.elegantgeek.egui.i18n.tr
import LocalNavigator
import component.CardItem
import component.groupedCardItems
import component.otherPageSection
import navigation.Route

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
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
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
                subtitle = if (zh) "顶卡任意位置左右滑切上一张/下一张；横条上拉展开；卡身上滑关闭；点空白直接收起回本页" else "Swipe anywhere on the top card for previous/next; pull the handle up to expand; swipe up the body to dismiss; tap blank to dismiss back to this page",
                status = "↕",
            ),
        ),
        cancelText = tr("Cancel"),
        confirmText = tr("Confirm"),
        onCancel = { onAction(if (zh) "已取消卡片 #$number" else "Cancelled card #$number") },
        onConfirm = { onAction(if (zh) "已确认卡片 #$number" else "Confirmed card #$number") },
    )
}

/** EGUI 独立页：集中展示 EGUI 自有能力入口（`EgPopupDeck` 牌堆演示与交互说明、EGLC / EGM 纯 UI 面板演示入口、固定主题色入口）及演示页面入口。 */
@Composable
fun EguiPage(
    padding: PaddingValues,
) {
    val appState = LocalAppState.current
    val isWideScreen = LocalIsWideScreen.current
    val navigator = LocalNavigator.current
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

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface

    Scaffold(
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
                                    "Tap New to add a card and open the queue window. Tap blank to dismiss it back to this page; tap New again to bring the deck back with one more card.",
                                    "点击「新加」新增一张卡并打开排队窗口；点击空白处直接收起回本页；再次点击「新加」会重新唤出牌堆并新增一张。",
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
                            TextButton(
                                text = tr("New", "新加"),
                                onClick = {
                                    deck?.let { pushSampleCard(it, nextNumber) { lastAction = it } }
                                    nextNumber++
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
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
                                    "· 在当前顶卡（除顶部横条外）任意位置左右滑切换上一张/下一张，两端 overscroll 回弹；同一手势反向拖动会切换目标。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Text(
                                text = tr(
                                    "· Pull the top handle up: the rounded top card scales up proportionally to fill the screen while old text fades out; after fullscreen, page content fades in at normal size.",
                                    "· 顶部横条上拉：圆角顶卡等比放大铺满屏幕，放大时旧文字淡出，铺满后页面内容以正常字号渐显。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                            Text(
                                text = tr(
                                    "· Back closes only the top card, or collapses the expanded card first; swipe up on the card body to dismiss; tap blank to dismiss the deck back to this page.",
                                    "· 返回键只关闭最上一张（展开态先收起展开）；卡身上滑关闭；点空白直接收起排队窗口回本页。",
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                }

                item(key = "eguiEglcPanelTitle") {
                    SmallTitle(text = tr("EGLC Panel", "EGLC 面板"))
                }
                groupedCardItems(
                    keyPrefix = "eguiEglcPanel",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 12.dp,
                    items = listOf(
                        CardItem("eguiEglcPanelEntry") {
                            ArrowPreference(
                                title = tr("Open EGLC Panel demo", "打开 EGLC 面板演示"),
                                summary = tr(
                                    "Pure-UI log viewer: stats, search, level filter, export and clear confirmation (in-memory demo data)",
                                    "纯 UI 日志查看面板：统计、搜索、级别筛选、导出与清空确认（内存演示数据）",
                                ),
                                modifier = Modifier.navTransitionSource(
                                    Route.EglcPanel,
                                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                    sourceKey = "eguiEglcPanel",
                                ),
                                onClick = { navigator.push(Route.EglcPanel) },
                            )
                        },
                    ),
                )

                item(key = "eguiEgmPanelTitle") {
                    SmallTitle(text = tr("EGM Panel", "EGM 面板"))
                }
                groupedCardItems(
                    keyPrefix = "eguiEgmPanel",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 12.dp,
                    items = listOf(
                        CardItem("eguiEgmPanelEntry") {
                            ArrowPreference(
                                title = tr("Open EGM Panel demo", "打开 EGM 面板演示"),
                                summary = tr(
                                    "Pure-UI service panel: run status, ADB forwarding command and tool list (in-memory demo data)",
                                    "纯 UI 服务面板：运行状态、ADB 转发命令与工具列表（内存演示数据）",
                                ),
                                modifier = Modifier.navTransitionSource(
                                    Route.EgmPanel,
                                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                    sourceKey = "eguiEgmPanel",
                                ),
                                onClick = { navigator.push(Route.EgmPanel) },
                            )
                        },
                    ),
                )

                item(key = "eguiThemeColorTitle") {
                    SmallTitle(text = tr("Fixed Theme Color", "固定主题色"))
                }
                groupedCardItems(
                    keyPrefix = "eguiThemeColor",
                    outerTopPadding = 0.dp,
                    outerBottomPadding = 12.dp,
                    items = listOf(
                        CardItem("eguiThemeColorEntry") {
                            ArrowPreference(
                                title = tr("Theme Settings", "主题设置"),
                                summary = tr(
                                    "7 fixed presets (default green #36D167); light / dark / follow system follow MiuixTheme",
                                    "7 套固定预设色（默认绿色 #36D167）；亮 / 暗 / 跟随系统走 MiuixTheme",
                                ),
                                modifier = Modifier.navTransitionSource(
                                    Route.ThemeSettings,
                                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                    sourceKey = "eguiThemeSettings",
                                ),
                                onClick = { navigator.push(Route.ThemeSettings) },
                            )
                        },
                    ),
                )

                otherPageSection()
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
