package io.github.profetgit.havingablast.client;

import io.github.profetgit.havingablast.Config;
import io.github.profetgit.profetsettings.ModDef;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The preview scenes of the settings screen. Each is one loop: something sets off a blast among a few blocks, the mod
 * (or Minecraft, with the option off) plays it, and the repair puts it back where the setting says so. A loop that
 * ends as it started runs on; otherwise it fades over the seam.
 */
public final class PvScene extends PvStage {
    private enum Source { TNT, CREEPER, BED, ANCHOR, CRYSTAL, FIREBALL, SKULL, NONE }

    private enum Show { STYLE, VISUALS, INTENSITY, POPS, DEBRIS, ANIMATION, DELAY, SPEED, KIND }

    private static final float SEAM = 220;
    private final Show show;
    private final Source source;
    /** The "Other explosions" row: a TNT stands in for the blast, the other switch decides the repair. */
    private boolean other;
    private int built = Integer.MIN_VALUE;
    private PvBlast blast;
    /** ms: the bang; the loop's end. Ticks after the bang: the repair's start. */
    private float bang, end, repairFrom;
    private boolean repairing;

    private PvScene(Show show, Source source) {
        this.show = show;
        this.source = source;
    }

    /** The scene kinds the settings rows name, see BlastSettings. */
    public static void register(ModDef m) {
        m.scene("style", d -> new PvScene(Show.STYLE, Source.TNT))
            .scene("visuals", d -> new PvScene(Show.VISUALS, Source.TNT))
            .scene("intensity", d -> new PvScene(Show.INTENSITY, Source.CREEPER))
            .scene("pops", d -> new PvScene(Show.POPS, Source.NONE))
            .scene("debris", d -> new PvScene(Show.DEBRIS, Source.TNT))
            .scene("animation", d -> new PvScene(Show.ANIMATION, Source.TNT))
            .scene("delay", d -> new PvScene(Show.DELAY, Source.TNT))
            .scene("speed", d -> new PvScene(Show.SPEED, Source.TNT));
        for (Source s : Source.values()) {
            if (s != Source.NONE) m.scene("repair." + s.name().toLowerCase(java.util.Locale.ROOT), d -> new PvScene(Show.KIND, s));
        }
        m.scene("repair.other", d -> {
            PvScene p = new PvScene(Show.KIND, Source.TNT);
            p.other = true;
            return p;
        });
    }

    private boolean kindOn() {
        Config k = Config.get();
        if (other) return k.otherRepair;
        return switch (source) {
            case TNT -> k.tntRepair;
            case CREEPER -> k.creeperRepair;
            case BED -> k.bedRepair;
            case ANCHOR -> k.anchorRepair;
            case CRYSTAL -> k.crystalRepair;
            case FIREBALL -> k.fireballRepair;
            case SKULL -> k.witherRepair;
            case NONE -> false;
        };
    }

    private static boolean anyRepair() {
        Config k = Config.get();
        return k.tntRepair || k.creeperRepair || k.bedRepair || k.anchorRepair || k.crystalRepair || k.fireballRepair || k.witherRepair || k.otherRepair;
    }

    @Override
    String note() {
        if (show == Show.KIND && !kindOn()) {
            String name = other ? "Other explosions" : source == Source.TNT ? "TNT" : source == Source.SKULL ? "Wither" : source == Source.CREEPER ? "Creeper"
                : source == Source.BED ? "Bed" : source == Source.ANCHOR ? "Anchor" : source == Source.CRYSTAL ? "Crystal" : "Fireball";
            return name + " repair is off: vanilla";
        }
        if (!BlastClient.visuals()) return "Cartoon explosions are off: vanilla";
        if (show == Show.POPS && !Config.get().pops) return "Debris pops are off";
        if (show == Show.ANIMATION && !Config.get().repairAnimation) return "Repair animation is off";
        // these show a repair either way, so the setting can be judged
        if ((show == Show.ANIMATION || show == Show.DELAY || show == Show.SPEED) && !anyRepair()) return "Needs a blast repair switched on";
        return null;
    }

    // ---- the stage's blocks ----

    private static void put(Map<BlockPos, Look> w, String name, int... xyz) {
        for (int i = 0; i < xyz.length; i += 3) w.put(new BlockPos(xyz[i], xyz[i + 1], xyz[i + 2]), Look.all(name));
    }

    /** A low corner of two materials behind and beside the middle, open to the camera. */
    private static Map<BlockPos, Look> corner(String main, String other) {
        Map<BlockPos, Look> w = new LinkedHashMap<>();
        put(w, main, -2, 0, -1, -1, 0, -1, 0, 0, -1, 1, 0, -1, -1, 1, -1, -2, 0, 0, -2, 0, 1);
        put(w, other, 2, 0, -1, 0, 1, -1, -2, 1, -1, -2, 1, 0, 1, 1, -1);
        // the outer stumps survive the blast: the crater's rim
        put(w, main, -3, 0, 0, -2, 0, -2);
        put(w, other, -3, 0, 1, 0, 0, -3);
        return w;
    }

    private Map<BlockPos, Look> blocks() {
        switch (show) {
            case STYLE: {
                Map<BlockPos, Look> w = corner("cobblestone", "dirt");
                put(w, "dirt", 1, 0, 0, -1, 0, 1);
                return w;
            }
            case VISUALS: {
                Map<BlockPos, Look> w = corner("oak_planks", "bricks");
                put(w, "bricks", 1, 0, 0, -1, 0, 0);
                return w;
            }
            case INTENSITY:
                return corner("sandstone", "cut_sandstone");
            case POPS: {
                Map<BlockPos, Look> w = new LinkedHashMap<>();
                put(w, "dirt", -1, 0, 0, 0, 0, -1);
                put(w, "oak_planks", 0, 0, 0);
                put(w, "bricks", -1, 0, -1);
                put(w, "cobblestone", 0, 1, -1);
                put(w, "stone_bricks", -1, 1, 0);
                return w;
            }
            case DEBRIS: {
                Map<BlockPos, Look> w = new LinkedHashMap<>();
                for (int y = 0; y < 2; y++) {
                    for (int x = -2; x <= 2; x++) {
                        for (int z = -2; z <= 1; z++) put(w, y == 1 ? "dirt" : (x + z & 1) == 0 ? "cobblestone" : "stone", x, y, z);
                    }
                }
                return w;
            }
            default:
                return switch (source) {
                    case BED -> corner("netherrack", "quartz_bricks");
                    case ANCHOR -> corner("diorite", "polished_diorite");
                    case CRYSTAL -> corner("end_stone", "end_stone_bricks");
                    case FIREBALL -> corner("netherrack", "quartz_bricks");
                    case SKULL -> corner("sandstone", "cut_sandstone");
                    case TNT -> corner("bricks", "oak_planks");
                    default -> corner("cobblestone", "oak_planks");
                };
        }
    }

    // ---- the timeline ----

    private float fuseTicks() {
        return switch (source) {
            case TNT -> show == Show.STYLE || show == Show.VISUALS ? 20 : show == Show.KIND ? 24 : 14;
            case CREEPER -> show == Show.INTENSITY ? 22 : 26;
            case FIREBALL, SKULL -> 18;
            default -> 16;
        };
    }

    /** 0 for a delay of 1 s, 1 for 300 s, by its logarithm. */
    private static float delay() {
        return (float) (Math.log(Math.max(1, Config.get().repairDelaySeconds)) / Math.log(300));
    }

    private void build() {
        int now = signature();
        if (now == built && blast != null) return;
        built = now;
        Config k = Config.get();
        Vec3 centre;
        double carve;
        // The blasts are drawn no bigger than a creeper's, so the whole explosion fits the box; the blown-out blocks are
        // each kind's own.
        float radius = 3;
        switch (source) {
            case TNT -> {
                centre = new Vec3(0.5, show == Show.DEBRIS ? 2.0 : 0.5, 0.5);
                carve = show == Show.DEBRIS ? 3.5 : 2.25;
            }
            case CREEPER -> {
                centre = new Vec3(0.5, 0.8, 0.4);
                carve = 2.1;
                // room for the Intensity slider's biggest blast
                if (show == Show.INTENSITY) radius = 2.4f;
            }
            case BED, ANCHOR -> {
                centre = new Vec3(0.5, 0.5, 0.4);
                carve = 2.25;
            }
            case CRYSTAL -> {
                centre = new Vec3(0.5, 1, 0.4);
                carve = 2.35;
            }
            case FIREBALL, SKULL -> {
                centre = new Vec3(0.2, 1.0, -0.2);
                radius = 1;
                carve = 1.35;
            }
            default -> {
                // a small, soft blast: the pieces land close, where their pops can be seen
                centre = new Vec3(0, 0.3, 0);
                radius = 0.5f;
                carve = 3;
            }
        }
        repairing = show == Show.ANIMATION || show == Show.DELAY || show == Show.SPEED || show == Show.KIND && kindOn();
        float share = show == Show.DEBRIS ? k.maxDebris / 4000f : 1;
        blast = new PvBlast(blocks(), centre, radius, carve, share, repairing, show == Show.POPS, 20261130L + show.ordinal());
        // the pops scene opens with its pieces already in the air
        bang = show == Show.POPS ? -5 * MS : fuseTicks() * MS;
        float after;
        if (repairing) {
            // the delay, squeezed: seconds become a beat, minutes a few seconds of the clock spinning
            repairFrom = show == Show.DELAY ? 20 + 60 * delay() : Math.min(blast.settled, 28);
            blast.repair(repairFrom, k.repairSpeed);
            after = Math.max(blast.rebuilt + 10, blast.settled + 2);
        } else {
            after = switch (show) {
                case POPS -> blast.settled + 6;
                case INTENSITY -> 46;
                // with only a piece or two flying there is nothing left to watch
                case DEBRIS -> blast.pieces() <= 3 ? 24 : 44;
                default -> 42;
            };
        }
        end = bang + after * MS;
    }

    /** Dev counter for the demo's captures: the loop length of the scene drawn last, ms. */
    public static float lastPeriod;

    @Override
    float period() {
        build();
        lastPeriod = end;
        return end;
    }

    /** Whether the loop ends with the stage as it began (the repair put it back), so it needs no fade. */
    private boolean closes() {
        return repairing;
    }

    @Override
    float curtain(float ms) {
        if (closes()) return 0;
        return ms < SEAM ? 1 - ms / SEAM : ms > end - SEAM ? (ms - (end - SEAM)) / SEAM : 0;
    }

    @Override
    KeyMapping key(float ms) {
        if (source != Source.BED && source != Source.ANCHOR && source != Source.CRYSTAL || ms > bang + 600) return null;
        var options = Minecraft.getInstance().options;
        return source == Source.CRYSTAL ? options.keyAttack : options.keyUse;
    }

    @Override
    boolean keyDown(float ms) {
        return ms > bang - 140 && ms < bang + 80;
    }

    @Override
    void scene(float ms) {
        // framed so the biggest moment of each blast stays inside the box
        switch (show) {
            case STYLE, VISUALS -> camera(9, 2, 102);
            case INTENSITY -> camera(8, 0, 104);
            case POPS -> camera(16, 0, 80);
            case DEBRIS -> camera(8.5f, 2, 102);
            case DELAY -> camera(9, -6, 102);
            case SPEED -> camera(9, 2, 102);
            default -> {
                boolean small = source == Source.FIREBALL || source == Source.SKULL;
                camera(small ? 11.5f : 9, 2, small ? 100 : 102);
            }
        }
        float t = (ms - bang) / MS;
        blast.draw(this, t);
        // before the bang the source stands there; a loop that closes puts a new one down at its end
        float grow = ms < bang ? 1 : closes() && ms > end - 260 ? pop((ms - (end - 260)) / 220) : 0;
        if (grow > 0.02f) source(ms, ms < bang, grow);
        if (show == Show.DELAY && t >= CLOCK && t < repairFrom) clock(t);
    }

    private static float pop(float u) {
        u = Math.min(1, Math.max(0, u)) - 1;
        return 1 + 2.7f * u * u * u + 1.7f * u * u;
    }

    private void source(float ms, boolean before, float grow) {
        float left = before ? (bang - ms) / MS : fuseTicks(), age = ms / MS;
        switch (source) {
            case TNT -> PvModels.tnt(this, 0.5, show == Show.DEBRIS ? 2 : 0, 0.5, left, grow);
            case CREEPER -> PvModels.creeper(this, 0.5, 0, 0.6, before ? Math.min(1, ms / bang) : 0, age, grow);
            case BED -> PvModels.bed(this, 0, 0, 1, grow);
            case ANCHOR -> PvModels.anchor(this, 0, 0, 0, grow);
            case CRYSTAL -> PvModels.crystal(this, 0.5, 0, 0.5, before ? age : age - end / MS, 1.3f * grow);
            case FIREBALL, SKULL -> {
                // it comes in from the upper right, trailing smoke as both do in the game
                float u = 1 - left / fuseTicks();
                if (!before) break;
                for (int i = 1; i <= 8; i++) {
                    float back = u - i * 0.055f;
                    if (back < 0) break;
                    int frame = 7 - (i - 1) * 7 / 8;
                    sprite(texture("particle/generic_" + frame), 8, 8, 0, 0, 8, 8, lerp(6.4f, 0.4f, back) + 0.08f * (i % 3 - 1),
                        lerp(4.0f, 1.0f, back) + 0.02f * i, lerp(0.6f, 0.2f, back), 0.55f, 0xFF8A8480);
                }
                PvModels.shot(this, source == Source.SKULL, lerp(6.4f, 0.4f, u), lerp(4.0f, 1.0f, u), lerp(0.6f, 0.2f, u), age);
            }
            default -> {
            }
        }
    }

    /** Ticks after the bang at which the clock appears. */
    private static final float CLOCK = 10;

    /** The game's clock, its dial spinning through the wait: more turns, and faster, the longer the delay. */
    private void clock(float t) {
        float u = Math.min(1, Math.max(0, (t - CLOCK) / (repairFrom - CLOCK)));
        float d = delay(), turns = 0.5f + 7.5f * d * d;
        int frame = (int) (u * turns * 64) % 64;
        float size = pop(Math.min(1, (t - CLOCK) / 4)) * Math.max(0, Math.min(1, (repairFrom - t) / 2));
        String name = (frame < 10 ? "item/clock_0" : "item/clock_") + frame;
        // 32 px across (twice the item's own pixels), up and to the right of the crater
        overlay(texture(name), 166, 34, 32 * size);
    }
}
