package io.github.profetgit.havingablast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.item.PrimedTnt;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The tells before the bang. Lit TNT plays one unbroken cartoon fuse with a sparkler on top (drawn by Boom.fuses): it
 * flinches and leaps when lit, squashes where it lands, hops through four squash-and-stretch beats that come quicker and
 * higher, rattles harder and harder, then gulps itself bigger and bigger, glowing white, still swelling at the bang.
 * Every curve is continuous (no holds, no on/off steps), so it is as smooth as the frame rate. The creeper's swell is
 * pushed further.
 */
public final class Anticipation {
    /** Fuse mark in ticks left where the rattle starts to build. */
    static final float NERVES = 70;
    /** Hop beats: the fuse marks they run between (ticks left), each one's strength and hop height in blocks. */
    static final float[] BEAT_AT = {68, 59, 50, 42, 34}, BEAT_K = {0.75f, 0.9f, 1.05f, 1.15f}, HOP_H = {0.1f, 0.14f, 0.19f, 0.24f};
    /** One beat over its length: crouch, leap (stretched), apex, fall, land (squashed), rebound. */
    static final float[] BEAT_U = {0, 0.2f, 0.39f, 0.54f, 0.67f, 0.84f, 0.93f, 1}, BEAT_SQ = {0, -0.16f, 0.19f, 0.03f, 0.11f, -0.16f, 0.05f, 0};
    /** The gulps: ticks since fuse 34, extra width and squash(-)/stretch(+); the last 6 ticks accelerate into the bang. */
    static final float[] GULP_T = {0, 6, 9.5f, 15.5f, 19, 24.5f, 28}, GULP_FAT = {0, 0.17f, 0.09f, 0.29f, 0.19f, 0.41f, 0.3f},
        GULP_SQ = {0, 0.09f, -0.07f, 0.11f, -0.09f, 0.13f, -0.11f};
    /** The white glow (1 = vanilla's flash): ticks since fuse 80, swelling with each leap and gulp. */
    static final float[] GLOW_T = {0, 4, 9, 15, 20, 25, 29, 34, 38, 43, 46, 52, 55.5f, 61.5f, 65, 70.5f, 74, 75, 80},
        GLOW = {0, 0.18f, 0, 0.2f, 0.01f, 0.22f, 0.02f, 0.25f, 0.03f, 0.28f, 0.04f, 0.32f, 0.08f, 0.38f, 0.14f, 0.46f, 0.28f, 0.34f, 1};
    /** The pop when it is lit (ticks on screen): flinch, spring up stretched, settle. */
    static final float[] POP_T = {0, 1.1f, 2.8f, 5, 7}, POP_SQ = {0, -0.2f, 0.22f, 0.05f, 0};
    private static final boolean TRACE = "fuse".equals(System.getProperty("havingablast.demo.scenes"));

    /** A primed TNT as drawn this frame. */
    static final class Lit {
        PrimedTnt tnt;
        double x, y, z, tx, ty, tz;
        float dx, dy, dz, dyPrev, partial, age, shown, fuse, raw, sinceLand, impact;
        boolean ground, tip, stale;
        int seed, light = -1;
    }

    /** This frame's primed TNT by entity (the sparklers) and by render state (what the renderer reads). */
    static final IdentityHashMap<Object, Lit> LIT = new IdentityHashMap<>(), BY_STATE = new IdentityHashMap<>();
    static Lit cur;
    /** How each lit TNT was last drawn: width, height and hop, and its tick then. */
    private static final IdentityHashMap<PrimedTnt, float[]> DRAWN = new IdentityHashMap<>();
    /** Dev demo only: the particle created last, to check where it spawned. */
    public static Particle traced;
    private static final Quaternionf Q = new Quaternionf();
    private static final Vector3f V = new Vector3f();
    private static final double[][] NONE = new double[0][];

    private Anticipation() {
    }

    /** Records a primed TNT for this frame; `state` is its render state (null before 1.21.2), `age` its ageInTicks. */
    public static Lit capture(Object state, PrimedTnt e, float partial, float age) {
        if (!BlastClient.visuals()) return null;
        if (LIT.size() > 4096) {
            LIT.clear();
            BY_STATE.clear();
        }
        Lit l = new Lit();
        TntMotion m = (TntMotion) e;
        l.tnt = e;
        l.x = e.xo + (e.getX() - e.xo) * partial;
        l.y = e.yo + (e.getY() - e.yo) * partial;
        l.z = e.zo + (e.getZ() - e.zo) * partial;
        l.dx = (float) (e.getX() - e.xo);
        l.dy = (float) (e.getY() - e.yo);
        l.dz = (float) (e.getZ() - e.zo);
        l.dyPrev = m.havingablast$dyPrev();
        l.partial = partial;
        l.age = age;
        // the server re-sends the fuse every tick, early or late: the pose runs on a smoothed bang time instead
        float bang = m.havingablast$bang(partial);
        l.raw = e.getFuse() - partial + 1;
        l.fuse = Float.isNaN(bang) ? l.raw : bang - (e.tickCount + partial) + 1;
        l.ground = e.onGround();
        l.sinceLand = e.tickCount + partial - m.havingablast$landTick() - 1;
        l.impact = m.havingablast$impact();
        l.seed = e.getId();
        // its own cell still holds the dark of the block it was a moment ago (vanilla draws it black for a tick)
        if (e.tickCount <= 2 && e.level() instanceof ClientLevel level) {
            l.light = Compat.worldLight(level, BlockPos.containing(e.getX(), e.getY() + 1.2, e.getZ()));
        }
        // lit by a player, the entity arrives a tick or two before the block's removal: it would leap out of the block
        // and the chunk takes a frame or two more to redraw without it
        boolean blocked = e.tickCount < 6 && e.level().getBlockState(e.blockPosition()).getBlock() instanceof net.minecraft.world.level.block.TntBlock;
        l.stale = age - m.havingablast$blockedAt(blocked, age) < 0.6f;
        // the flinch counts from the first frame it is really on screen
        if (!l.stale) l.shown = Math.max(0, age - m.havingablast$seen(age));
        LIT.put(e, l);
        if (state != null) BY_STATE.put(state, l);
        return l;
    }

    /** The renderer is about to draw this render state. */
    public static void begin(Object state) {
        cur = BY_STATE.get(state);
    }

    /** Before 1.21.2 the renderer draws from the entity itself. */
    public static void begin(PrimedTnt e, float partial) {
        cur = capture(null, e, partial, e.tickCount + partial);
    }

    /** The light to draw the TNT with: the brighter of `light` and the cell above it in its first ticks. */
    public static int light(int light) {
        Lit l = cur;
        if (l == null || l.light < 0) return light;
        return LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), LightCoordsUtil.block(l.light)), Math.max(LightCoordsUtil.sky(light), LightCoordsUtil.sky(l.light)));
    }

    /** The glow of the TNT being drawn, waiting to replace vanilla's on/off flash (-1: none). */
    private static float glow = -1;

    /** Whether the white overlay is drawn: always for a posed TNT, at the strength {@link #whiteness} gives it. */
    public static boolean flash(boolean lit) {
        if (cur == null) return lit;
        float s = 80 - cur.fuse;
        glow = s >= 80 ? 1 : curve(s, GLOW_T, GLOW);
        return true;
    }

    /** The overlay's white amount, once per posed TNT; anything else (a TNT minecart) keeps vanilla's. */
    public static float whiteness(float vanilla) {
        float g = glow;
        glow = -1;
        return g < 0 ? vanilla : vanilla * g;
    }

    /** Whether to skip drawing the TNT: the block it came from is still there for a moment. */
    public static boolean hidden() {
        return cur != null && cur.stale;
    }

    /** Whether the TNT being drawn takes the cartoon pose (else vanilla's swell). */
    public static boolean posed() {
        return cur != null;
    }

    /** This frame's fuse tips for the sparklers (x, y, z, dx, dy, dz, age, fuse, seed); starts a fresh frame. */
    static double[][] drain() {
        cur = null;
        if (!DRAWN.isEmpty()) DRAWN.keySet().removeIf(t -> t.isRemoved() || t.level() != Minecraft.getInstance().level);
        if (LIT.isEmpty()) {
            BY_STATE.clear();
            return NONE;
        }
        double[][] out = new double[LIT.size()][];
        int n = 0;
        for (Lit l : LIT.values()) {
            if (l.tip) out[n++] = new double[] {l.tx, l.ty, l.tz, l.dx, l.dy, l.dz, l.age, l.fuse, l.seed};
        }
        LIT.clear();
        BY_STATE.clear();
        return n == out.length ? out : java.util.Arrays.copyOf(out, n);
    }

    /** The width, height, hop and tick this TNT was last drawn with (null: not posed). */
    public static float[] drawn(PrimedTnt tnt) {
        return DRAWN.get(tnt);
    }

    static void forget() {
        DRAWN.clear();
    }

    /**
     * Particles other mods spawn around a lit TNT aim at the plain block, not at the swollen one on screen: a position
     * within an entity's own footprint, moved onto the drawn block (null: not on a posed TNT).
     */
    public static double[] onDrawn(double x, double y, double z) {
        if (DRAWN.isEmpty()) return null;
        for (var entry : DRAWN.entrySet()) {
            PrimedTnt t = entry.getKey();
            float[] p = entry.getValue();
            double dx = x - t.getX(), dy = y - t.getY(), dz = z - t.getZ();
            if (Math.abs(dx) > 0.55 || Math.abs(dz) > 0.55 || dy < -0.01 || dy > 1.25) continue;
            // off screen for a while: the stored pose is old
            if (t.isRemoved() || t.tickCount - p[3] > 4) continue;
            return new double[] {t.getX() + dx * p[0], t.getY() + p[2] + dy * p[1], t.getZ() + dz * p[0]};
        }
        return null;
    }

    static float clamp01(float x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    static float smooth(float x) {
        x = clamp01(x);
        return x * x * (3 - 2 * x);
    }

    /** How worked up the TNT is at `f` ticks left: 0 while it simmers, 1 for the last ten ticks. */
    static float panic(float f) {
        float p = clamp01((NERVES - f) / (NERVES - 10));
        return p * p;
    }

    /** Eased interpolation through the keys: continuous, resting for an instant only at each key. */
    static float curve(float x, float[] at, float[] v) {
        if (x <= at[0]) return v[0];
        for (int i = 1; i < at.length; i++) {
            if (x < at[i]) return v[i - 1] + (v[i] - v[i - 1]) * smooth((x - at[i - 1]) / (at[i] - at[i - 1]));
        }
        return v[v.length - 1];
    }

    /** A jelly wobble starting from nothing: squashes, stretches back once or twice, dies out. */
    static float jelly(float t, float k) {
        if (t <= 0 || t >= 10 || k <= 0) return 0;
        return k * 1.9f * (float) (Math.exp(-t / 2.4) * Math.sin(t * 1.05)) * smooth(t / 0.7f) * smooth((10 - t) / 2);
    }

    /**
     * The whole cartoon pose of the TNT being drawn, applied right after the renderer moved to the block's centre and
     * ending there again; it scales and rocks about the bottom centre, so the block stays on the ground.
     */
    public static void tnt(PoseStack ps) {
        Lit l = cur;
        if (l == null) return;
        float f = l.fuse, a = l.age;
        float ph = (l.seed * 0.618034f) % 1f * 6.2832f;
        // everything eases in from the resting block (a chain's short fuse starts mid-way)
        float s = l.shown;
        float in = smooth(s / 3);
        float v = Math.abs(l.dyPrev + (l.dy - l.dyPrev) * l.partial);
        // beats only while it stands: they fade out when a blast flings it
        float standing = in * (1 - smooth((v - 0.07f) / 0.08f));
        // sq: stretch (+) or squash (-), keeping the volume
        float sq = 0, fat = 0, oy = 0;

        // lit: a flinch, then stretched by its speed while it flies; a jelly squash where it lands
        sq += curve(s, POP_T, POP_SQ);
        sq += Math.min(0.18f, Math.max(0, v - 0.03f) * 1.2f) * smooth((s - 4) / 3);
        sq -= jelly(l.sinceLand, Math.min(0.18f, l.impact * 1.1f));

        // four beats, each quicker, harder and higher
        for (int i = 0; i < BEAT_K.length; i++) {
            if (f > BEAT_AT[i] || f <= BEAT_AT[i + 1]) continue;
            float u = (BEAT_AT[i] - f) / (BEAT_AT[i] - BEAT_AT[i + 1]);
            sq += standing * BEAT_K[i] * curve(u, BEAT_U, BEAT_SQ);
            float air = (u - 0.3f) / 0.47f;
            if (air > 0 && air < 1) oy += standing * HOP_H[i] * 4 * air * (1 - air);
        }

        // three gulps, each fatter, then one rush into the bang that is still growing if the server is late
        if (f < 34) {
            float t = 34 - f;
            if (t < 28) {
                fat = curve(t, GULP_T, GULP_FAT);
                sq += in * curve(t, GULP_T, GULP_SQ);
            } else if (f > 0) {
                float u = (t - 28) / 6;
                fat = 0.3f + 0.3f * u * u;
                sq += in * (-0.11f + 0.23f * u * u * u);
            } else {
                float more = 1 - (float) Math.exp(f / 1.5f);
                fat = 0.6f + 0.15f * more;
                sq += in * (0.12f + 0.12f * more);
            }
            fat *= in;
        }

        // a rattle and a rock that build all the way to the bang (slow enough to read at 60 fps)
        float p = panic(f);
        float amp = in * (0.002f + 0.03f * p);
        float ox = amp * (float) (0.65 * Math.sin(a * 2.1 + ph) + 0.35 * Math.sin(a * 1.45 + ph * 1.7));
        float oz = amp * (float) (0.65 * Math.sin(a * 1.85 + ph * 2.3) + 0.35 * Math.sin(a * 1.3 + ph * 0.6));
        float rock = in * (float) Math.toRadians(0.5 + 6 * p);
        float rx = rock * (float) Math.sin(a * 1.55 + ph * 1.3);
        float rz = rock * (float) Math.sin(a * 1.25 + ph * 0.9);

        float sy = (1 + sq) * (1 + 0.75f * fat);
        float sxz = (1 - 0.5f * sq) * (1 + fat);
        // rocking on its edge, not into the floor
        oy += 0.5f * sxz * (Math.abs((float) Math.sin(rx)) + Math.abs((float) Math.sin(rz)));
        ps.translate(ox, oy - 0.5f, oz);
        Q.identity().rotateX(rx).rotateZ(rz);
        ps.rotateAround(Q, 0, 0, 0);
        ps.scale(sxz, sy, sxz);
        ps.translate(0, 0.5f, 0);
        Q.transform(V.set(0, sy, 0));
        l.tx = l.x + ox + V.x;
        l.ty = l.y + oy + V.y;
        l.tz = l.z + oz + V.z;
        l.tip = true;
        if (l.tnt != null) DRAWN.put(l.tnt, new float[] {sxz, sy, oy, l.tnt.tickCount});
        if (TRACE) {
            System.out.println("[habpose] " + System.nanoTime() + " " + a + " " + f + " " + l.raw + " " + sy + " " + sxz + " " + (l.y + oy) + " " + ox + " " + rx);
        }
    }

    /**
     * Vanilla swells the creeper to 1.4 wide and 1.1 tall with a 1% shiver. Here it puffs up to 1.7 wide, squashes,
     * then stretches tall in the last fifth (the held breath), and shivers harder and faster as it fills up.
     * Scaled about the feet, like vanilla.
     */
    public static void creeper(float swelling, float age, PoseStack ps) {
        float f = Math.max(0, Math.min(1, swelling));
        float fill = f * f * (3 - 2 * f);
        float shiver = 1 + (float) Math.sin(age * (2.2f + 2.6f * f)) * 0.06f * f * f;
        float wide = 1 + 0.7f * fill;
        float tall = 1 + 0.12f * fill;
        if (f > 0.8f) {
            // held breath: narrower and taller for the last beat
            float k = (f - 0.8f) / 0.2f;
            k = k * k;
            wide -= 0.18f * k;
            tall += 0.28f * k;
        }
        ps.scale(wide * shiver, tall / shiver, wide * shiver);
    }
}
