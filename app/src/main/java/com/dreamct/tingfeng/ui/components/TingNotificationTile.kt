package com.dreamct.tingfeng.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.home.CardStyleEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 通知卡（主页同款视觉，统计明细复用）。
 *
 * 与主页卡片的差异：主页是自定义堆叠布局，玻璃材质需要采样身后卡片的轮廓；
 * 统计明细是普通时间列表，因此这里保留同一套 CardStyleEngine 预设、圆角、
 * 图标/标题/正文排版与按压反馈，但玻璃类样式用半透明表面 + 高光描边近似，
 * 不做逐卡实时模糊，避免长列表滚动掉帧。
 *
 * 用法：
 * ```
 * // 日详情：显示应用与时间
 * TingNotificationTile(log = log, onClick = { open(log) })
 *
 * // 应用详情：应用身份由头部与左侧时间线承担
 * TingNotificationTile(log = log, showApp = false, showTime = false, onClick = { open(log) })
 * ```
 */
@Composable
fun TingNotificationTile(
    log: NotificationLog,
    modifier: Modifier = Modifier,
    showApp: Boolean = true,
    showTime: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalTingTokens.current
    val context = LocalContext.current
    val style = remember { TingConfig.cardStyleType(context) }
    val preset = remember { CardStyleEngine.findPreset(TingConfig.cardGradientId(context)) }
    val presetColors = remember(preset) { preset.colors.map { Color(it) } }
    val shape = RoundedCornerShape(tokens.spec.cardCornerDp.dp)
    val isGradient = style == CardStyleEngine.TYPE_GRADIENT
    val foreground = if (isGradient) Color.White else tokens.onSurface
    val clock = remember(log.time) {
        SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(log.time))
    }

    val surfaceModifier = when (style) {
        CardStyleEngine.TYPE_GRADIENT -> Modifier
            .background(
                Brush.linearGradient(presetColors),
                shape
            )
            .border(
                width = 1.dp,
                color = tokens.outlineVariant.copy(alpha = 0.35f),
                shape = shape
            )

        CardStyleEngine.TYPE_GLASS, CardStyleEngine.TYPE_LIQUID -> Modifier
            .background(
                tokens.surface.copy(alpha = if (tokens.isDark) 0.7f else 0.84f),
                shape
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (tokens.isDark) 0.16f else 0.55f),
                shape = shape
            )

        else -> Modifier.background(
            Brush.linearGradient(
                listOf(tokens.surface, tokens.primaryContainer, tokens.secondaryContainer)
            ),
            shape
        ).border(
            width = 1.dp,
            color = tokens.outlineVariant.copy(alpha = 0.35f),
            shape = shape
        )
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "notificationTilePress"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(surfaceModifier)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "查看通知详情",
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (showApp) {
                TingAppIcon(
                    packageName = log.packageName,
                    appName = log.appName,
                    size = 40.dp,
                    corner = 12.dp
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (showApp) 12.dp else 0.dp)
            ) {
                if (showApp || showTime) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showApp) {
                            Text(
                                text = log.appName.trim().ifBlank { "通知" },
                                style = tokens.metaStyle,
                                color = foreground.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        if (showTime) {
                            Text(
                                text = clock,
                                style = tokens.metaStyle,
                                color = foreground.copy(alpha = 0.52f),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
                Text(
                    text = log.title,
                    style = tokens.rowTitleStyle,
                    color = foreground,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (showApp || showTime) 2.dp else 0.dp)
                )
                if (log.content.isNotBlank()) {
                    Text(
                        text = log.content,
                        style = tokens.cardBodyStyle,
                        color = foreground.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
