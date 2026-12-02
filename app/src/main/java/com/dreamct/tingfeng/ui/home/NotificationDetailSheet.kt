package com.dreamct.tingfeng.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.dreamct.tingfeng.R
import com.dreamct.tingfeng.data.NotificationLog
import com.dreamct.tingfeng.service.TingConfig
import com.dreamct.tingfeng.ui.components.TingLiquidGlassDialog
import com.dreamct.tingfeng.ui.design.TingView
import androidx.appcompat.R as AppCompatR
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 通知详情弹层：应用图标 + 应用名/时间 + 大标题 + 正文，
 * 支持复制全文、删除、关闭。
 *
 * 展示样式由「设置 → 记录 → 卡片详情」决定：
 *  - 抽屉型（默认）：从屏幕底部滑出的 BottomSheet；
 *  - 对话框型：屏幕居中弹出的对话框，复用同一套内容。
 */
object NotificationDetailSheet {

    fun show(
        context: Context,
        log: NotificationLog,
        onDelete: (NotificationLog) -> Unit
    ) {
        if (TingConfig.detailStyle(context) == TingConfig.DETAIL_STYLE_DIALOG) {
            showDialog(context, log, onDelete)
        } else {
            showSheet(context, log, onDelete)
        }
    }

    /** 抽屉型：保留拖拽把手，沿用液态玻璃底部弹层材质 */
    private fun showSheet(
        context: Context,
        log: NotificationLog,
        onDelete: (NotificationLog) -> Unit
    ) {
        val dialog = BottomSheetDialog(context)
        val root = buildContent(
            context = context,
            log = log,
            withHandle = true,
            onDismiss = { dialog.dismiss() },
            onDelete = {
                dialog.dismiss()
                onDelete(log)
            }
        )
        dialog.setContentView(root)
        TingLiquidGlassDialog.applyGlass(dialog)
        dialog.show()
    }

    /** 对话框型：屏幕居中弹出，无拖拽把手 */
    private fun showDialog(
        context: Context,
        log: NotificationLog,
        onDelete: (NotificationLog) -> Unit
    ) {
        lateinit var dialog: AlertDialog
        val root = buildContent(
            context = context,
            log = log,
            withHandle = false,
            onDismiss = { dialog.dismiss() },
            onDelete = {
                dialog.dismiss()
                onDelete(log)
            }
        )
        dialog = MaterialAlertDialogBuilder(context)
            .setView(root)
            .create()
        dialog.show()
    }

    private fun buildContent(
        context: Context,
        log: NotificationLog,
        withHandle: Boolean,
        onDismiss: () -> Unit,
        onDelete: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            if (withHandle) {
                setPadding(dp(context, 20f), dp(context, 8f), dp(context, 20f), dp(context, 24f))
            } else {
                setPadding(dp(context, 24f), dp(context, 20f), dp(context, 24f), dp(context, 12f))
            }
        }

        if (withHandle) {
            root.addView(
                View(context).apply { setBackgroundResource(R.drawable.handle_bar) },
                LinearLayout.LayoutParams(dp(context, 40f), dp(context, 4f)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(context, 18f)
                }
            )
        }

        // 应用图标 + 应用名 / 时间
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconFrame = FrameLayout(context)
        val iconView = ImageView(context)
        val icon = runCatching {
            context.packageManager.getApplicationIcon(log.packageName)
        }.getOrNull()
        if (icon != null) {
            iconView.setImageDrawable(icon)
        } else {
            iconView.visibility = View.GONE
            val letter = TextView(context).apply {
                text = log.appName.trim().take(1).ifBlank { "通" }
                textSize = 17f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(TingView.color(
                    context, com.google.android.material.R.attr.colorOnPrimaryContainer,
                    0xFF14263A.toInt()
                ))
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(context, 12f).toFloat()
                    setColor(TingView.color(
                        context, com.google.android.material.R.attr.colorPrimaryContainer,
                        0xFFDCE6F2.toInt()
                    ))
                }
            }
            iconFrame.addView(letter, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        iconFrame.addView(iconView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        header.addView(iconFrame, LinearLayout.LayoutParams(dp(context, 40f), dp(context, 40f)))

        val headerText = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 12f), 0, 0, 0)
        }
        headerText.addView(TextView(context).apply {
            text = log.appName.trim().ifBlank { "通知" }
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(TingView.onSurface(context))
        })
        headerText.addView(TextView(context).apply {
            text = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
                .format(Date(log.time))
            textSize = 12f
            setTextColor(TingView.onSurfaceVariant(context))
        })
        header.addView(headerText, LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        ))
        root.addView(header)

        root.addView(TextView(context).apply {
            text = log.title
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(TingView.onSurface(context))
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(context, 18f) })

        root.addView(TextView(context).apply {
            text = log.content
            textSize = 15f
            setLineSpacing(dp(context, 4f).toFloat(), 1f)
            setTextColor(TingView.onSurface(context))
            setTextIsSelectable(true)
            maxLines = 12
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(context, 10f) })

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        }
        val copy = MaterialButton(context).apply {
            text = "复制全文"
            setTextColor(TingView.color(
                context, com.google.android.material.R.attr.colorOnPrimaryContainer,
                0xFF14263A.toInt()
            ))
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                TingView.color(
                    context, com.google.android.material.R.attr.colorPrimaryContainer,
                    0xFFDCE6F2.toInt()
                )
            )
            cornerRadius = dp(context, 999f)
            setOnClickListener {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(
                    ClipData.newPlainText("notification", "${log.title}\n${log.content}")
                )
                Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
            }
        }
        actions.addView(copy)

        val delete = TextView(context).apply {
            text = "删除"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(TingView.color(
                context, AppCompatR.attr.colorError, 0xFFBA1A1A.toInt()
            ))
            setPadding(dp(context, 18f), dp(context, 10f), dp(context, 8f), dp(context, 10f))
            isClickable = true
            setOnClickListener { onDelete() }
        }
        actions.addView(delete)

        val close = TextView(context).apply {
            text = "关闭"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(TingView.primary(context))
            setPadding(dp(context, 16f), dp(context, 10f), dp(context, 4f), dp(context, 10f))
            isClickable = true
            setOnClickListener { onDismiss() }
        }
        actions.addView(close)

        root.addView(actions, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(context, 18f) })

        return root
    }

    private fun dp(context: Context, value: Float): Int = TingView.dp(context, value)
}
