/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.display.memory;

import com.android.server.display.BrightnessCurvePolicy;

import java.io.PrintWriter;
import java.nio.file.Path;

/** Display-handler adapter. The host owns the calibrated baseline and the output spline. */
public final class BrightnessMemoryPolicy implements BrightnessCurvePolicy {
    private final BrightnessCurveMemory memory;

    public BrightnessMemoryPolicy(Environment env) {
        memory = new BrightnessCurveMemory(BrightnessMemoryConfigLoader.load(
                Path.of("/product/etc/displayconfig"), env.uniqueDisplayId(), env.minNits(),
                env.maxNits()));
    }

    @Override public void commit(float lux, float preWhiteBalanceNits) {
        memory.commit(lux, preWhiteBalanceNits);
    }
    @Override public Curve fit(float[] lux, float[] baselineNits) {
        var curve = memory.fit(lux, baselineNits);
        return curve == null ? null : new Curve(curve.lux(), curve.nits());
    }
    @Override public void setInteractive(boolean interactive, long elapsedRealtimeMs) {
        memory.setInteractive(interactive, elapsedRealtimeMs);
    }
    @Override public boolean onAcceptedLux(float lux) { return memory.acceptLux(lux); }
    @Override public void setSuspended(boolean suspended) {
        if (suspended) memory.suspend(); else memory.resume();
    }
    @Override public void clear() { memory.clear(); }
    @Override public void dump(PrintWriter pw) { memory.dump(pw); }
}
