# Brightness Memory

Dim the screen in bed, then brighten it at your desk: auto-brightness can remember both edits. Each band holds one edit. Across bands, the newest edit replaces older points that are nearly at the same lux or would make brightness fall as lux rises.

## How it works

The policy edits the default internal display's lux-to-nits curve in default auto-brightness mode. Android still selects ambient lux and applies display limits. Reduce Bright Colors, custom curves, and simple mappers use the native path.

## Integration

Works with or without [DualAmbientLight](https://github.com/Content-Creation-Club/dual-ambient-light).

Provided patches:

- [AOSP 17](patches/frameworks-base-a17.patch)
- [LineageOS 24.0](patches/frameworks-base-lineage-24.patch)

1. Add this repository to the Android source tree and apply the patch matching your `frameworks/base`.
2. Add the library and device profile:

   ```makefile
   PRODUCT_PACKAGES += brightness-memory
   PRODUCT_SYSTEM_SERVER_JARS_EXTRA += system_ext:brightness-memory
   PRODUCT_COPY_FILES += \
       $(LOCAL_PATH)/configs/brightness_memory.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/displayconfig/brightness_memory.xml
   ```

3. Set the framework resource in your device overlay:

   ```xml
   <string name="config_brightnessCurvePolicy" translatable="false">me.sandai.display.memory.BrightnessMemoryPolicy</string>
   ```

## Profile

Start with the [minimal XML](examples/brightness_memory_minimal.xml). The loader uses `brightness_memory_<uniqueDisplayId>.xml` in `/product/etc/displayconfig/` if present; otherwise it uses `brightness_memory.xml`. A missing or invalid selected file leaves native auto-brightness active.

- Default lux bands split at 30 and 300 lux. Use `<edit>` to change the bands or taper width.
- By default, the next accepted lux triggers a wake check after 30 minutes out of interactive display state, or after 6 minutes if lux differs from the previous closing reading by more than 20. Use `<wake>` to change them.
- The optional `<envelope>` clamps saved edits on qualifying wakes at each edit's own lux. See the [dash](examples/brightness_memory_dash.xml) and [dada](examples/brightness_memory_dada.xml) examples. Panel limits still apply.

Edits stay in RAM. Other auto-brightness modes suspend them; controller replacement, a curve configuration change, or a model reset can clear them.

## Diagnostics

Run `adb shell dumpsys display` and look for `BrightnessMemory:`, `activePins`, `suspendedPins`, and `lastWake`. If the block is missing, check the device overlay and look for `Unable to load brightness curve policy` in logcat.

## License

[Apache-2.0](LICENSE)
