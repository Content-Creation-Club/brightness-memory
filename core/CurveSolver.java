/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.display.memory;

import static me.sandai.display.memory.BrightnessMemoryConfig.interpolate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.TreeSet;

/** Fits one grid in increasing lux order, with hard pins and compactly supported offsets. */
final class CurveSolver {
    record Curve(float[] lux, float[] nits) {}
    private record Edit(float lux, float nits, double offset, float left, float right) {}

    static boolean near(float a, float b) {
        return Math.abs(a - b) <= Math.max(0.001f, 4 * Math.ulp(Math.max(a, b)));
    }

    static Curve fit(BrightnessMemoryConfig config, BrightnessCurveMemory.Pin[] pins,
            float[] lux, float[] nits) {
        if (lux.length < 2 || lux.length != nits.length) {
            throw new IllegalArgumentException("Expected a physical baseline");
        }
        var grid = new TreeSet<Float>();
        for (int i = 0; i < lux.length; i++) {
            if (!BrightnessMemoryConfig.nonnegative(lux[i])
                    || !BrightnessMemoryConfig.nonnegative(nits[i])
                    || (i > 0 && (lux[i] <= lux[i - 1] || nits[i] < nits[i - 1]))) {
                throw new IllegalArgumentException("Invalid baseline at knot " + i);
            }
            if (grid.isEmpty() || !near(grid.last(), lux[i])) grid.add(lux[i]);
        }
        var edits = new ArrayList<Edit>();
        for (var pin : pins) {
            if (pin == null) continue;
            float x = pin.lux();
            // Band endpoints classify edits; they never introduce duplicate spline samples.
            Float lo = grid.floor(x), hi = grid.ceiling(x);
            if (lo != null && near(lo, x)) grid.remove(lo);
            if (hi != null && near(hi, x)) grid.remove(hi);
            grid.add(x);
            int pos = Arrays.binarySearch(lux, x);
            int first = pos >= 0 ? pos : ~pos;
            int last = pos >= 0 ? pos : ~pos - 1;
            float left = lux[Math.max(0, first - config.taperKnots)];
            float right = lux[last + Math.min(config.taperKnots, lux.length - 1 - last)];
            edits.add(new Edit(x, pin.nits(), (double) pin.nits() - interpolate(x, lux, nits),
                    left, right));
        }
        // A sub-millilux baseline can coalesce to a single constant sample.
        if (grid.size() == 1) grid.add(grid.first() + 1f);

        float[] xs = new float[grid.size()], ys = new float[grid.size()];
        int i = 0, next = 0;
        for (float x : grid) {
            Edit a = next == 0 ? null : edits.get(next - 1);
            Edit b = next == edits.size() ? null : edits.get(next);
            xs[i] = x;
            if (b != null && x == b.lux) {
                ys[i] = b.nits;
                next++;
            } else {
                double y = interpolate(x, lux, nits);
                if (a != null) y += a.offset * taper(x, a.lux,
                        b == null ? a.right : Math.min(b.lux, a.right));
                if (b != null) y += b.offset * taper(x, b.lux,
                        a == null ? b.left : Math.max(a.lux, b.left));
                // The previous sample is a floor; the next fixed pin is a ceiling.
                ys[i] = (float) Math.max(i == 0 ? 0f : ys[i - 1],
                        Math.min(b == null ? Float.MAX_VALUE : b.nits, y));
            }
            i++;
        }
        return new Curve(xs, ys);
    }

    private static double taper(float x, float pin, float end) {
        if (end == pin) return 0;
        double t = Math.max(0, Math.min(1, ((double) x - end) / ((double) pin - end)));
        return t * t * (3 - 2 * t);
    }
}
