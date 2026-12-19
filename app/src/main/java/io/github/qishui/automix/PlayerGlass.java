package io.github.qishui.automix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;

/**
 * Apple Music iOS 26 Liquid Glass layer for the portrait play page: sits right above the flowing
 * backdrop and behind the host's controls (never intercepts touches). Draws:
 * <ul>
 *   <li>a top sheet grabber pill below the status bar;</li>
 *   <li>a cover-tinted ambient halo behind the artwork that breathes with play/pause;</li>
 *   <li>an AGSL Liquid Glass capsule behind the action row refracting {@link LyricsBackdrop#FIELD}
 *       with chromatic edge dispersion, inner sheen and dual-lobe specular rim;</li>
 *   <li>a soft atmospheric contrast scrim behind the lower metadata &amp; controls.</li>
 * </ul>
 */
final class PlayerGlass extends View {
    private static final String PILL_SHADER =
        "uniform float2 screenSize;\n"
        + "uniform float4 pillRect;\n"
        + "uniform float radius;\n"
        + "uniform float refractionHeight;\n"
        + "uniform float refractionAmount;\n"
        + "uniform float dispersion;\n"
        + LyricsBackdrop.FIELD
        + "float sdCapsule(float2 p, float2 halfSize, float r) {\n"
        + "  float2 q = abs(p) - (halfSize - float2(r));\n"
        + "  return length(max(q, 0.0)) - r + min(max(q.x, q.y), 0.0);\n"
        + "}\n"
        + "float2 gradCapsule(float2 p, float2 halfSize, float r) {\n"
        + "  float2 q = abs(p) - (halfSize - float2(r));\n"
        + "  if (q.x > 0.0 || q.y > 0.0) return sign(p) * normalize(max(q, 0.0));\n"
        + "  float gx = step(q.y, q.x);\n"
        + "  return sign(p) * float2(gx, 1.0 - gx);\n"
        + "}\n"
        + "half4 main(float2 xy) {\n"
        + "  float2 halfSize = (pillRect.zw - pillRect.xy) * 0.5;\n"
        + "  float2 center = (pillRect.xy + pillRect.zw) * 0.5;\n"
        + "  float2 c = xy - center;\n"
        + "  float sd = sdCapsule(c, halfSize, radius);\n"
        + "  if (sd > 0.5) return half4(0.0);\n"
        + "  float h = max(screenSize.y, 1.0);\n"
        + "  float2 refracted = xy;\n"
        + "  float2 disp = float2(0.0);\n"
        + "  float gradR = min(radius * 1.4, min(halfSize.x, halfSize.y));\n"
        + "  float2 edgeGrad = gradCapsule(c, halfSize, gradR);\n"
        + "  if (-sd < refractionHeight) {\n"
        + "    float x = clamp(1.0 - max(-sd, 0.0) / max(refractionHeight, 1.0), 0.0, 1.0);\n"
        + "    float d = (1.0 - sqrt(max(0.0, 1.0 - x * x))) * refractionAmount;\n"
        + "    float2 radial = c / max(length(c), 1e-4);\n"
        + "    float2 g = normalize(edgeGrad + 0.15 * radial);\n"
        + "    refracted = xy - d * g;\n"
        + "    float corner = (c.x * c.y) / max(halfSize.x * halfSize.y, 1.0);\n"
        + "    disp = d * g * dispersion * (corner + 0.22 * (c.y / max(halfSize.y, 1.0)));\n"
        + "  }\n"
        + "  float3 col;\n"
        + "  if (dispersion > 0.001 && -sd < refractionHeight) {\n"
        + "    float3 cr = field((refracted + disp) / h);\n"
        + "    float3 cg = field(refracted / h);\n"
        + "    float3 cb = field((refracted - disp) / h);\n"
        + "    col = float3(cr.r, cg.g, cb.b);\n"
        + "  } else {\n"
        + "    col = field(refracted / h);\n"
        + "  }\n"
        + "  float lum = dot(col, float3(0.2126, 0.7152, 0.0722));\n"
        + "  col = mix(float3(lum), col, 1.48);\n"
        + "  col = mix(col * 0.76 + float3(0.05), float3(1.0), 0.12);\n"
        + "  float ny = clamp((xy.y - pillRect.y) / max(pillRect.w - pillRect.y, 1.0), 0.0, 1.0);\n"
        + "  float sheen = pow(max(1.0 - ny * 2.3, 1e-4), 2.0) * 0.15;\n"
        + "  float caustic = pow(max((ny - 0.68) / 0.32, 1e-4), 2.0) * 0.06;\n"
        + "  col += float3(sheen + caustic);\n"
        + "  float edgeMask = 1.0 - smoothstep(0.0, max(2.2, radius * 0.08), max(-sd, 0.0));\n"
        + "  float2 light = float2(-0.7071, -0.7071);\n"
        + "  float rim = 0.18 + pow(max(dot(edgeGrad, light), 1e-4), 2.0) * 0.82 + pow(max(dot(edgeGrad, -light), 1e-4), 2.6) * 0.48;\n"
        + "  col += float3(edgeMask * clamp(rim, 0.0, 1.0) * 0.44);\n"
        + "  float aa = clamp(0.5 - sd, 0.0, 1.0);\n"
        + "  return half4(half3(col) * aa, aa);\n"
        + "}\n";

    private static Object compiled;
    private static boolean compileFailed;

    private static Object shader() {
        if (compiled == null && !compileFailed && Build.VERSION.SDK_INT >= 33) {
            try { compiled = new RuntimeShader(PILL_SHADER); }
            catch (Throwable error) { compileFailed = true; }
        }
        return compiled;
    }

    private final ViewGroup root;
    private final View cover, actions;
    private final LyricsBackdrop backdrop;
    private final float dp;
    private final Paint scrimPaint = new Paint(), haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG),
        pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG), shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG),
        rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG), grabberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF coverRect = new RectF(), pillRect = new RectF(), grabberRect = new RectF(), scratch = new RectF();
    private final Matrix matrix = new Matrix();
    private final RadialGradient unitHalo = new RadialGradient(0f, 0f, 1f,
        new int[] {Color.argb(140, 255, 255, 255), Color.argb(56, 255, 255, 255), Color.TRANSPARENT},
        new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
    private int scrimH = -1;
    private int lastHaloColor = 0;
    private float playGlow = 1f;
    private boolean refract = true;

    PlayerGlass(Context context, ViewGroup root, View cover, View actions, LyricsBackdrop backdrop) {
        super(context);
        this.root = root;
        this.cover = cover;
        this.actions = actions;
        this.backdrop = backdrop;
        dp = context.getResources().getDisplayMetrics().density;
        shadowPaint.setColor(Color.argb(44, 0, 0, 0));
        shadowPaint.setMaskFilter(new android.graphics.BlurMaskFilter(14 * dp, android.graphics.BlurMaskFilter.Blur.NORMAL));
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(1.0f * dp);
        grabberPaint.setColor(Color.argb(96, 255, 255, 255));
        haloPaint.setShader(unitHalo);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** 0 = paused (calm aura), 1 = playing (radiant aura behind cover). */
    void setPlayGlow(float value) {
        float clamped = Math.max(0f, Math.min(1f, value));
        if (Math.abs(clamped - playGlow) > 0.005f) {
            playGlow = clamped;
            invalidate();
        }
    }

    void setRefract(boolean enabled) { refract = enabled; }

    @Override public boolean onTouchEvent(MotionEvent event) { return false; }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        boolean hardware = canvas.isHardwareAccelerated() && !LyricsBackdrop.capture(canvas, this);

        // 1. Soft lower atmospheric scrim so Apple Music white typography stays effortlessly legible.
        if (scrimH != h) {
            scrimH = h;
            scrimPaint.setShader(new LinearGradient(0f, h * 0.48f, 0f, h,
                new int[] {Color.TRANSPARENT, Color.argb(38, 0, 0, 0), Color.argb(82, 0, 0, 0)},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0f, h * 0.48f, w, h, scrimPaint);

        // 2. Apple Music top sheet grabber indicator pill.
        float topInset = topInset();
        float gw = 38f * dp, gh = 4.5f * dp;
        float gy = topInset + 10f * dp;
        grabberRect.set((w - gw) / 2f, gy, (w + gw) / 2f, gy + gh);
        canvas.drawRoundRect(grabberRect, gh / 2f, gh / 2f, grabberPaint);

        // 3. Cover-tinted luminous ambient halo behind the album artwork.
        if (cover != null && cover.getVisibility() == VISIBLE && cover.getWidth() > 0 && cover.getHeight() > 0 && locate(cover, coverRect)) {
            int accent = backdrop != null ? backdrop.color(0) : Color.rgb(120, 120, 140);
            if (accent != lastHaloColor) {
                lastHaloColor = accent;
                haloPaint.setColorFilter(new LightingColorFilter(accent | 0xFF000000, 0));
            }
            float radius = Math.max(coverRect.width(), coverRect.height()) * (0.64f + 0.14f * playGlow);
            float cx = coverRect.centerX();
            float cy = coverRect.centerY() + 14f * dp * playGlow;
            matrix.setScale(radius, radius);
            matrix.postTranslate(cx, cy);
            unitHalo.setLocalMatrix(matrix);
            haloPaint.setAlpha(Math.round(135 + 95 * playGlow));
            canvas.drawCircle(cx, cy, radius, haloPaint);
        }

        // 4. Liquid Glass capsule behind the play page action row.
        if (actions != null && actions.getVisibility() == VISIBLE && actions.getAlpha() > 0.05f
            && actions.getWidth() > 0 && actions.getHeight() > 0 && locate(actions, pillRect)) {
            float padX = 14f * dp, padY = 9f * dp;
            float minLeft = 18f * dp, maxRight = w - 18f * dp;
            pillRect.left = Math.max(minLeft, pillRect.left - padX);
            pillRect.right = Math.min(maxRight, pillRect.right + padX);
            pillRect.top -= padY;
            pillRect.bottom += padY;
            if (pillRect.width() > 32f * dp && pillRect.height() > 20f * dp) {
                float r = Math.min(pillRect.height() / 2f, 26f * dp);
                // Soft floating shadow beneath the glass pill.
                scratch.set(pillRect);
                scratch.offset(0f, 5f * dp);
                canvas.drawRoundRect(scratch, r, r, shadowPaint);

                Object program = (hardware && refract && backdrop != null && backdrop.shaderActive()) ? shader() : null;
                if (program != null) {
                    RuntimeShader s = (RuntimeShader) program;
                    s.setFloatUniform("screenSize", w, h);
                    s.setFloatUniform("pillRect", pillRect.left, pillRect.top, pillRect.right, pillRect.bottom);
                    s.setFloatUniform("radius", r);
                    s.setFloatUniform("refractionHeight", Math.min(13f * dp, r));
                    s.setFloatUniform("refractionAmount", 16f * dp);
                    s.setFloatUniform("dispersion", 0.35f);
                    backdrop.bindField(s);
                    pillPaint.setShader(s);
                    pillPaint.setAlpha(Math.round(255 * actions.getAlpha()));
                    canvas.drawRoundRect(pillRect, r, r, pillPaint);
                    pillPaint.setShader(null);
                } else {
                    int tint = backdrop != null ? backdrop.color(4) : Color.rgb(24, 24, 30);
                    pillPaint.setColor(Color.argb(Math.round(118 * actions.getAlpha()), Color.red(tint), Color.green(tint), Color.blue(tint)));
                    canvas.drawRoundRect(pillRect, r, r, pillPaint);
                    pillPaint.setColor(Color.argb(Math.round(26 * actions.getAlpha()), 255, 255, 255));
                    canvas.drawRoundRect(pillRect, r, r, pillPaint);
                    rimPaint.setColor(Color.argb(Math.round(78 * actions.getAlpha()), 255, 255, 255));
                    canvas.drawRoundRect(pillRect, r, r, rimPaint);
                }
            }
        }
    }

    private float topInset() {
        WindowInsets insets = getRootWindowInsets();
        if (insets == null) return 32f * dp;
        int top = Build.VERSION.SDK_INT >= 30
            ? insets.getInsets(WindowInsets.Type.statusBars()).top
            : insets.getSystemWindowInsetTop();
        return Math.max(12f * dp, top);
    }

    /** Maps {@code target} into {@code root}'s coordinate space, returning false if detached. */
    private boolean locate(View target, RectF out) {
        float x = 0f, y = 0f;
        View cur = target;
        int guard = 0;
        while (cur != null && cur != root && guard++ < 16) {
            x += cur.getLeft() + cur.getTranslationX();
            y += cur.getTop() + cur.getTranslationY();
            if (!(cur.getParent() instanceof View)) return false;
            cur = (View) cur.getParent();
        }
        if (cur != root) return false;
        out.set(x, y, x + target.getWidth(), y + target.getHeight());
        return true;
    }
}
