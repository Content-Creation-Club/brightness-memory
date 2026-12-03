# Brightness Memory

Dim the screen in bed, then brighten it at your desk: automatic brightness remembers both edits if the brighter room still calls for at least as many nits. Each edit replaces the previous one in its lux band. If it conflicts with another band, the newest edit wins.

The optional `brightness-memory` system-server JAR edits the default internal display's physical lux→nits curve. Offsets taper back to the calibrated baseline; the host still chooses the accepted lux, applies white balance, enforces brightness limits, and animates the display. The slider and global auto-brightness adjustment keep their existing meaning.

## Integration

1. Include this repository in the Android source tree. From `frameworks/base`, apply the matching [Android 17 / AOSPA](patches/frameworks-base-a17.patch) or [LineageOS 24.0](patches/frameworks-base-lineage-24.patch) patch with `git apply`. The curve policy can be used with or without DualAmbientLight.
2. Install the library and one profile from your device makefile:

   ```makefile
   PRODUCT_PACKAGES += brightness-memory
   PRODUCT_SYSTEM_SERVER_JARS_EXTRA += system_ext:brightness-memory
   PRODUCT_COPY_FILES += \
       $(LOCAL_PATH)/configs/brightness_memory.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/displayconfig/brightness_memory.xml
   ```

3. Set the framework resource in the device overlay:

   ```xml
   <string name="config_brightnessCurvePolicy" translatable="false">me.sandai.display.memory.BrightnessMemoryPolicy</string>
   ```

The loader prefers `/product/etc/displayconfig/brightness_memory_<uniqueDisplayId>.xml` and uses `brightness_memory.xml` in the same directory if the panel file is absent. A missing or invalid profile leaves native auto-brightness in control. Simple mappers, other displays, caller-supplied non-default configurations, and Reduce Bright Colors use the native path.

## Profile

Start with the [minimal profile](examples/brightness_memory_minimal.xml). The root is `<brightnessMemory version="1">`; each child below is optional and may appear once.

| Element | Attributes and defaults |
|---|---|
| `edit` | `boundariesLux="30, 300"` defines [0,30), [30,300), and [300,∞). List strictly increasing positive lux values. `taperKnots="4"` sets how many baseline knot intervals the local nits offset spans on each side; minimum 1. |
| `wake` | `longOffMs="1800000"`, `shortOffMs="360000"`, `wakeLuxDelta="20"`. Reconcile after a long absence, or after a short absence if the first fresh accepted lux differs from the screen-close lux by **more than** the delta. Without a close reading only the long threshold applies. |
| `envelope` | `lux` and `maxNits` are required; `minNits` defaults to the panel floor. Arrays are comma-separated with at least two matching entries. Lux strictly increases; each nits limit is nonnegative and nondecreasing, with minimum ≤ maximum. Limits interpolate linearly and hold their endpoint values. Without an envelope only panel bounds apply. |

A qualifying wake clamps each retained edit **at the lux where it was made**. The [dash](examples/brightness_memory_dash.xml) profile uses the stock normal wake limits. The [dada](examples/brightness_memory_dada.xml) profile samples its logical upper reference **after** auto-mode conversion to physical nits. Neither profile changes the host baseline or HBM threshold.

Edits live in RAM. Other auto-brightness modes park the default curve; switching Android users, replacing the panel, preset or base curve, resetting the short-term model, or stopping the controller clears it. Inspect active and suspended pins and the last wake outcome in the `BrightnessMemory` block of `dumpsys display`.

[Apache-2.0](LICENSE)
