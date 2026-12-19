package io.github.qishui.automix;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * Re-skins one portrait play page card in Apple Music iOS 26 style without taking over any host
 * logic: flowing cover-colour backdrop, Liquid Glass action capsule &amp; top grabber, cover-tinted
 * ambient halo + glass bezel with spring pause scaling, and refined Apple Music typography / seekbar.
 * All host views stay in place and keep every touch; {@link #detach()} restores everything cleanly.
 */
final class PlayerSkin implements Choreographer.FrameCallback {
    interface Host { void failed(String stage, Throwable error); }

    static final float PAUSED_SCALE = 0.86f;

    private static final class SavedText {
        final TextView view;
        final Typeface typeface;
        final float letterSpacing;
        final ColorStateList colors;
        SavedText(TextView view) {
            this.view = view;
            typeface = view.getTypeface();
            letterSpacing = view.getLetterSpacing();
            colors = view.getTextColors();
        }
        void restore() {
            view.setTypeface(typeface);
            view.setLetterSpacing(letterSpacing);
            if (colors != null) view.setTextColor(colors);
            view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT);
        }
    }

    private static final class SavedSeek {
        final SeekBar bar;
        final ColorStateList progress, bg, thumb;
        SavedSeek(SeekBar bar) {
            this.bar = bar;
            progress = bar.getProgressTintList();
            bg = bar.getProgressBackgroundTintList();
            thumb = bar.getThumbTintList();
        }
        void restore() {
            bar.setProgressTintList(progress);
            bar.setProgressBackgroundTintList(bg);
            bar.setThumbTintList(thumb);
        }
    }

    private final ViewGroup root;
    private final View background, cover, titleBlock, actions, seekContainer;
    private final Host host;
    private final float dp;
    private LyricsBackdrop backdrop;
    private PlayerGlass glassLayer;

    // Cover springs: 0 scale, 1 corner radius (dp), 2 elevation (dp).
    private final float[] x = new float[3], v = new float[3];
    private boolean coverOn, glassOn, typeOn, playing = true, queued, attached, bezelApplied;
    private long lastFrame;
    private int lastShadowTint = Integer.MIN_VALUE;
    private ViewOutlineProvider savedOutline;
    private boolean savedClip;
    private float savedElevation, savedScaleX, savedScaleY;
    private GradientDrawable coverBezel;
    private final List<SavedText> savedTexts = new ArrayList<>();
    private final List<SavedSeek> savedSeeks = new ArrayList<>();

    private final ViewTreeObserver.OnPreDrawListener sync = this::sync;
    private ViewTreeObserver syncing;
    // The sync runs from the window's pre-draw list only while the card is in a window; the host
    // drops cards without telling us, and a listener left on the window would run forever.
    private final View.OnAttachStateChangeListener scope = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) { startSync(v); }
        @Override public void onViewDetachedFromWindow(View v) { stopSync(); }
    };
    private final View.OnLayoutChangeListener coverLayout = (view, l, t, r, b, ol, ot, or, ob) -> {
        if (attached && coverOn && ((r - l) != (or - ol) || (b - t) != (ob - ot))) apply();
    };
    private final ViewOutlineProvider outline = new ViewOutlineProvider() {
        @Override public void getOutline(View view, Outline out) {
            out.setRoundRect(0, 0, view.getWidth(), view.getHeight(), x[1] * dp);
        }
    };

    PlayerSkin(ViewGroup root, View background, View cover, View titleBlock, View actions, View seekContainer, Host host) {
        this.root = root;
        this.background = background;
        this.cover = cover;
        this.titleBlock = titleBlock;
        this.actions = actions;
        this.seekContainer = seekContainer;
        this.host = host;
        dp = root.getResources().getDisplayMetrics().density;
    }

    /** Adds the requested layers; returns a short description for the log. */
    String attach(boolean flowing, boolean shape, boolean glass, boolean typography) {
        attached = true;
        int index = background != null && background.getParent() == root ? root.indexOfChild(background) + 1 : 0;
        if (flowing && background != null) {
            backdrop = new LyricsBackdrop(root.getContext(), () -> host.failed("backdrop", new IllegalStateException("backdrop draw failed")));
            backdrop.setId(View.generateViewId());
            backdrop.yieldToLyrics();
            backdrop.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            root.addView(backdrop, index, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.setPlaying(playing);
            backdrop.follow(source());
            index++;
        }
        glassOn = glass;
        if (glass) {
            glassLayer = new PlayerGlass(root.getContext(), root, cover, actions, backdrop);
            glassLayer.setId(View.generateViewId());
            glassLayer.setPlayGlow(playing ? 1f : 0f);
            root.addView(glassLayer, index, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (backdrop != null) backdrop.onTick(glassLayer::invalidate);
        }
        if (shape && cover != null) {
            coverOn = true;
            savedOutline = cover.getOutlineProvider();
            savedClip = cover.getClipToOutline();
            savedElevation = cover.getElevation();
            savedScaleX = cover.getScaleX();
            savedScaleY = cover.getScaleY();
            x[0] = playing ? 1f : PAUSED_SCALE; x[1] = radius(playing); x[2] = elevation(playing);
            cover.setOutlineProvider(outline);
            cover.setClipToOutline(true);
            cover.addOnLayoutChangeListener(coverLayout);
            if (cover.getForeground() == null) {
                coverBezel = new GradientDrawable();
                coverBezel.setColor(Color.TRANSPARENT);
                coverBezel.setStroke(Math.max(1, Math.round(1f * dp)), Color.argb(48, 255, 255, 255));
                coverBezel.setCornerRadius(x[1] * dp);
                cover.setForeground(coverBezel);
                bezelApplied = true;
            }
            updateCoverShadow();
            apply();
        }
        typeOn = typography;
        if (typography) styleChrome();
        root.addOnAttachStateChangeListener(scope);
        if (root.isAttachedToWindow()) startSync(root);
        return "backdrop=" + (backdrop != null) + " glass=" + (glassLayer != null) + " cover=" + coverOn + " type=" + typeOn;
    }

    /** Updates live-toggleable layers without needing a card rebuild. */
    void updateLive(boolean glass, boolean typography, boolean refract) {
        if (!attached) return;
        if (glassLayer != null) {
            glassLayer.setVisibility(glass ? View.VISIBLE : View.GONE);
            glassLayer.setRefract(refract);
        }
        glassOn = glass;
        if (typography && !typeOn) { typeOn = true; styleChrome(); }
        else if (!typography && typeOn) { typeOn = false; restoreChrome(); }
    }

    private void startSync(View v) {
        if (!attached || syncing != null) return;
        syncing = v.getViewTreeObserver();
        syncing.addOnPreDrawListener(sync);
    }

    private void stopSync() {
        if (syncing != null && syncing.isAlive()) syncing.removeOnPreDrawListener(sync);
        syncing = null;
    }

    private Drawable source() {
        if (background instanceof ImageView) {
            Drawable image = ((ImageView) background).getDrawable();
            if (image != null) return image;
        }
        return background == null ? null : background.getBackground();
    }

    private static float radius(boolean playing) { return playing ? 20f : 28f; }
    private static float elevation(boolean playing) { return playing ? 24f : 6f; }

    /** From the player listener (host) or the demo; animates the cover toward the new state. */
    void playing(boolean value) {
        if (playing == value) return;
        playing = value;
        if (backdrop != null) backdrop.setPlaying(value);
        wake();
    }

    boolean animating() { return (backdrop != null && backdrop.animating()) || queued; }

    private boolean sync() {
        try {
            if (!attached) return true;
            if (backdrop != null) {
                backdrop.follow(source());
                backdrop.resume();
                if (coverOn) updateCoverShadow();
            }
            if (typeOn && savedTexts.isEmpty() && titleBlock != null) styleChrome();
        } catch (Throwable error) { host.failed("sync", error); }
        return true;
    }

    private void updateCoverShadow() {
        if (Build.VERSION.SDK_INT < 28 || cover == null) return;
        int accent = backdrop != null ? backdrop.color(0) : Color.BLACK;
        int deep = Color.rgb(Color.red(accent) / 3, Color.green(accent) / 3, Color.blue(accent) / 3);
        if (deep == lastShadowTint) return;
        lastShadowTint = deep;
        cover.setOutlineSpotShadowColor(deep);
        cover.setOutlineAmbientShadowColor(Color.BLACK);
    }

    private void styleChrome() {
        if (titleBlock != null && savedTexts.isEmpty()) {
            View nameBox = PlayerTrim.byClass(titleBlock, ".NameContainerView", 4);
            View artistBox = PlayerTrim.byClass(titleBlock, ".ArtistsTruncatingLayout", 4);
            Typeface titleFace = Typeface.create(Typeface.DEFAULT, 700, false);
            Typeface artistFace = Typeface.create(Typeface.DEFAULT, 500, false);
            if (nameBox != null) styleTexts(nameBox, titleFace, -0.018f, Color.WHITE, 4f * dp, 76);
            if (artistBox != null) styleTexts(artistBox, artistFace, 0f, Color.argb(196, 255, 255, 255), 3f * dp, 64);
            // Fallback for demo or simplified layouts without NameContainerView/ArtistsTruncatingLayout.
            if (nameBox == null && artistBox == null) {
                List<TextView> all = new ArrayList<>();
                collectTexts(titleBlock, all, 0);
                for (int i = 0; i < all.size(); i++) {
                    TextView tv = all.get(i);
                    savedTexts.add(new SavedText(tv));
                    if (i == 0) {
                        tv.setTypeface(titleFace);
                        tv.setLetterSpacing(-0.018f);
                        tv.setTextColor(Color.WHITE);
                        tv.setShadowLayer(4f * dp, 0f, 1f * dp, Color.argb(76, 0, 0, 0));
                    } else {
                        tv.setTypeface(artistFace);
                        tv.setTextColor(Color.argb(196, 255, 255, 255));
                        tv.setShadowLayer(3f * dp, 0f, 1f * dp, Color.argb(64, 0, 0, 0));
                    }
                }
            }
        }
        if (seekContainer != null && savedSeeks.isEmpty()) {
            styleSeeks(seekContainer, 0);
        }
    }

    private void styleTexts(View rootView, Typeface face, float tracking, int color, float shadowR, int shadowA) {
        List<TextView> views = new ArrayList<>();
        collectTexts(rootView, views, 0);
        for (TextView tv : views) {
            savedTexts.add(new SavedText(tv));
            tv.setTypeface(face);
            tv.setLetterSpacing(tracking);
            tv.setTextColor(color);
            tv.setShadowLayer(shadowR, 0f, 1f * dp, Color.argb(shadowA, 0, 0, 0));
        }
    }

    private static void collectTexts(View v, List<TextView> out, int depth) {
        if (depth > 6) return;
        if (v instanceof TextView) { out.add((TextView) v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out, depth + 1);
        }
    }

    private void styleSeeks(View v, int depth) {
        if (depth > 5) return;
        if (v instanceof SeekBar) {
            SeekBar bar = (SeekBar) v;
            savedSeeks.add(new SavedSeek(bar));
            bar.setProgressTintList(ColorStateList.valueOf(Color.argb(235, 255, 255, 255)));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(Color.argb(68, 255, 255, 255)));
            bar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) styleSeeks(g.getChildAt(i), depth + 1);
        }
    }

    private void restoreChrome() {
        for (SavedText s : savedTexts) s.restore();
        savedTexts.clear();
        for (SavedSeek s : savedSeeks) s.restore();
        savedSeeks.clear();
    }

    private void wake() {
        if (!attached || !coverOn || queued) return;
        queued = true;
        lastFrame = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void doFrame(long now) {
        queued = false;
        if (!attached || !coverOn) return;
        try {
            float dt = lastFrame == 0 ? 1f / 120f : Math.min(0.05f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            // Expressive buoyant lift on resume; calm, poised tuck-in on pause.
            boolean moving = PlayerModel.spring(x, v, 0, playing ? 1f : PAUSED_SCALE, playing ? 250f : 210f, playing ? 0.72f : 0.88f, dt, 0.0008f);
            moving |= PlayerModel.spring(x, v, 1, radius(playing), playing ? 280f : 240f, playing ? 0.88f : 0.95f, dt, 0.05f);
            moving |= PlayerModel.spring(x, v, 2, elevation(playing), playing ? 180f : 160f, playing ? 0.92f : 1f, dt, 0.05f);
            apply();
            if (moving) { queued = true; Choreographer.getInstance().postFrameCallback(this); }
        } catch (Throwable error) { host.failed("cover", error); }
    }

    private void apply() {
        cover.setPivotX(cover.getWidth() / 2f);
        cover.setPivotY(cover.getHeight() / 2f);
        cover.setScaleX(x[0]);
        cover.setScaleY(x[0]);
        cover.setElevation(x[2] * dp);
        if (coverBezel != null) coverBezel.setCornerRadius(x[1] * dp);
        cover.invalidateOutline();
        if (glassLayer != null) {
            float factor = (x[0] - PAUSED_SCALE) / (1f - PAUSED_SCALE);
            glassLayer.setPlayGlow(factor);
        }
    }

    /** Removes every layer and gives the cover &amp; chrome back their original state. */
    void detach() {
        if (!attached) return;
        attached = false;
        if (queued) Choreographer.getInstance().removeFrameCallback(this);
        queued = false;
        root.removeOnAttachStateChangeListener(scope);
        stopSync();
        restoreChrome();
        if (glassLayer != null) { root.removeView(glassLayer); glassLayer = null; }
        if (backdrop != null) { root.removeView(backdrop); backdrop = null; }
        if (coverOn) {
            coverOn = false;
            cover.removeOnLayoutChangeListener(coverLayout);
            cover.setOutlineProvider(savedOutline);
            cover.setClipToOutline(savedClip);
            cover.setElevation(savedElevation);
            cover.setScaleX(savedScaleX);
            cover.setScaleY(savedScaleY);
            if (bezelApplied) { cover.setForeground(null); bezelApplied = false; }
            coverBezel = null;
        }
    }

    View backdropView() { return backdrop; }
}
