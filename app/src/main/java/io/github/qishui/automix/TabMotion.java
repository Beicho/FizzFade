package io.github.qishui.automix;

/**
 * Motion of the floating bar's selection, after the iOS 26 tab bar as recreated in Kyant's
 * LiquidBottomTabs and DampedDragAnimation (https://github.com/Kyant0/AndroidLiquidGlass catalog,
 * Apache-2.0, Copyright 2025 Kyant). At rest the selection is a flat platter under one tab; a touch
 * lifts it into a lens bubble ({@link #press} 0 → 1, scale up to 78/56 with slightly different
 * X and Y springs, so it wobbles like gel), the bubble follows the finger or glides to a tapped tab
 * and stretches along its motion, and it drops back once it is within 2.5% of its target.
 *
 * <p>Positions are fractional tab indices. Pure Java and frame-rate independent, so it can be
 * tested on the JVM; the caller steps it once per frame with the frame's time.
 */
final class TabMotion {
    static final float LIFT = 78f / 56f;
    /** Shortest lift for a tap, so a tap on the selected tab still reads as a press. */
    static final float HOLD = 0.12f;
    /** Most the bubble stretches with speed (Kyant uses 0.2; a little calmer here). */
    static final float STRETCH = 0.15f;
    private static final float H = 1f / 240f;

    /** The bubble's centre as a fractional tab index, and the index it is heading to. */
    float value, target;
    /** 0 = flat platter, 1 = lifted lens. */
    float press;
    /** Lift scale before the motion stretch. */
    float scaleX = 1f, scaleY = 1f;
    /** Smoothed speed in tab ranges per second (signed). */
    float velocity;
    /** The capsule's rubber-band shift toward a drag or tap impulse, in px. */
    float panel;
    /** Interactive highlight: strength 0..1. */
    float glow;
    /** 1 while some capsule tab is selected, fades to 0 when the selection leaves the capsule. */
    float shown = 1f;
    /** Soft edge lean (in fractional tab units) when dragging past the first or last tab. */
    float lean;
    /** Whether the last {@link #step} moved any spring (a held, motionless bubble only keeps time). */
    boolean springing;

    private float valueV, pressV, scaleXV, scaleYV, velocityV, panelV, glowV, shownV, leanV;
    private float drift, maxPanel = 1f, width = 1f, held, dragVel, lastTarget, rawOver;
    private int count = 1;
    private boolean lifted, dragging, releasing, placed, visible = true;

    /** Number of tabs in the capsule and the capsule width (px) for the rubber band (max 4dp). */
    void layout(int tabs, float capsuleWidth, float maxShift) {
        count = Math.max(1, tabs);
        width = Math.max(1f, capsuleWidth);
        maxPanel = maxShift;
        float max = count - 1;
        if (target > max) target = max;
        if (value > max) value = max;
    }

    int count() { return count; }

    /** First placement or a re-layout: no animation. */
    void jump(int index) {
        value = target = lastTarget = clamp(index);
        valueV = velocity = velocityV = dragVel = lean = leanV = rawOver = 0f;
        placed = true;
    }

    boolean placed() { return placed; }

    /** Whether the capsule currently owns the selection (false while the round button is selected). */
    void visible(boolean on) { visible = on; }

    /** A tap or a selection made elsewhere: lift, glide to {@code index}, drop near it. */
    void select(int index) {
        if (!placed) { jump(index); return; }
        float next = clamp(index);
        float delta = next - value;
        dragging = false;
        dragVel = 0f;
        rawOver = 0f;
        target = lastTarget = next;
        // A subtle capsule recoil impulse in the direction of a tab jump makes taps feel physical.
        if (Math.abs(delta) >= 0.5f && maxPanel > 0f) {
            panelV += Math.signum(delta) * Math.min(1.5f, Math.abs(delta)) * maxPanel * 3.4f;
        }
        lift();
        releasing = true;
    }

    /** Finger down at fractional index {@code at}. */
    void down(float at) {
        if (!placed) jump(Math.round(clamp(at)));
        dragging = true;
        releasing = false;
        drift = 0f;
        dragVel = 0f;
        float c = clamp(at);
        rawOver = at - c;
        target = lastTarget = c;
        lift();
    }

    /** Finger moved to fractional index {@code at}, {@code dx} px since the last event. */
    void drag(float at, float dx) {
        if (!dragging) return;
        float c = clamp(at);
        rawOver = at - c;
        target = c;
        drift += dx;
    }

    /** Finger up: projects flick momentum (Apple Fluid Interfaces) and settles on the target tab. */
    int up() {
        float projected = clamp(target + Math.max(-0.62f, Math.min(0.62f, dragVel * 0.085f)));
        int index = Math.round(projected);
        dragging = false;
        drift = 0f;
        rawOver = 0f;
        // Seamless velocity handoff from finger to settle spring when flicking toward the landing tab.
        if (Math.signum(dragVel) == Math.signum(index - value) && Math.abs(dragVel) > Math.abs(valueV)) {
            valueV = valueV * 0.4f + dragVel * 0.6f;
        }
        dragVel = 0f;
        target = lastTarget = index;
        releasing = true;
        return index;
    }

    /** Gesture cancelled: back to {@code selected}. */
    void cancel(int selected) {
        dragging = false;
        drift = 0f;
        dragVel = 0f;
        rawOver = 0f;
        if (selected >= 0) target = lastTarget = clamp(selected);
        releasing = true;
    }

    boolean dragging() { return dragging; }

    boolean lifted() { return lifted; }

    /** Index the bubble will settle on. */
    int settling() { return Math.round(clamp(target)); }

    /** Dynamic rim specular angle (degrees): shifts subtly with bubble position and motion. */
    float lightAngleDeg() {
        float norm = count > 1 ? (value / (count - 1f)) * 2f - 1f : 0f;
        float velTilt = Math.max(-1f, Math.min(1f, velocity * 0.45f));
        return -135f + norm * 8f + velTilt * 10f;
    }

    private void lift() {
        if (!lifted) held = 0f;
        lifted = true;
    }

    private float clamp(float at) { return Math.max(0f, Math.min(count - 1, at)); }

    private static float rubberband(float overshoot, float limit) {
        float a = Math.abs(overshoot);
        if (a < 1e-4f) return 0f;
        return Math.signum(overshoot) * (a * limit * 0.55f) / (limit + 0.55f * a);
    }

    /** Advances by {@code dt} seconds; returns true while anything still moves. */
    boolean step(float dt) {
        dt = Math.max(0f, Math.min(dt, 0.05f));
        if (lifted) held += dt;
        if (dragging && dt > 0f) {
            float inst = (target - lastTarget) / dt;
            lastTarget = target;
            // Fast rise when moving, smooth decay when finger pauses so resting releases don't project.
            float alpha = 1f - (float) Math.exp(-dt * 26f);
            dragVel += (inst - dragVel) * alpha;
            if (Math.abs(dragVel) < 0.02f) dragVel = 0f;
        }
        float range = Math.max(1, count - 1);
        // Drop once the bubble is close to where it is going and calm enough, holding briefly on same-tab taps.
        if (releasing && lifted && !dragging) {
            if (Math.abs(value - target) < range * 0.032f && Math.abs(valueV) < range * 1.4f && held >= HOLD) {
                lifted = false;
                releasing = false;
            }
        }
        boolean moving = false;
        float before = value;
        // Tight 1:1 tracking while dragging; silky expressive glide on tap / release.
        moving |= spring(0, target, dragging ? 860f : 460f, dragging ? 0.96f : 0.88f, dt, 0.001f);
        float raw = dt > 0 ? (value - before) / dt / range : 0f;
        moving |= spring(1, dragging || lifted && Math.abs(value - target) > 0.001f ? raw : 0f, 280f, 0.74f, dt, 0.01f);
        // Press stays in lockstep with scaleX/scaleY so the lens refraction dissolves with the landing.
        moving |= spring(2, lifted ? 1f : 0f, lifted ? 560f : 340f, 0.95f, dt, 0.003f);
        moving |= spring(3, lifted ? LIFT : 1f, 340f, 0.68f, dt, 0.004f);
        moving |= spring(4, lifted ? LIFT : 1f, 380f, 0.76f, dt, 0.004f);
        float fraction = Math.max(-1f, Math.min(1f, drift / width));
        float pull = maxPanel * Math.signum(fraction) * easeOut(Math.abs(fraction));
        moving |= dragging ? spring(5, pull, 1800f, 1f, dt, 0.05f) : spring(5, 0f, 340f, 0.78f, dt, 0.05f);
        if (Math.abs(panel) > maxPanel) { panel = Math.signum(panel) * maxPanel; panelV *= 0.25f; }
        moving |= spring(6, dragging || lifted ? 1f : 0f, dragging || lifted ? 420f : 260f, 0.92f, dt, 0.004f);
        moving |= spring(7, visible ? 1f : 0f, 460f, 0.95f, dt, 0.002f);
        float leanGoal = dragging ? rubberband(rawOver, 0.085f) : 0f;
        moving |= spring(8, leanGoal, dragging ? 900f : 380f, dragging ? 1f : 0.80f, dt, 0.001f);
        springing = moving;
        return moving || lifted || dragging;
    }

    /** Area-preserving liquid stretch from speed, any direction. */
    float stretchX() {
        float s = Math.min(STRETCH, Math.abs(velocity) / 9f);
        return scaleX / (1f - s * 0.78f);
    }

    float stretchY() {
        float s = Math.min(STRETCH, Math.abs(velocity) / 9f);
        return scaleY * (1f - s * 0.30f);
    }

    /** Ease-out (Compose EaseOut, cubic-bezier(0, 0, 0.58, 1)) approximated by its curve. */
    private static float easeOut(float t) {
        // Solve x(s) = t for the bezier parameter, then return y(s).
        float s = t;
        for (int i = 0; i < 6; i++) {
            float x = bezier(s, 0f, 0.58f) - t, dx = derivative(s, 0f, 0.58f);
            if (Math.abs(dx) < 1e-5f) break;
            s = Math.max(0f, Math.min(1f, s - x / dx));
        }
        return bezier(s, 0f, 1f);
    }

    private static float bezier(float s, float p1, float p2) {
        float u = 1f - s;
        return 3f * u * u * s * p1 + 3f * u * s * s * p2 + s * s * s;
    }

    private static float derivative(float s, float p1, float p2) {
        float u = 1f - s;
        return 3f * u * u * p1 + 6f * u * s * (p2 - p1) + 3f * s * s * (1f - p2);
    }

    /** Damped spring of {@code which} toward {@code goal}: stiffness k, damping ratio zeta. */
    private boolean spring(int which, float goal, float k, float zeta, float dt, float rest) {
        float x = get(which), v = getV(which);
        float c = 2f * zeta * (float) Math.sqrt(k);
        for (float left = dt; left > 0f; left -= H) {
            float h = Math.min(left, H);
            v += (-k * (x - goal) - c * v) * h;
            x += v * h;
        }
        if (Math.abs(x - goal) < rest && Math.abs(v) < rest * 10f) { set(which, goal, 0f); return false; }
        set(which, x, v);
        return true;
    }

    private float get(int which) {
        switch (which) {
            case 0: return value;
            case 1: return velocity;
            case 2: return press;
            case 3: return scaleX;
            case 4: return scaleY;
            case 5: return panel;
            case 6: return glow;
            case 7: return shown;
            default: return lean;
        }
    }

    private float getV(int which) {
        switch (which) {
            case 0: return valueV;
            case 1: return velocityV;
            case 2: return pressV;
            case 3: return scaleXV;
            case 4: return scaleYV;
            case 5: return panelV;
            case 6: return glowV;
            case 7: return shownV;
            default: return leanV;
        }
    }

    private void set(int which, float x, float v) {
        switch (which) {
            case 0: value = x; valueV = v; break;
            case 1: velocity = x; velocityV = v; break;
            case 2: press = x; pressV = v; break;
            case 3: scaleX = x; scaleXV = v; break;
            case 4: scaleY = x; scaleYV = v; break;
            case 5: panel = x; panelV = v; break;
            case 6: glow = x; glowV = v; break;
            case 7: shown = x; shownV = v; break;
            default: lean = x; leanV = v; break;
        }
    }
}
