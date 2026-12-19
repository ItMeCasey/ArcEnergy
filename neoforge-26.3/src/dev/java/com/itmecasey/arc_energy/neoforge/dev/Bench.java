package com.itmecasey.arc_energy.neoforge.dev;

import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.client.PylonArcs;
import com.itmecasey.arc_energy.client.StructureArcs;
import com.itmecasey.arc_energy.neoforge.NeoForgeSections;
import com.itmecasey.arceffects.client.EffectManager;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Development-only unthrottled A/B frame-rate and JFR benchmark harness.
 * Activated with {@code ARC_ENERGY_TOUR=bench}.
 */
final class Bench {
    private static final List<Long> TIMES = new ArrayList<>(4096);
    private static long since;
    private static long lastFrame;
    private static int buildsStart;
    private static boolean collecting;
    private static Recording recording;

    private Bench() {
    }

    static void append(int g, BiConsumer<Integer, Runnable> then, Consumer<String> camera) {
        // core-bypass: dev-only benchmark frame timer uses NeoForge RenderFrameEvent.Post
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, event -> {
            if (!collecting) {
                return;
            }
            long now = System.nanoTime();
            if (lastFrame != 0) {
                TIMES.add(now - lastFrame);
            }
            lastFrame = now;
        });

        then.accept(10, () -> {
            Minecraft mc = Minecraft.getInstance();
            var options = mc.options;
            options.framerateLimit().set(260);
            options.enableVsync().set(false);
            options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            if (mc.player != null) {
                mc.player.getAbilities().flying = true;
                mc.player.onUpdateAbilities();
            }
            System.out.println("ARC-ENERGY-BENCH setup maxFps=" + options.framerateLimit().get()
                    + " vsync=" + options.enableVsync().get()
                    + " inactivity=" + options.inactivityFpsLimit().get()
                    + " activeFx=" + activeCount());
        });

        String away = "5.5 " + (g + 4) + " -8 180 0";
        String reactor = "5.5 " + (g + 4.5) + " -10.5 0 4";
        String cap = "20.5 " + (g + 3.5) + " -7.5 0 4";

        phase(then, camera, "warmup", reactor, () -> setFx(true, true, 0x7, true, 0f, false), null, false);
        phase(then, camera, "01_away_all_off", away, () -> setFx(false, false, 0, false, 0f, true), null, false);
        phase(then, camera, "02_reactor_all_off", reactor, () -> setFx(false, false, 0, false, 0f, true), "bench_no_fx.jfr", false);
        phase(then, camera, "03_reactor_pylons_only", reactor, () -> setFx(false, false, 0, true, 0f, false), null, false);
        phase(then, camera, "04_reactor_fx_only", reactor, () -> setFx(true, false, 0, false, 0f, false), null, false);
        phase(then, camera, "05_cap_all_off", cap, () -> setFx(false, false, 0, false, 0f, true), null, false);
        phase(then, camera, "06_cap_motes_only", cap, () -> setFx(false, true, 0x1, false, 0f, false), null, false);
        phase(then, camera, "07_cap_plasma_only", cap, () -> setFx(false, true, 0x2, false, 0f, false), null, false);
        phase(then, camera, "08_cap_all_fx_l0", cap, () -> setFx(true, true, 0x7, true, 0f, false), "bench_all_fx.jfr", true);
        phase(then, camera, "09_cap_all_fx_lit", cap, () -> setFx(true, true, 0x7, true, -1f, false), null, false);
        phase(then, camera, "10_away_all_fx_l0", away, () -> setFx(true, true, 0x7, true, 0f, false), null, false);
        phase(then, camera, "11_reactor_off_no_hud", reactor, () -> {
            setFx(false, false, 0, false, 0f, true);
            Minecraft mc = Minecraft.getInstance();
            if (!mc.gui.hud.isHidden()) {
                mc.gui.hud.toggle();
            }
        }, null, false);
        phase(then, camera, "12_cap_reduced_fx", cap, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) {
                mc.gui.hud.toggle();
            }
            Config.reducedEffectsOverride = true;
            setFx(true, true, 0x7, true, -1f, true);
        }, null, false);

        then.accept(5, () -> {
            Config.reducedEffectsOverride = null;
            System.out.println("ARC-ENERGY-BENCH done");
            Minecraft.getInstance().stop();
        });
    }

    private static void setFx(boolean reactor, boolean cap, int capMask, boolean pylons, float light, boolean clear) {
        StructureArcs.enableReactor = reactor;
        StructureArcs.enableCapacitor = cap;
        StructureArcs.capMask = capMask;
        StructureArcs.testLight = light;
        PylonArcs.enabled = pylons;
        if (clear) {
            StructureArcs.clearAll();
            PylonArcs.clearAll();
            EffectManager.clear();
        } else {
            if (!reactor && !cap) {
                StructureArcs.clearAll();
            }
            if (!pylons) {
                PylonArcs.clearAll();
            }
        }
    }

    private static void phase(BiConsumer<Integer, Runnable> then, Consumer<String> camera,
            String name, String view, Runnable configure, String jfrFile, boolean dumpEffects) {
        then.accept(5, () -> {
            configure.run();
            camera.accept(view);
        });
        then.accept(40, () -> {
            if (dumpEffects) {
                dumpActiveEffects();
            }
            if (jfrFile != null) {
                try {
                    recording = new Recording(Configuration.getConfiguration("profile"));
                    recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(1));
                    recording.enable("jdk.ObjectAllocationInNewTLAB");
                    recording.enable("jdk.ObjectAllocationOutsideTLAB");
                    recording.start();
                } catch (Exception e) {
                    System.out.println("ARC-ENERGY-BENCH jfr start failed for " + jfrFile + ": " + e);
                    recording = null;
                }
            }
            TIMES.clear();
            buildsStart = NeoForgeSections.sectionBuilds.get();
            since = System.nanoTime();
            lastFrame = 0;
            collecting = true;
        });
        then.accept(140, () -> {
            collecting = false;
            double seconds = Math.max(1e-6, (System.nanoTime() - since) / 1e9);
            int builds = NeoForgeSections.sectionBuilds.get() - buildsStart;
            List<Long> sorted = new ArrayList<>(TIMES);
            Collections.sort(sorted);
            int n = sorted.size();
            double fps = n / seconds;
            double median = n == 0 ? 0 : sorted.get(n / 2) / 1e6;
            double p99 = n == 0 ? 0 : sorted.get(Math.min(n - 1, n * 99 / 100)) / 1e6;
            String throttle = String.valueOf(Minecraft.getInstance().getFramerateLimitTracker().getThrottleReason());
            System.out.printf("ARC-ENERGY-BENCH %-22s fps=%6.1f  median=%6.2fms  p99=%6.2fms  frames=%d  builds=%d  fx=%d  throttle=%s%n",
                    name, fps, median, p99, n, builds, activeCount(), throttle);
            if (jfrFile != null && recording != null) {
                try {
                    recording.stop();
                    Path out = Path.of(jfrFile).toAbsolutePath();
                    recording.dump(out);
                    System.out.println("ARC-ENERGY-BENCH jfr saved " + out);
                } catch (Exception e) {
                    System.out.println("ARC-ENERGY-BENCH jfr dump failed for " + jfrFile + ": " + e);
                } finally {
                    recording.close();
                    recording = null;
                }
            }
        });
    }

    private static int activeCount() {
        try {
            Field f = EffectManager.class.getDeclaredField("ACTIVE");
            f.setAccessible(true);
            Object v = f.get(null);
            if (v instanceof Map<?, ?> m) {
                return m.size();
            }
            if (v instanceof Collection<?> c) {
                return c.size();
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private static void dumpActiveEffects() {
        try {
            Field f = EffectManager.class.getDeclaredField("ACTIVE");
            f.setAccessible(true);
            Object v = f.get(null);
            if (v instanceof Map<?, ?> m) {
                System.out.println("ARC-ENERGY-FX active=" + m.size());
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    System.out.println("ARC-ENERGY-FX   " + e.getKey() + " -> " + describe(e.getValue()));
                }
            } else if (v instanceof Collection<?> c) {
                System.out.println("ARC-ENERGY-FX active=" + c.size());
                for (Object item : c) {
                    System.out.println("ARC-ENERGY-FX   " + describe(item));
                }
            }
        } catch (Exception e) {
            System.out.println("ARC-ENERGY-FX dump failed: " + e);
        }
    }

    private static String describe(Object active) {
        if (active == null) {
            return "null";
        }
        try {
            Field playField = active.getClass().getDeclaredField("play");
            playField.setAccessible(true);
            Object play = playField.get(active);
            Object spec = play.getClass().getMethod("spec").invoke(play);
            return String.valueOf(spec);
        } catch (Exception ignored) {
            return active.toString();
        }
    }
}
