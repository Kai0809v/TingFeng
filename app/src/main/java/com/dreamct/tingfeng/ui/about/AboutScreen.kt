package com.dreamct.tingfeng.ui.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.ui.components.TingCard
import com.dreamct.tingfeng.ui.components.TingChevronForward
import com.dreamct.tingfeng.ui.components.TingDivider
import com.dreamct.tingfeng.ui.components.TingRow
import com.dreamct.tingfeng.ui.components.TingPageScaffold
import com.dreamct.tingfeng.ui.components.TingSectionHeader
import com.dreamct.tingfeng.ui.design.LocalTingTokens

/** 关于页：应用信息 / 支持与反馈 / 关于作者，风格与设置页共用同一套 token。 */
@Composable
fun AboutScreen(
    statusBarTopPx: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalTingTokens.current
    val versionName = remember { appVersionName(context) }
    val authorEmail = stringResource(R.string.email1)

    // 与设置/统计页共用页面骨架：液态玻璃下内容会录制进 backdrop，
    // 顶栏玻璃实时模糊滚动内容，而不是回退成半透明纯色。
    TingPageScaffold(
        title = stringResource(R.string.info),
        statusBarTopPx = statusBarTopPx,
        entranceTick = 0,
        onBack = onBack,
        includeDockInset = false,
        extraBottomPadding = 24.dp,
        modifier = modifier
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = 16.dp)
        ) {
            TingCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 应用图标是 adaptive-icon XML，painterResource 不支持，
                    // 交给 ImageView 按系统自适应图标规则绘制
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                setImageResource(R.mipmap.ic_launcher)
                                contentDescription = "应用图标"
                                scaleType = ImageView.ScaleType.FIT_CENTER
                            }
                        },
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            color = tokens.onSurface,
                            style = TextStyle(
                                fontSize = 20.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "版本 $versionName",
                            modifier = Modifier.padding(top = 4.dp),
                            color = tokens.onSurfaceVariant,
                            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
                        )
                    }
                }
                TingDivider(startIndentDp = 20f)
                Text(
                    text = stringResource(R.string.tips_function).trim(),
                    modifier = Modifier.padding(20.dp),
                    color = tokens.onSurfaceVariant,
                    style = tokens.bodyStyle
                )
            }

            TingSectionHeader("支持与反馈")
            TingCard {
                TingRow(
                    iconRes = R.drawable.bug,
                    title = "GitHub 项目页",
                    subtitle = "查看源码、更新日志与问题反馈",
                    onClick = { openUrl(context, REPO_URL) },
                    trailing = { TingChevronForward() }
                )
                TingDivider()
                TingRow(
                    iconRes = R.drawable.share,
                    title = "分享应用",
                    subtitle = "把听风推荐给朋友",
                    onClick = { shareApp(context) },
                    trailing = { TingChevronForward() }
                )
            }

            TingSectionHeader("关于作者")
            TingCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.avatar_kai),
                        contentDescription = "作者头像",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Kai",
                            color = tokens.onSurface,
                            style = tokens.sectionTitleStyle
                        )
                        Text(
                            text = "路漫漫",
                            modifier = Modifier.padding(top = 2.dp),
                            color = tokens.onSurfaceVariant,
                            style = tokens.bodyStyle
                        )
                        Text(
                            text = "初学开发，有意见或建议欢迎联系",
                            modifier = Modifier.padding(top = 2.dp),
                            color = tokens.onSurfaceVariant,
                            style = tokens.cardBodyStyle
                        )
                    }
                }
                TingDivider(startIndentDp = 20f)
                TingRow(
                    iconRes = R.drawable.send,
                    title = "邮箱",
                    subtitle = authorEmail,
                    onClick = { copyEmail(context, authorEmail) },
                    trailing = {
                        Text(
                            text = "点击复制",
                            color = tokens.onSurfaceVariant,
                            style = tokens.metaStyle
                        )
                    }
                )
            }

            Text(
                text = "© 2026 听风 · 记录每一条通知",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                textAlign = TextAlign.Center,
                color = tokens.onSurfaceVariant.copy(alpha = 0.7f),
                style = tokens.metaStyle
            )
        }
    }
}

private const val REPO_URL = "https://github.com/Kai0809v/TingFeng"

private fun appVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull().orEmpty().ifBlank { "未知" }

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
    }
}

private fun shareApp(context: Context) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "推荐一个通知记录应用「听风」：$REPO_URL")
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "分享应用"))
    }.onFailure {
        Toast.makeText(context, "没有可用的分享应用", Toast.LENGTH_SHORT).show()
    }
}

private fun copyEmail(context: Context, email: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("邮箱", email))
    // Android 13+ 系统自带复制浮层，无需重复提示
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "邮箱已复制", Toast.LENGTH_SHORT).show()
    }
}
