package io.github.qishui.automix;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Every switch the module has, in one place. The settings app, the plain fallback screen, the
 * provider and the host-side cache all read this list, so a new switch is added exactly once.
 * Keys starting with {@code ui_} bump {@code ui_epoch} when changed (clears the host crash guard)
 * and do not depend on the mix master switch.
 */
public final class SettingsSchema {
    public static final String DURATION = "duration", EPOCH = "ui_epoch";
    public static final int DURATION_MIN = 2000, DURATION_MAX = 12000;

    public enum Group { MIX, LYRICS, PLAYER, TAB, TRIM, PERF }

    public static final class Toggle {
        public final String key, title, summary, parent;
        public final Group group;
        public final boolean fallback, restart;
        Toggle(Group group, String key, String title, String summary, String parent, boolean restart) {
            this.group = group; this.key = key; this.title = title; this.summary = summary;
            this.parent = parent; this.restart = restart; fallback = true;
        }
        public boolean ui() { return key.startsWith("ui_"); }
    }

    public static final List<Toggle> TOGGLES = Collections.unmodifiableList(Arrays.asList(
        new Toggle(Group.MIX, "enabled", "自动交叉混音", "曲尾两首歌重叠，平滑淡出淡入", null, false),
        new Toggle(Group.MIX, "adaptive", "智能过渡时机", "淡出处提前接歌，等新歌起音再淡入", "enabled", false),
        new Toggle(Group.MIX, "beatmatch", "对拍与轻微变速", "实验 · 节奏相近时对齐拍点，过后回原速", "adaptive", false),
        new Toggle(Group.MIX, "smooth", "平滑曲线", "限制两轨音量之和；关闭为线性淡变", "enabled", false),
        new Toggle(Group.MIX, "prerender", "预渲染下一首", "提前准备下一首，略增流量与内存", "enabled", true),

        new Toggle(Group.LYRICS, "ui_lyrics", "Apple Music 逐字歌词页", "替换全屏歌词页，关闭即恢复原生", null, true),
        new Toggle(Group.LYRICS, "ui_lyrics_word", "逐字扫字与微光", "有逐字时间逐字点亮并附带微光，否则逐行高亮", "ui_lyrics", false),
        new Toggle(Group.LYRICS, "ui_lyrics_blur", "歌词景深模糊", "非当前歌词按距离柔和虚化，聚焦正在唱的行", "ui_lyrics", false),
        new Toggle(Group.LYRICS, "ui_lyrics_seek", "点歌词跳转", "点按任意一行歌词跳转到该句播放", "ui_lyrics", true),
        new Toggle(Group.LYRICS, "ui_lyrics_bg", "封面流动背景", "提取封面配色铺满歌词页，随播放状态缓慢流动", "ui_lyrics", false),
        new Toggle(Group.LYRICS, "ui_short_lyrics", "播放页短歌词", "封面下单行逐字点亮，弹簧交错换行", null, false),

        new Toggle(Group.PLAYER, "ui_player", "Apple Music 播放页重塑", "流动背景、液态玻璃、封面光影与排版总开关，手势不变", null, true),
        new Toggle(Group.PLAYER, "ui_player_cover", "封面光影与暂停缩放", "Apple Music 比例封面、封面同色环境光影与暂停弹性缩放", "ui_player", false),
        new Toggle(Group.PLAYER, "ui_player_glass", "液态玻璃操控胶囊", "操作栏后方实时折射封面流光的玻璃胶囊与顶部指示条", "ui_player", false),
        new Toggle(Group.PLAYER, "ui_player_type", "Apple Music 排版与进度条", "优化歌名歌手字重对比与柔光投影，极简半透明进度条", "ui_player", false),
        new Toggle(Group.PLAYER, "ui_player_bg", "封面流动背景", "封面配色铺满播放页，播放时流动、暂停时轻缓漂移", "ui_player", false),

        new Toggle(Group.TAB, "ui_tab", "iOS 26 悬浮液态玻璃底栏", "悬浮液态玻璃胶囊底栏，保留原有点按与跳转逻辑", null, true),
        new Toggle(Group.TAB, "ui_tab_face", "Apple 风格图标与液态气泡", "填充图标；按住浮起折射气泡，支持滑动与甩动切页", "ui_tab", false),
        new Toggle(Group.TAB, "ui_tab_refract", "透镜折射与棱镜色散", "Android 13+ 启用球面折射、动态高光与边缘色散", "ui_tab", false),
        new Toggle(Group.TAB, "ui_tab_orb", "播放 Tab 独立圆钮", "「汽水」拆到右侧独立玻璃圆钮，图标随播放态切换", "ui_tab", false),
        new Toggle(Group.TAB, "ui_tab_haptic", "底栏触觉反馈", "滑动跨 Tab、甩动切页与点按圆钮时触发细腻震动", "ui_tab", false),
        // Part of the floating bar's hook: with the bar off, the host's own bar shows 福利 again.
        new Toggle(Group.TAB, "ui_tab_welfare", "隐藏福利 Tab", "底栏不再显示「福利」入口", "ui_tab", true),

        new Toggle(Group.TRIM, "ui_trim_tags", "隐藏歌名旁标签", "清理 VIP、无损、智能音效等杂乱角标", null, true),
        new Toggle(Group.TRIM, "ui_trim_follow", "隐藏关注按钮", "隐藏歌手名旁的「关注」按钮", null, true),
        new Toggle(Group.TRIM, "ui_trim_dots", "隐藏封面分页圆点", "隐藏底部小圆点，左右滑封面仍可用", null, true),
        new Toggle(Group.TRIM, "ui_trim_pendant", "隐藏活动挂件", "隐藏封面旁的活动小人等挂件", null, true),
        new Toggle(Group.TRIM, "ui_trim_coin", "隐藏金币入口", "隐藏播放页顶部的金币、宝箱入口", null, true),

        new Toggle(Group.PERF, "ui_refresh", "全局高刷新率", "给汽水的每个窗口请求屏幕最高刷新率", null, false),
        new Toggle(Group.PERF, "ui_blur_throttle", "实时模糊限速", "页头实时模糊每秒最多 15 次，更省电流畅", null, false)
    ));

    /** Boolean keys in provider/cache order: mix switches first, then interface switches. */
    static final String[] KEYS;
    static {
        List<String> keys = new ArrayList<>();
        for (Toggle toggle : TOGGLES) keys.add(toggle.key);
        KEYS = keys.toArray(new String[0]);
    }

    public static Toggle find(String key) {
        for (Toggle toggle : TOGGLES) if (toggle.key.equals(key)) return toggle;
        return null;
    }

    public static List<Toggle> group(Group group) {
        List<Toggle> result = new ArrayList<>();
        for (Toggle toggle : TOGGLES) if (toggle.group == group) result.add(toggle);
        return result;
    }

    public static int clampDuration(int value) { return Math.max(DURATION_MIN, Math.min(DURATION_MAX, value)); }

    private SettingsSchema() { }
}
