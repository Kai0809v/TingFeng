package com.dreamct.tingfeng.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import com.dreamct.tingfeng.ui.design.TingHeaderVariant
import com.kyant.backdrop.Backdrop

/**
 * 页面顶栏（设置 / 统计 / 主页同款）：
 *
 * - 风笺（EDITORIAL）：近乎实心的 surface 横贯整宽，衬线大标题；
 * - 液态玻璃（GLASS）：圆角 26dp 的整块玻璃。传入 [backdrop] 且 API 31+
 *   时使用实时模糊/折射；否则回退半透明 surface + 白色高光描边 + 阴影；
 * - 紧凑（COMPACT）：实心 surface，隐藏 overline，标题缩小。
 *
 * 顶栏本身位于窗口顶部，顶部内边距包含 [statusBarTopPx]（状态栏区域由
 * 顶栏材质覆盖），页面滚动内容在其后方穿过。
 *
 * @param onBack 非空时在标题左侧显示返回按钮（二级页面使用）。
 */
@Composable
fun TingTopBar(
    title: String,
    statusBarTopPx: Int,
    modifier: Modifier = Modifier,
    overline: String? = null,
    subtitle: String? = null,
    backdrop: Backdrop? = null,
    onBack: (() -> Unit)? = null,
    onHeightChanged: (Int) -> Unit = {}
) {
    val tokens = LocalTingTokens.current
    val spec = tokens.spec
    val density = LocalDensity.current
    val statusBarDp = with(density) { statusBarTopPx.toDp() }

    val variant = spec.header
    val verticalPad = if (variant == TingHeaderVariant.COMPACT) 10.dp else 14.dp
    val contentPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = statusBarDp + verticalPad,
        bottom = verticalPad
    )

    val titleStyle = when (variant) {
        TingHeaderVariant.EDITORIAL -> TextStyle(
            fontFamily = if (spec.serifDisplay) FontFamily.Serif else FontFamily.SansSerif,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Normal
        )

        TingHeaderVariant.GLASS -> TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Normal
        )

        TingHeaderVariant.COMPACT -> TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold
        )
    }

    val glassShape = RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomStart = 26.dp,
        bottomEnd = 26.dp
    )
    val realGlass = variant == TingHeaderVariant.GLASS &&
            spec.glassChrome && backdrop != null && Build.VERSION.SDK_INT >= 31
    val glassAlpha = TingGlassOpacity.chrome(tokens.isDark)
    val glassFactor = TingGlassOpacity.chromeFactor(tokens.isDark)

    val barModifier = when {
        realGlass -> Modifier
            .fillMaxWidth()
            // 玻璃参数与调参文档见 TingLiquidGlass.kt
            // （https://github.com/Kyant0/AndroidLiquidGlass 可下载 demo 实时对比参数）
            .tingLiquidGlass(
                backdrop = requireNotNull(backdrop),
                shape = glassShape,
                isDark = tokens.isDark,
                tint = tokens.surface.copy(alpha = glassAlpha),
                blurRadius = TingGlassBlur.chrome().dp
            )

        variant == TingHeaderVariant.GLASS -> Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .shadow(5.dp, RoundedCornerShape(26.dp))
            .background(
                tokens.surface.copy(alpha = (0.85f * glassFactor).coerceIn(0f, 1f)),
                RoundedCornerShape(26.dp)
            )
            .border(
                1.dp,
                Color.White.copy(alpha = 0.35f),
                RoundedCornerShape(26.dp)
            )

        variant == TingHeaderVariant.COMPACT -> Modifier
            .fillMaxWidth()
            .background(tokens.surface, RectangleShape)

        else -> Modifier
            .fillMaxWidth()
            .background(tokens.surface.copy(alpha = 0.95f), RectangleShape)
    }

    Box(modifier.fillMaxWidth()) {
        Column(
            modifier = barModifier
                .onSizeChanged { onHeightChanged(it.height) }
                .padding(contentPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = "返回",
                            modifier = Modifier.size(24.dp),
                            tint = tokens.onSurface
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column(Modifier.weight(1f)) {
                    if (variant != TingHeaderVariant.COMPACT && overline != null) {
                        Text(
                            text = overline,
                            color = tokens.primary,
                            style = tokens.overlineStyle.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Text(
                        text = title,
                        modifier = Modifier.padding(top = 2.dp),
                        color = tokens.onSurface,
                        style = titleStyle,
                        maxLines = 1
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            modifier = Modifier.padding(top = 2.dp),
                            color = tokens.onSurfaceVariant,
                            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
