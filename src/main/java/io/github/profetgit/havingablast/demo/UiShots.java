package io.github.profetgit.havingablast.demo;

import io.github.profetgit.havingablast.Config;
import io.github.profetgit.havingablast.client.Compat;
import io.github.profetgit.havingablast.client.PvScene;
import io.github.profetgit.havingablast.client.config.BlastSettings;
import io.github.profetgit.profetsettings.Preview;
import io.github.profetgit.profetsettings.ProfetSettingsScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * Demo scene "ui": the settings screen with every preview frozen at fixed moments, each row hovered, saved to
 * <out>/ui/<case>-<ms>.png. -Dhavingablast.demo.ui=a,b runs only those cases; -Dhavingablast.demo.dense=a,b films
 * them at 60 frames a second. Run at 1920x1080 (GUI scale 2). With -Dhavingablast.demo.title it plays on the title
 * screen, before any world (where a mod list's config button opens the settings).
 */
final class UiShots {
    private record Shot(String name, String key, String kind, Runnable config, boolean dense) {
    }

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static int shot, step, wait;
    private static float time, period;
    static boolean done;

    private UiShots() {
    }

    private static List<String> only(String property) {
        String s = System.getProperty(property, "");
        return s.isEmpty() ? List.of() : Arrays.asList(s.split(","));
    }

    private static void add(String name, String key, String kind, Runnable config) {
        List<String> some = only("havingablast.demo.ui"), dense = only("havingablast.demo.dense");
        if (dense.contains(name)) SHOTS.add(new Shot(name, key, kind, config, true));
        else if (dense.isEmpty() && (some.isEmpty() || some.contains(name))) SHOTS.add(new Shot(name, key, kind, config, false));
    }

    private static Config k() {
        return Config.get();
    }

    private static void plan() {
        add("style-halo", "style", "style", () -> { });
        add("style-classic", "style", "style", () -> k().style = "classic");
        add("style-vanilla", "style", "style", () -> k().style = "vanilla");
        add("visuals", "visuals", "visuals", () -> { });
        add("visuals-off", "visuals", "visuals", () -> k().visuals = false);
        add("intensity", "intensity", "intensity", () -> { });
        add("intensity-50", "intensity", "intensity", () -> k().intensity = 50);
        add("intensity-150", "intensity", "intensity", () -> k().intensity = 150);
        add("pops", "pops", "pops", () -> { });
        add("pops-off", "pops", "pops", () -> k().pops = false);
        add("debris", "maxDebris", "debris", () -> { });
        add("debris-100", "maxDebris", "debris", () -> k().maxDebris = 100);
        add("debris-4000", "maxDebris", "debris", () -> k().maxDebris = 4000);
        add("animation", "repairAnimation", "animation", () -> k().tntRepair = true);
        add("animation-off", "repairAnimation", "animation", () -> {
            k().tntRepair = true;
            k().repairAnimation = false;
        });
        String[] kinds = {"creeper", "tnt", "bed", "anchor", "crystal", "fireball", "wither", "other"};
        for (String n : kinds) {
            String kind = "repair." + (n.equals("wither") ? "skull" : n);
            add(n, n + "Repair", kind, () -> repair(n));
            add(n + "-off", n + "Repair", kind, () -> { });
        }
        add("delay", "repairDelaySeconds", "delay", () -> k().tntRepair = true);
        add("delay-1s", "repairDelaySeconds", "delay", () -> {
            k().tntRepair = true;
            k().repairDelaySeconds = 1;
        });
        add("delay-300s", "repairDelaySeconds", "delay", () -> {
            k().tntRepair = true;
            k().repairDelaySeconds = 300;
        });
        add("speed", "repairSpeed", "speed", () -> k().tntRepair = true);
        add("speed-25", "repairSpeed", "speed", () -> {
            k().tntRepair = true;
            k().repairSpeed = 25;
        });
        add("speed-400", "repairSpeed", "speed", () -> {
            k().tntRepair = true;
            k().repairSpeed = 400;
        });
        add("delay-off", "repairDelaySeconds", "delay", () -> { });
        add("speed-off", "repairSpeed", "speed", () -> { });
    }

    private static void repair(String kind) {
        switch (kind) {
            case "creeper" -> k().creeperRepair = true;
            case "tnt" -> k().tntRepair = true;
            case "bed" -> k().bedRepair = true;
            case "anchor" -> k().anchorRepair = true;
            case "crystal" -> k().crystalRepair = true;
            case "fireball" -> k().fireballRepair = true;
            case "other" -> k().otherRepair = true;
            default -> k().witherRepair = true;
        }
    }

    private static void reset() {
        Config d = new Config(), c = k();
        c.visuals = d.visuals;
        c.style = d.style;
        c.intensity = d.intensity;
        c.maxDebris = d.maxDebris;
        c.pops = d.pops;
        c.repairAnimation = d.repairAnimation;
        c.creeperRepair = c.tntRepair = c.bedRepair = c.anchorRepair = c.crystalRepair = c.fireballRepair = c.witherRepair = c.otherRepair = false;
        c.repairDelaySeconds = d.repairDelaySeconds;
        c.repairSpeed = d.repairSpeed;
    }

    /** Once per rendered frame while the scene "ui" runs. */
    static void frame(Minecraft mc) {
        if (done) return;
        if (SHOTS.isEmpty()) {
            plan();
            mc.options.guiScale().set(2);
            //? if >=26.1 {
            mc.resizeGui();
            //?} else {
            /*mc.resizeDisplay();
            *///?}
        }
        // each capture holds a full frame in memory until it is written: don't run ahead of the writers
        if (Director.pending.get() > 8 || wait-- > 0) return;
        if (shot >= SHOTS.size()) {
            Preview.debugTime = -1;
            reset();
            mc.gui.setScreen(null);
            done = true;
            return;
        }
        Shot s = SHOTS.get(shot);
        switch (step) {
            case 0 -> {
                reset();
                s.config().run();
                Preview.debugTime = 0;
                mc.gui.setScreen(BlastSettings.screen(null));
                wait = 20;
                step = 1;
            }
            case 1 -> {
                ((ProfetSettingsScreen) mc.gui.screen()).debugRevealRow(s.key());
                wait = 30;
                step = 2;
            }
            case 2 -> {
                ProfetSettingsScreen hub = (ProfetSettingsScreen) mc.gui.screen();
                // a switch has one centre; a slider's point is a fraction along it
                boolean slider = s.key().equals("intensity") || s.key().equals("maxDebris") || s.key().startsWith("repairDelay") || s.key().equals("repairSpeed");
                int[] p = hub.debugPoint(s.key(), slider ? 0.5f : -1f);
                hub.debugHover(p[0], p[1]);
                wait = 40;
                step = 3;
            }
            case 3 -> {
                ProfetSettingsScreen hub = (ProfetSettingsScreen) mc.gui.screen();
                boolean right = s.kind().equals(hub.debugPreviewKind());
                period = PvScene.lastPeriod;
                Director.check("shows_" + s.name(), right, "preview " + hub.debugPreviewKind() + ", loop " + Math.round(period) + " ms");
                time = 0;
                Preview.debugTime = 0;
                wait = 2;
                step = right ? 4 : 5;
            }
            case 4 -> {
                save(mc, String.format("%s-%05d.png", s.name(), Math.round(time)));
                time += s.dense() ? 1000 / 60f : 150;
                if (time >= period) step = 5;
                else {
                    Preview.debugTime = time;
                    wait = s.dense() ? 1 : 2;
                }
            }
            default -> {
                shot++;
                step = 0;
            }
        }
    }

    private static void save(Minecraft mc, String name) {
        Path out = Director.OUT.resolve("ui").resolve(name);
        Director.pending.incrementAndGet();
        Compat.screenshot(mc.gameRenderer.mainRenderTarget(), img -> Director.WRITER.execute(() -> {
            try (img) {
                Files.createDirectories(out.getParent());
                img.writeToFile(out);
            } catch (Exception e) {
                System.out.println("[habdemo] write failed " + out + ": " + e);
            } finally {
                Director.pending.decrementAndGet();
            }
        }));
    }
}
