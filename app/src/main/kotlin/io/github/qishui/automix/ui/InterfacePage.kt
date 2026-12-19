package io.github.qishui.automix.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.qishui.automix.ModuleActions
import io.github.qishui.automix.SettingsSchema
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.All
import top.yukonga.miuix.kmp.icon.extended.Background
import top.yukonga.miuix.kmp.icon.extended.Forward
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val groups = listOf(
    SettingsSchema.Group.PLAYER to "Apple Music 播放页",
    SettingsSchema.Group.LYRICS to "Apple Music 歌词",
    SettingsSchema.Group.TAB to "iOS 26 液态玻璃底栏",
    SettingsSchema.Group.TRIM to "页面精简",
    SettingsSchema.Group.PERF to "流畅度",
)

private fun toggleIcon(key: String): Pair<ImageVector, Color>? = when (key) {
    "ui_lyrics" -> MiuixIcons.Notes to Tint.Pink
    "ui_short_lyrics" -> MiuixIcons.Layers to Tint.Teal
    "ui_player" -> MiuixIcons.Music to Tint.Orange
    "ui_player_glass" -> MiuixIcons.Layers to Tint.Indigo
    "ui_tab" -> MiuixIcons.All to Tint.Purple
    "ui_tab_refract" -> MiuixIcons.Tune to Tint.Blue
    "ui_refresh" -> MiuixIcons.Refresh to Tint.Blue
    else -> null
}

@Composable
fun InterfacePage(store: SettingsStore, bottomPadding: Dp) {
    val activity = LocalContext.current as Activity
    val haptic = LocalHapticFeedback.current
    val previews = Build.VERSION.SDK_INT >= 29
    val fullApple = store.isApplePresetActive()
    PageScaffold(title = "界面", bottomPadding = bottomPadding) {
        item(key = "preset") {
            Section {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "Apple Music 完整风格",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (fullApple) {
                            "已启用全部播放页液态玻璃、封面光影、逐字歌词与 iOS 26 悬浮底栏。"
                        } else {
                            "一键开启全套 Apple Music 播放页、液态玻璃操控胶囊、逐字歌词与页面精简。"
                        },
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (previews) {
                        Spacer(Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                text = "预览播放页",
                                onClick = { ModuleActions.previewPlayer(activity) },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(10.dp))
                            TextButton(
                                text = "预览歌词",
                                onClick = { ModuleActions.previewLyrics(activity) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (!fullApple) {
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            text = "一键应用完整 Apple Music 视觉",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                store.applyApplePreset()
                                ModuleActions.toast(activity, "已开启全部 Apple Music 视觉选项")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
        for ((group, title) in groups) {
            item(key = group.name) {
                Section(title) {
                    for (toggle in SettingsSchema.group(group)) {
                        val icon = toggleIcon(toggle.key)
                        if (icon != null) ToggleRow(store, toggle) { IconTile(icon.first, icon.second) }
                        else ToggleRow(store, toggle)
                    }
                    if (previews && group == SettingsSchema.Group.LYRICS) {
                        SuperArrow(
                            title = "预览全屏逐字歌词",
                            summary = "体验双向级联、景深虚化与逐字微光",
                            startAction = { IconTile(MiuixIcons.Forward, Tint.Indigo) },
                            onClick = { ModuleActions.previewLyrics(activity) },
                        )
                    }
                    if (previews && group == SettingsSchema.Group.PLAYER) {
                        SuperArrow(
                            title = "预览 Apple Music 播放页",
                            summary = "点封面切换播放与暂停，可拖动底部液态玻璃栏",
                            startAction = { IconTile(MiuixIcons.Background, Tint.Green) },
                            onClick = { ModuleActions.previewPlayer(activity) },
                        )
                    }
                    if (fullApple && group == SettingsSchema.Group.PERF) {
                        SuperArrow(
                            title = "Apple Music 视觉已全开",
                            summary = "部分总开关调整后需强行停止并重开汽水音乐",
                            startAction = { IconTile(MiuixIcons.Ok, Tint.Green) },
                            onClick = { ModuleActions.openHostInfo(activity) },
                        )
                    }
                }
            }
        }
        item(key = "note") {
            Footnote("部分总开关要重启汽水才生效，改动后底栏上方会提示。新增的液态玻璃胶囊、景深模糊、透镜折射与触觉反馈开关支持实时生效；界面功能异常时自动退回原生界面。")
        }
    }
}
