package com.dreamct.tingfeng.ui.settings

import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.MainActivity
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.background.TingBackgroundPainter
import com.dreamct.tingfeng.ui.components.TingCard
import com.dreamct.tingfeng.ui.components.TingChevronEnter
import com.dreamct.tingfeng.ui.components.TingChevronExpand
import com.dreamct.tingfeng.ui.components.TingChevronForward
import com.dreamct.tingfeng.ui.components.TingDivider
import com.dreamct.tingfeng.ui.components.TingRow
import com.dreamct.tingfeng.ui.components.TingSectionHeader
import com.dreamct.tingfeng.ui.components.TingTopBar
import com.dreamct.tingfeng.ui.components.TingTrailingValue
import com.dreamct.tingfeng.ui.components.TingValueRow
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.UiStyle
import com.dreamct.tingfeng.ui.home.CardStyleEngine
import com.dreamct.tingfeng.ui.home.ComposeNotificationPanel
import com.dreamct.tingfeng.ui.theme.TingTheme
import com.dreamct.tingfeng.utilities.AppWallpaperApplier
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** 设置页需要 Fragment 侧完成的动作（需要 Activity / Fragment 上下文的入口）。 */
class SettingsActions(
    val onPickWallpaper: () -> Unit = {},
    val onThemeClick: () -> Unit = {},
    val onUiStyleClick: () -> Unit = {},
    val onFilterClick: () -> Unit = {},
    val onDetailStyleClick: () -> Unit = {},
    val onOpenAuthor: () -> Unit = {},
    val onOpenUserList: () -> Unit = {},
    val onOpenPermission: () -> Unit = {},
    val onClearRecords: () -> Unit = {},
    val onShowTips: () -> Unit = {},
    val onServiceToggle: (Boolean) -> Unit = {}
)

/**
 * 设置页（全 Compose）：外观 / 记录 / 关于三组内容。
 *
 * 顶栏常驻悬浮在滚动内容之上；液态玻璃下页面内容（背景 + 滚动列表）
 * 录制进 layerBackdrop，供顶栏玻璃实时模糊采样。
 *
 * @param statusBarTopPx 状态栏高度（Fragment 传入，顶栏背景覆盖状态栏区域）
 * @param entranceTick 切页入场动画信号（自增触发）
 * @param serviceConnected 服务监控真实状态（Fragment 维护）
 * @param configVersion 外部配置变化版本（壁纸选择、过滤面板关闭后自增）
 */
@Composable
fun SettingsScreen(
    statusBarTopPx: Int,
    entranceTick: Int,
    serviceConnected: Boolean,
    configVersion: Int,
    actions: SettingsActions,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalTingTokens.current
    val density = LocalDensity.current

    val realGlassLayer = tokens.spec.glassChrome && Build.VERSION.SDK_INT >= 31
    val backdrop = rememberLayerBackdrop()
    val layerOrigin = remember { mutableStateOf(Offset.Zero) }

    var barHeightPx by remember { mutableIntStateOf(0) }
    val barOffset = remember { Animatable(0f) }
    var handledEntrance by remember { mutableIntStateOf(0) }
    val latestBarHeight = rememberUpdatedState(barHeightPx)
    val latestStatusBarTop = rememberUpdatedState(statusBarTopPx)

    // 切页入场：顶栏从屏幕外（含状态栏区域）滑回。
    // 只在切页信号变化时启动一次，避免首帧布局期间高度变化反复取消动画；
    // 首次触发时高度可能尚未测量，等高度就绪后再播放。
    LaunchedEffect(entranceTick) {
        if (entranceTick <= handledEntrance) return@LaunchedEffect
        handledEntrance = entranceTick
        if (latestBarHeight.value <= 0) {
            snapshotFlow { barHeightPx }.first { it > 0 }
        }
        barOffset.snapTo(-(latestBarHeight.value + latestStatusBarTop.value).toFloat())
        barOffset.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 240, easing = LinearOutSlowInEasing)
        )
    }

    val dockInset = androidx.compose.ui.res.dimensionResource(
        R.dimen.floating_dock_content_inset
    )
    val topContentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = with(density) { barHeightPx.toDp() } + 8.dp,
        // ComposeView 向上/向下各越界一个状态栏高度，底部补偿后页面末尾
        // 仍与 Dock 上方保持原间距
        bottom = dockInset + 16.dp + with(density) { statusBarTopPx.toDp() }
    )

    Box(modifier.fillMaxSize()) {
        if (realGlassLayer) {
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { layerOrigin.value = it.positionInWindow() }
                    .layerBackdrop(backdrop)
            ) {
                TingPageBackground(layerOrigin.value)
                SettingsContent(
                    contentPadding = topContentPadding,
                    serviceConnected = serviceConnected,
                    configVersion = configVersion,
                    actions = actions
                )
            }
        } else {
            SettingsContent(
                contentPadding = topContentPadding,
                serviceConnected = serviceConnected,
                configVersion = configVersion,
                actions = actions
            )
        }

        TingTopBar(
            title = "设置",
            overline = "听风",
            subtitle = "外观 · 记录 · 关于",
            statusBarTopPx = statusBarTopPx,
            backdrop = if (realGlassLayer) backdrop else null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, barOffset.value.roundToInt()) },
            onHeightChanged = { barHeightPx = it }
        )
    }
}

/** 页面背景（液态玻璃采样层内的底图）：内置背景 + 应用内壁纸 + 暗角。 */
@Composable
private fun TingPageBackground(origin: Offset) {
    val context = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val wallpaper by AppWallpaperApplier.wallpaperState.collectAsState()
    Canvas(Modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            if (origin != Offset.Zero) native.translate(-origin.x, -origin.y)
            TingBackgroundPainter.draw(
                canvas = native,
                width = windowSize.width,
                height = windowSize.height,
                context = context,
                wallpaper = wallpaper,
                wallpaperAlpha = TingConfig.wallpaperAlpha(context)
            )
            native.restore()
        }
    }
}

/** 页面内容：滚动分组列表。 */
@Composable
private fun SettingsContent(
    contentPadding: PaddingValues,
    serviceConnected: Boolean,
    configVersion: Int,
    actions: SettingsActions
) {
    val context = LocalContext.current
    val tokens = LocalTingTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
    ) {
        TingSectionHeader("外观")
        TingCard {
            WallpaperSettings(configVersion = configVersion, actions = actions)
            TingDivider()
            TingRow(
                iconRes = R.drawable.day_night,
                title = "主题设置",
                subtitle = "应用全局配色，深色模式跟随系统",
                onClick = actions.onThemeClick,
                trailing = {
                    TingTrailingValue(TingTheme.current(context).displayName)
                    Spacer(Modifier.width(8.dp))
                    TingChevronForward()
                }
            )
            TingDivider()
            TingRow(
                iconRes = R.drawable.design0,
                title = "界面风格",
                subtitle = "选择应用整体的界面材质与视觉效果",
                onClick = actions.onUiStyleClick,
                trailing = {
                    TingTrailingValue(uiStyleSummary(context))
                    Spacer(Modifier.width(8.dp))
                    TingChevronForward()
                }
            )
            TingDivider()
            CardStyleSettings(configVersion = configVersion)
        }

        TingSectionHeader("记录")
        TingCard {
            TingRow(
                iconRes = R.drawable.bolt,
                title = "服务监控",
                subtitle = "开启后记录系统通知",
                trailing = {
                    Switch(
                        checked = serviceConnected,
                        onCheckedChange = actions.onServiceToggle
                    )
                }
            )
            TingDivider()
            TingRow(
                iconRes = R.drawable.list1,
                title = "通知过滤",
                subtitle = filterSummary(context),
                onClick = actions.onFilterClick,
                trailing = { TingChevronEnter() }
            )
            TingDivider()
            TingRow(
                iconRes = R.drawable.list0,
                title = "卡片详情",
                subtitle = if (TingConfig.detailStyle(context) == TingConfig.DETAIL_STYLE_DIALOG) {
                    "对话框型（屏幕居中弹出）"
                } else {
                    "抽屉型（底部滑出）"
                },
                onClick = actions.onDetailStyleClick,
                trailing = { TingChevronEnter() }
            )
            TingDivider()
            var notificationEnabled by remember { mutableStateOf(false) }
            TingRow(
                iconRes = R.drawable.notification,
                title = "通知设置",
                trailing = {
                    Switch(
                        checked = notificationEnabled,
                        onCheckedChange = { notificationEnabled = it }
                    )
                }
            )
            TingDivider()
            var autoRestart by remember(configVersion) {
                mutableStateOf(TingConfig.shouldRestart(context))
            }
            TingRow(
                iconRes = R.drawable.refresh,
                title = "自动重启",
                trailing = {
                    Switch(
                        checked = autoRestart,
                        onCheckedChange = {
                            autoRestart = it
                            TingConfig.setShouldRestart(context, it)
                        }
                    )
                }
            )
            TingDivider()
            var autoUpdateEnabled by remember { mutableStateOf(false) }
            TingRow(
                iconRes = R.drawable.refresh,
                title = "自动更新",
                trailing = {
                    Switch(
                        checked = autoUpdateEnabled,
                        onCheckedChange = { autoUpdateEnabled = it }
                    )
                }
            )
        }

        Spacer(Modifier.height(16.dp))
        TingCard {
            TingRow(
                iconRes = R.drawable.storage,
                title = "数据导出",
                onClick = actions.onOpenUserList,
                trailing = {
                    Text(
                        text = "导出通知记录，规划中",
                        color = tokens.onSurfaceVariant,
                        style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
            )
            TingDivider()
            TingRow(
                iconRes = R.drawable.lock,
                title = "权限管理",
                onClick = actions.onOpenPermission,
                trailing = { TingChevronForward() }
            )
            TingDivider()
            TingRow(
                iconRes = R.drawable.clear,
                title = "清除记录",
                onClick = actions.onClearRecords,
                trailing = {
                    Text(
                        text = "删除记录的通知",
                        color = tokens.onSurfaceVariant,
                        style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
                    )
                }
            )
        }

        TingSectionHeader("关于")
        TingCard {
            TingRow(
                iconRes = R.drawable.info,
                title = "使用提示",
                onClick = actions.onShowTips,
                trailing = { TingChevronForward() }
            )
            TingDivider()
            TingRow(
                iconRes = R.drawable.info,
                title = androidx.compose.ui.res.stringResource(com.dreamct.tingfeng.R.string.info),
                onClick = actions.onOpenAuthor,
                trailing = { TingChevronForward() }
            )
            TingDivider()
            TingValueRow(title = "版本", value = remember { appVersion(context) })
        }
    }
}

// ------------------------- 壁纸 -------------------------

@Composable
private fun WallpaperSettings(
    configVersion: Int,
    actions: SettingsActions
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val tokens = LocalTingTokens.current

    val uri = remember(configVersion) { TingConfig.appWallpaperUri(context) }
    val hasImage = !uri.isNullOrBlank()
    var enabled by remember(configVersion) {
        mutableStateOf(
            TingConfig.appWallpaperEnabled(context) &&
                    !TingConfig.appWallpaperUri(context).isNullOrBlank()
        )
    }
    val thumb = rememberWallpaperThumbnail(uri)

    TingRow(
        iconRes = R.drawable.dashboard,
        title = "应用内壁纸",
        subtitle = "选取图片作为应用背景",
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = { checked ->
                    if (checked && !hasImage) {
                        // 未选择图片：保持关闭并直接拉起系统图片选择器
                        actions.onPickWallpaper()
                    } else {
                        enabled = checked
                        TingConfig.setAppWallpaperEnabled(context, checked)
                        activity?.let { AppWallpaperApplier.applyConfigured(it) }
                    }
                }
            )
        }
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 56.dp, end = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tokens.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = "应用内壁纸预览",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                androidx.compose.material3.Icon(
                    painter = painterResource(R.drawable.dashboard),
                    contentDescription = "应用内壁纸预览",
                    modifier = Modifier.size(24.dp),
                    tint = tokens.onSurfaceVariant
                )
            }
        }
        Text(
            text = if (hasImage) "已选择图片，点击可更换" else "尚未选择图片",
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            color = tokens.onSurfaceVariant,
            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
        )
        OutlinedButton(
            onClick = actions.onPickWallpaper,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier.height(40.dp)
        ) {
            Text("选择图片", style = TextStyle(fontSize = 14.sp))
        }
    }

    AnimatedVisibility(
        visible = enabled && hasImage,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        WallpaperAlphaSection(
            initialAlpha = remember(configVersion) { TingConfig.wallpaperAlpha(context) },
            onAlphaChange = { value ->
                TingConfig.setWallpaperAlpha(context, value)
                activity?.let { AppWallpaperApplier.applyConfigured(it) }
            }
        )
    }
}

@Composable
private fun WallpaperAlphaSection(
    initialAlpha: Float,
    onAlphaChange: (Float) -> Unit
) {
    val tokens = LocalTingTokens.current
    var alpha by remember(initialAlpha) { mutableFloatStateOf(initialAlpha) }

    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "壁纸不透明度",
                modifier = Modifier.weight(1f),
                color = tokens.onSurface,
                style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
            )
            Text(
                text = "${(alpha.coerceIn(0f, 1f) * 100f).toInt()}%",
                color = tokens.primary,
                style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
            )
        }
        Slider(
            value = alpha,
            onValueChange = {
                alpha = it
                onAlphaChange(it)
            },
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )
        Text(
            text = "调节应用内壁纸的显示强度（0%~100%）",
            color = tokens.onSurfaceVariant,
            style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
        )
    }
}

// ------------------------- 卡片样式 -------------------------

@Composable
private fun CardStyleSettings(
    configVersion: Int
) {
    val context = LocalContext.current
    val tokens = LocalTingTokens.current
    val density = LocalDensity.current

    var expanded by remember { mutableStateOf(false) }
    var styleType by remember(configVersion) { mutableStateOf(TingConfig.cardStyleType(context)) }
    var gradientId by remember(configVersion) { mutableStateOf(TingConfig.cardGradientId(context)) }
    var styleVersion by remember { mutableIntStateOf(0) }

    fun refreshHome() {
        (context as? MainActivity)?.refreshHomeCards()
    }

    TingRow(
        iconRes = R.drawable.design0,
        title = "卡片样式",
        subtitle = cardStyleSummary(context, styleType, gradientId),
        onClick = { expanded = !expanded },
        trailing = { TingChevronExpand(expanded = expanded) }
    )

    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column(Modifier.padding(bottom = 12.dp)) {
            StyleRadioRow(
                label = "动态颜色（跟随应用内主题）",
                selected = styleType == CardStyleEngine.TYPE_DYNAMIC,
                onSelect = {
                    styleType = CardStyleEngine.TYPE_DYNAMIC
                    TingConfig.setCardStyleType(context, styleType)
                    styleVersion++
                    refreshHome()
                }
            )
            StyleRadioRow(
                label = "渐变配色",
                selected = styleType == CardStyleEngine.TYPE_GRADIENT,
                onSelect = {
                    styleType = CardStyleEngine.TYPE_GRADIENT
                    TingConfig.setCardStyleType(context, styleType)
                    styleVersion++
                    refreshHome()
                }
            )
            AnimatedVisibility(
                visible = styleType == CardStyleEngine.TYPE_GRADIENT,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                GradientPresetRow(
                    selectedId = gradientId,
                    onSelect = { preset ->
                        gradientId = preset.id
                        TingConfig.setCardGradientId(context, preset.id)
                        styleVersion++
                        refreshHome()
                    }
                )
            }
            StyleRadioRow(
                label = "液态玻璃（折射与受光高光）",
                selected = styleType == CardStyleEngine.TYPE_LIQUID,
                onSelect = {
                    styleType = CardStyleEngine.TYPE_LIQUID
                    TingConfig.setCardStyleType(context, styleType)
                    styleVersion++
                    refreshHome()
                }
            )
            StyleRadioRow(
                label = "毛玻璃（半透明高光质感）",
                selected = styleType == CardStyleEngine.TYPE_GLASS,
                onSelect = {
                    styleType = CardStyleEngine.TYPE_GLASS
                    TingConfig.setCardStyleType(context, styleType)
                    styleVersion++
                    refreshHome()
                }
            )
            StyleRadioRow(
                label = "自定义图片（开发中）",
                selected = styleType == CardStyleEngine.TYPE_CUSTOM,
                enabled = false,
                onSelect = { }
            )

            Text(
                text = "效果预览（样式与滑块即时生效）",
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                color = tokens.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
            )
            val previewLog = remember {
                NotificationLog(
                    id = -1L,
                    time = System.currentTimeMillis(),
                    title = "通知标题预览",
                    content = "切换样式或壁纸，卡片效果即时更新。",
                    appName = "听风",
                    packageName = context.packageName
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
                    .height(132.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                ComposeNotificationPanel(
                    notifications = listOf(previewLog),
                    scrollToTopRequest = 0,
                    styleVersion = styleVersion,
                    // 预览卡没有悬浮顶栏，关闭顶部裁剪线，避免圆角被削平
                    topClipDp = 0f,
                    topInsetPx = (12f * density.density).roundToInt(),
                    onOpen = {},
                    onScroll = { _, _ -> },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun StyleRadioRow(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onSelect: () -> Unit
) {
    val tokens = LocalTingTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(enabled = enabled, onClick = onSelect)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            enabled = enabled
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = tokens.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
            style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)
        )
    }
}

/** 渐变预设色卡：扇形色板 + 名称，选中时主题色描边。 */
@Composable
private fun GradientPresetRow(
    selectedId: String,
    onSelect: (CardStyleEngine.GradientPreset) -> Unit
) {
    val tokens = LocalTingTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CardStyleEngine.GRADIENT_PRESETS.forEach { preset ->
            val selected = preset.id == selectedId
            Column(
                modifier = Modifier
                    .size(width = 96.dp, height = 108.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surfaceContainer)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) {
                            tokens.primary
                        } else {
                            Color.Black.copy(alpha = 0.12f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(preset) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                FanSwatch(colors = preset.colors, modifier = Modifier.size(48.dp))
                Text(
                    text = preset.name,
                    modifier = Modifier.padding(top = 8.dp),
                    color = tokens.primary,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
                )
            }
        }
    }
}

@Composable
private fun FanSwatch(colors: List<Int>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension / 2f - 2.dp.toPx()
        if (radius <= 0f) return@Canvas
        val sweep = 360f / colors.size
        colors.forEachIndexed { index, color ->
            drawArc(
                color = Color(color),
                startAngle = -90f + index * sweep,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f)
            )
        }
        drawCircle(
            color = Color.White,
            radius = radius - 0.75.dp.toPx(),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

// ------------------------- 小工具 -------------------------

@Composable
private fun rememberWallpaperThumbnail(uri: String?): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, key1 = uri) {
        value = null
        if (uri.isNullOrBlank()) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val parsed = Uri.parse(uri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(parsed).use { stream ->
                    requireNotNull(stream)
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / sample > 256) sample *= 2
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                context.contentResolver.openInputStream(parsed).use { stream ->
                    requireNotNull(stream)
                    BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }.value
}

private fun uiStyleSummary(context: android.content.Context): String {
    val style = UiStyle.current(context)
    return when {
        style != UiStyle.LIQUID_GLASS -> style.displayName
        Build.VERSION.SDK_INT >= 31 -> "液态玻璃 · Android 12+"
        else -> "液态玻璃 · 半透明回退"
    }
}

private fun filterSummary(context: android.content.Context): String {
    val apps = TingConfig.blockedPackages(context).size
    val keywords = TingConfig.blockedKeywords(context).size
    return if (apps == 0 && keywords == 0) {
        "屏蔽指定应用与关键词，命中即不记录"
    } else {
        "已屏蔽 $apps 个应用、$keywords 个关键词"
    }
}

private fun cardStyleSummary(
    context: android.content.Context,
    type: String,
    gradientId: String
): String {
    val name = when (type) {
        CardStyleEngine.TYPE_GRADIENT ->
            "渐变 · ${CardStyleEngine.findPreset(gradientId).name}"

        CardStyleEngine.TYPE_LIQUID -> "液态玻璃"
        CardStyleEngine.TYPE_GLASS -> "毛玻璃"
        CardStyleEngine.TYPE_CUSTOM -> "自定义"
        else -> "动态颜色"
    }
    return "当前：$name"
}

private fun appVersion(context: android.content.Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull().orEmpty()
