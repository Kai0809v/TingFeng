package com.dreamct.tingfeng.ui.components

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.dreamct.tingfeng.ui.design.LocalTingTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用图标：异步加载包图标，取不到时回退为首字母色块。
 *
 * 排行卡片与排行详情共用，避免每处各写一遍 `packageManager.getApplicationIcon`
 * 与主线程解码。图标按包名缓存，详情页整列表滚动时不会重复查询。
 *
 * 用法：
 * ```
 * TingAppIcon(packageName = item.packageName, appName = item.appName)
 * TingAppIcon(packageName = app.packageName, appName = app.appName, size = 38.dp, corner = 10.dp)
 * ```
 */
@Composable
fun TingAppIcon(
    packageName: String,
    appName: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    corner: Dp = 9.dp
) {
    val tokens = LocalTingTokens.current
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(
        initialValue = AppIconCache.get(packageName),
        key1 = packageName
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(96, 96)
                    .asImageBitmap()
            }.getOrNull()?.also { AppIconCache.put(packageName, it) }
        }
    }

    val shape = RoundedCornerShape(corner)
    val loaded = icon
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = appName,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tokens.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appName.take(1).ifBlank { "通" },
                color = tokens.onPrimaryContainer,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** 进程内图标缓存：同一应用在卡片与详情页之间复用，最多 48 个。 */
private object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(48)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    fun put(packageName: String, icon: ImageBitmap) {
        cache.put(packageName, icon)
    }
}
