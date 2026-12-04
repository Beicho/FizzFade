package io.github.qishui.automix.ui

import android.app.Activity
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import io.github.qishui.automix.ModuleActions
import io.github.qishui.automix.SettingsSchema
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.All
import top.yukonga.miuix.kmp.icon.extended.Background
import top.yukonga.miuix.kmp.icon.extended.Forward
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Refresh

private val groups = listOf(
    SettingsSchema.Group.LYRICS to "歌词",
    SettingsSchema.Group.PLAYER to "播放页",
    SettingsSchema.Group.TAB to "底栏",
    SettingsSchema.Group.TRIM to "精简",
    SettingsSchema.Group.PERF to "流畅度",
)

private fun toggleIcon(key: String): Pair<ImageVector, Color>? = when (key) {
    "ui_lyrics" -> MiuixIcons.Notes to Tint.Pink
    "ui_short_lyrics" -> MiuixIcons.Layers to Tint.Teal
    "ui_player" -> MiuixIcons.Music to Tint.Orange
    "ui_tab" -> MiuixIcons.All to Tint.Purple
    "ui_refresh" -> MiuixIcons.Refresh to Tint.Blue
    else -> null
}

@Composable
fun InterfacePage(store: SettingsStore, bottomPadding: Dp) {
    val activity = LocalContext.current as Activity
    val previews = Build.VERSION.SDK_INT >= 29
    PageScaffold(title = "界面", bottomPadding = bottomPadding) {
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
                            title = "预览歌词效果",
                            summary = "原创演示歌词，不需要打开汽水",
                            startAction = { IconTile(MiuixIcons.Forward, Tint.Indigo) },
                            onClick = { ModuleActions.previewLyrics(activity) },
                        )
                    }
                    if (previews && group == SettingsSchema.Group.PLAYER) {
                        SuperArrow(
                            title = "预览播放页效果",
                            summary = "点封面切换播放与暂停",
                            startAction = { IconTile(MiuixIcons.Background, Tint.Green) },
                            onClick = { ModuleActions.previewPlayer(activity) },
                        )
                    }
                }
            }
        }
        item(key = "note") {
            Footnote("部分选项要重启汽水才生效，改动后底栏上方会提示。界面功能出错时自动退回汽水原生界面。")
        }
    }
}
