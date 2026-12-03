/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.display.memory;

import java.io.PrintWriter;
import java.util.Arrays;

/** Session-local edit and wake state, confined to its owning display thread. */
final class BrightnessCurveMemory {
    record Pin(float lux, float nits, long order) {}
    private final BrightnessMemoryConfig config;
    private final Pin[] pins;
    private long order;
    private boolean suspended, interactive;
    private long offAt = -1, wakeAfter = -1;
    private float lastLux = Float.NaN, closeLux = Float.NaN;
    private String lastWake = "none";

    BrightnessCurveMemory(BrightnessMemoryConfig config) {
        this.config = config;
        pins = new Pin[config.bandCount()];
    }

    void commit(float lux, float nits) {
        if (suspended || !BrightnessMemoryConfig.nonnegative(lux)
                || !BrightnessMemoryConfig.nonnegative(nits)) {
            throw new IllegalArgumentException("Invalid user edit");
        }
        for (int i = 0; i < pins.length; i++) {
            Pin p = pins[i];
            if (p != null && (CurveSolver.near(lux, p.lux())
                    || (p.lux() < lux ? p.nits() > nits : p.nits() < nits))) pins[i] = null;
        }
        pins[config.band(lux)] = new Pin(lux, nits, ++order);
    }

    CurveSolver.Curve fit(float[] lux, float[] nits) {
        return hasActivePins() ? CurveSolver.fit(config, pins, lux, nits) : null;
    }

    void setInteractive(boolean value, long elapsedMs) {
        if (interactive == value) return;
        interactive = value;
        if (value) {
            wakeAfter = offAt < 0 ? -1 : elapsedMs - offAt;
            offAt = -1;
        } else {
            offAt = elapsedMs;
            closeLux = lastLux;
            lastLux = Float.NaN;
            wakeAfter = -1;
        }
    }

    /** Called only on accepted lux, never on a cached target evaluation. */
    boolean acceptLux(float lux) {
        if (!BrightnessMemoryConfig.nonnegative(lux)) return false;
        // An initial sensor estimate can arrive before the first positive display target.
        if (interactive || offAt < 0) lastLux = lux;
        if (!interactive || wakeAfter < 0) return false;
        long offMs = wakeAfter;
        wakeAfter = -1;
        if (offMs < config.longOffMs && (offMs < config.shortOffMs || !Float.isFinite(closeLux)
                || Math.abs(lux - closeLux) <= config.wakeLuxDelta)) {
            lastWake = "skipped";
            return false;
        }
        boolean changed = false;
        for (int i = 0; i < pins.length; i++) {
            Pin p = pins[i];
            if (p == null) continue;
            float bounded = config.wakeNits(p.lux(), p.nits());
            if (bounded != p.nits()) {
                pins[i] = new Pin(p.lux(), bounded, p.order());
                changed = true;
            }
        }
        lastWake = changed ? "clamped" : "in range";
        return changed && !suspended;
    }

    void suspend() { suspended = true; }
    void resume() { suspended = false; }
    void clear() {
        Arrays.fill(pins, null);
        order = 0;
        offAt = wakeAfter = -1;
        lastLux = closeLux = Float.NaN;
        lastWake = "none";
    }
    boolean hasActivePins() {
        if (!suspended) for (Pin p : pins) if (p != null) return true;
        return false;
    }
    void dump(PrintWriter pw) {
        pw.println("BrightnessMemory: " + config);
        String list = Arrays.toString(pins);
        pw.println("  activePins=" + (suspended ? "[]" : list));
        pw.println("  suspendedPins=" + (suspended ? list : "[]"));
        pw.println("  interactive=" + interactive + ", offAtMs=" + offAt + ", closeLux="
                + closeLux + ", pendingWakeAfterMs=" + wakeAfter + ", lastWake=" + lastWake);
    }
}
