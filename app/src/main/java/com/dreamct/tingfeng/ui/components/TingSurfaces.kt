package com.dreamct.tingfeng.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingStyleProvider
import com.dreamct.tingfeng.ui.design.TingStyleSpec
import com.dreamct.tingfeng.ui.design.UiStyle

/**
 * 设置类页面的公共 Compose 表面组件：分组标题、分组卡片、行、分隔线。
 *
 * 所有材质 / 圆角 / 颜色都从 [LocalTingTokens] 读取，
 * 页面层不再出现 `if (style == ...)`，风格差异只存在于组件内部。
 */

/** 分组标题（小号 overline，如「外观」「记录」「关于」）。 */
@Composable
fun TingSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    Text(
        text = title,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 8.dp),
        color = tokens.primary,
        style = tokens.overlineStyle.copy(fontWeight = FontWeight.Bold)
    )
}

/** 分组卡片：surface（95%）+ 1dp 描边 + 风格圆角，内部纵向排列行。 */
@Composable
fun TingCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalTingTokens.current
    val shape = RoundedCornerShape(tokens.spec.panelCornerDp.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.surface.copy(alpha = 0.95f))
            .border(1.dp, tokens.outlineVariant, shape),
        content = content
    )
}

/** 行间分隔线：默认从文字起始处（56dp = 16 行内边距 + 24 图标 + 16 间距）缩进。 */
@Composable
fun TingDivider(
    startIndentDp: Float = 56f,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndentDp.dp)
            .height(1.dp)
            .background(tokens.outlineVariant)
    )
}

/**
 * 设置行：可选前置图标 + 标题/副标题 + 尾部自定义内容。
 *
 * @param onClick 非空时整行可点击（带主题 ripple 与无障碍语义）
 * @param trailing 尾部内容（开关、数值文字、箭头等）
 */
@Composable
fun TingRow(
    title: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val tokens = LocalTingTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = tokens.onSurfaceVariant
            )
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = tokens.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    color = tokens.onSurfaceVariant,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}

/** 无图标的数值行（如「版本」）：文字从图标列对齐处开始。 */
@Composable
fun TingValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalTingTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 56.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = tokens.onSurface,
            style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
        )
        Text(
            text = value,
            color = tokens.onSurfaceVariant,
            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
        )
    }
}

/** 尾部「进入」箭头（Material 的 arrow_forward）。 */
@Composable
fun TingChevronForward(tint: Color = LocalTingTokens.current.onSurfaceVariant) {
    Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = tint
    )
}

/** 尾部「进入下一级」箭头（expand_more 旋转 270°，与旧布局一致）。 */
@Composable
fun TingChevronEnter(tint: Color = LocalTingTokens.current.onSurfaceVariant) {
    Icon(
        painter = painterResource(R.drawable.ic_expand_more),
        contentDescription = null,
        modifier = Modifier
            .size(24.dp)
            .rotate(270f),
        tint = tint
    )
}

/** 折叠面板箭头：展开时旋转 180°（动画时长与旧实现一致）。 */
@Composable
fun TingChevronExpand(
    expanded: Boolean,
    tint: Color = LocalTingTokens.current.onSurfaceVariant
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "chevronRotation"
    )
    Icon(
        painter = painterResource(R.drawable.ic_expand_more),
        contentDescription = if (expanded) "收起" else "展开",
        modifier = Modifier
            .size(24.dp)
            .rotate(rotation),
        tint = tint
    )
}

/** 尾部强调值（如当前主题名 / 界面风格）：主题色 14sp。 */
@Composable
fun TingTrailingValue(text: String) {
    val tokens = LocalTingTokens.current
    Text(
        text = text,
        color = tokens.primary,
        style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    )
}

// ------------------------- 双风格 Preview -------------------------

@Preview(name = "设置组件 · 风笺", showBackground = true)
@Composable
private fun SettingsComponentsWindNotePreview() {
    SettingsComponentsPreview(UiStyle.WIND_NOTE)
}

@Preview(name = "设置组件 · 液态玻璃", showBackground = true)
@Composable
private fun SettingsComponentsLiquidPreview() {
    SettingsComponentsPreview(UiStyle.LIQUID_GLASS)
}

@Composable
private fun SettingsComponentsPreview(style: UiStyle) {
    TingStyleProvider(specOverride = TingStyleSpec.of(style)) {
        val tokens = LocalTingTokens.current
        Column(
            Modifier
                .fillMaxWidth()
                .background(tokens.background)
                .padding(16.dp)
        ) {
            TingSectionHeader("外观")
            TingCard {
                TingRow(
                    iconRes = R.drawable.day_night,
                    title = "主题设置",
                    subtitle = "应用全局配色，深色模式跟随系统",
                    onClick = {},
                    trailing = {
                        TingTrailingValue("默认紫韵")
                        Spacer(Modifier.width(8.dp))
                        TingChevronForward()
                    }
                )
                TingDivider()
                TingRow(
                    iconRes = R.drawable.bolt,
                    title = "服务监控",
                    subtitle = "开启后记录系统通知",
                    trailing = {
                        Switch(checked = true, onCheckedChange = {})
                    }
                )
            }
        }
    }
}
