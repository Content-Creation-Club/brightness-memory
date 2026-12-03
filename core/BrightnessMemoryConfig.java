/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.display.memory;

import java.util.Arrays;

/** Immutable calibration for one display. All luminance values are physical nits. */
final class BrightnessMemoryConfig {
    final long shortOffMs, longOffMs;
    final float wakeLuxDelta, panelMin, panelMax;
    final int taperKnots;
    private final float[] bands, lux, min, max;

    BrightnessMemoryConfig(float[] bands, int taperKnots, long shortOffMs, long longOffMs,
            float wakeLuxDelta, float panelMin, float panelMax, float[] lux, float[] min,
            float[] max) {
        this.bands = bands.clone();
        this.lux = lux.clone();
        this.min = min.clone();
        this.max = max.clone();
        this.taperKnots = taperKnots;
        this.shortOffMs = shortOffMs;
        this.longOffMs = longOffMs;
        this.wakeLuxDelta = wakeLuxDelta;
        this.panelMin = panelMin;
        this.panelMax = panelMax;
        if (!nonnegative(panelMin) || !Float.isFinite(panelMax) || panelMax <= panelMin
                || shortOffMs < 0 || longOffMs < shortOffMs || !nonnegative(wakeLuxDelta)
                || taperKnots < 1) throw new IllegalArgumentException("Invalid panel or edit rules");
        for (int i = 0; i < bands.length; i++) {
            if (!Float.isFinite(bands[i]) || bands[i] <= (i == 0 ? 0f : bands[i - 1])) {
                throw new IllegalArgumentException("Band boundaries must increase from zero");
            }
        }
        if (lux.length != max.length || min.length != lux.length || lux.length == 1) {
            throw new IllegalArgumentException("Expected matching wake envelope knots");
        }
        for (int i = 0; i < lux.length; i++) {
            if (!nonnegative(lux[i]) || !nonnegative(min[i]) || !nonnegative(max[i])
                    || min[i] > max[i] || (i > 0 && (lux[i] <= lux[i - 1]
                    || min[i] < min[i - 1] || max[i] < max[i - 1]))) {
                throw new IllegalArgumentException("Invalid wake envelope at knot " + i);
            }
        }
    }

    static boolean nonnegative(float x) { return Float.isFinite(x) && x >= 0; }

    int band(float x) {
        int i = Arrays.binarySearch(bands, x);
        return i >= 0 ? i + 1 : ~i;
    }

    int bandCount() { return bands.length + 1; }

    float wakeNits(float x, float value) {
        if (lux.length > 0) {
            value = Math.max(interpolate(x, lux, min), Math.min(interpolate(x, lux, max), value));
        }
        return Math.max(panelMin, Math.min(panelMax, value));
    }

    static float interpolate(float x, float[] axis, float[] values) {
        int i = Arrays.binarySearch(axis, x);
        if (i >= 0) return values[i];
        i = ~i;
        if (i == 0) return values[0];
        if (i == axis.length) return values[i - 1];
        double t = ((double) x - axis[i - 1]) / ((double) axis[i] - axis[i - 1]);
        return (float) (values[i - 1] + t * ((double) values[i] - values[i - 1]));
    }

    @Override public String toString() {
        return "bands=" + Arrays.toString(bands) + ", taperKnots=" + taperKnots + ", shortOffMs="
                + shortOffMs + ", longOffMs=" + longOffMs + ", wakeLuxDelta=" + wakeLuxDelta
                + ", panelNits=[" + panelMin + ", " + panelMax + "], envelopeKnots=" + lux.length;
    }
}
