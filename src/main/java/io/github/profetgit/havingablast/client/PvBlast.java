package io.github.profetgit.havingablast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.havingablast.repair.Repair;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One blast on the preview stage, through the mod's own code: the same debris flight (baked against the stage's blocks),
 * pop times, explosion art, rim wobble and repair flight as in the world. Only what Minecraft itself does (its cloud,
 * particles, dropped items) is repeated here. Times are ticks after the bang.
 */
final class PvBlast {
    /** A dropped item or a particle: moved once per tick. */
    private static final class Bit {
        float born, life, x, y, z, vx, vy, vz, size, gravity, friction;
        int color, u, v;
        Identifier tex;
        PvStage.Look look;
        /** 0 crumb, 1 cloud puff (poof, smoke), 2 Minecraft's big explosion, 3 dropped item. */
        int kind;
    }

    /** How many blocks a TNT crater holds in game: the preview's few blocks rebuild over the time that many take. */
    private static final int CRATER = 96;

    final Map<BlockPos, PvStage.Look> world;
    final Blast blast;
    private final Map<Debris, PvStage.Look> looks = new IdentityHashMap<>();
    private final Map<BlockPos, Debris> flying = new LinkedHashMap<>();
    private final List<BlockPos> removed = new ArrayList<>();
    private final List<Bit> bits = new ArrayList<>();
    private final boolean mod, repaired, bare;
    private final Map<BlockPos, Float> back = new LinkedHashMap<>();
    private final Map<BlockPos, Rebuild.Flyer> flyers = new LinkedHashMap<>();
    /** The tick by which everything has popped, and the tick the last block is back (0 without a repair). */
    float settled, rebuilt;
    private final Random random;

    /**
     * @param carve blocks whose middle is this close to the centre are blown out
     * @param share how many of them fly (the rest crumble, as past the debris limit)
     * @param repaired the server will put them back: no drops
     * @param bare the explosion itself isn't drawn (a scene about what comes after it)
     */
    PvBlast(Map<BlockPos, PvStage.Look> world, Vec3 centre, float radius, double carve, float share, boolean repaired, boolean bare, long seed) {
        this.world = world;
        this.repaired = repaired;
        this.bare = bare;
        this.mod = BlastClient.visuals();
        this.random = new Random(seed);
        blast = new Blast(centre, radius, 0, seed);
        blast.t0 = 0;
        blast.open = 1;
        for (BlockPos p : world.keySet()) if (centre.distanceTo(Vec3.atCenterOf(p)) <= carve) removed.add(p);
        // nothing is left hanging in the air: a block whose support went goes with it (lowest first)
        world.keySet().stream().sorted(Comparator.comparingInt(BlockPos::getY))
            .filter(p -> p.getY() > 0 && !removed.contains(p) && (!world.containsKey(p.below()) || removed.contains(p.below()))).forEach(removed::add);
        if (mod) mod(share, seed);
        else vanilla();
    }

    private void mod(float share, long seed) {
        blast.fx = new Boom.Params(blast, 0, false);
        blast.fx.ceil0 = blast.fx.ceil1 = blast.center.y + 12;
        RandomSource r = RandomSource.create(seed);
        List<BlockPos> order = new ArrayList<>(removed);
        java.util.Collections.shuffle(order, random);
        int fly = share >= 1 ? order.size() : Math.max(1, Math.round(order.size() * share));
        for (int i = 0; i < order.size(); i++) {
            BlockPos p = order.get(i);
            if (i >= fly) {
                crumbs(world.get(p), p.getX() + 0.5f, p.getY() + 0.5f, p.getZ() + 0.5f, 4, 0);
                continue;
            }
            Debris d = new Debris();
            d.origin = p;
            d.blast = blast;
            d.reach = (float) Math.min(1, blast.center.distanceTo(Vec3.atCenterOf(p)) / blast.reach);
            d.size = BlastClient.debrisSize(r);
            d.launch = Blasts.launchTime(d.reach, r);
            blast.debris.add(d);
            looks.put(d, world.get(p));
            flying.put(p, d);
        }
        Blasts.Physics physics = new Blasts.Physics(null) {
            private final AABB full = new AABB(0, 0, 0, 1, 1, 1);

            @Override
            AABB cell(int x, int y, int z) {
                if (y < 0) return full;
                BlockPos p = new BlockPos(x, y, z);
                return world.containsKey(p) && !removed.contains(p) ? full : NONE;
            }

            @Override
            double lowest(double startY) {
                return -40;
            }
        };
        blast.debris.sort(Comparator.comparingDouble(d -> d.launch));
        for (Debris d : blast.debris) physics.bake(d, blast, r);
        Blasts.popTimes(blast.debris);
        double[] at = new double[3];
        for (int i = 0; i < blast.debris.size(); i++) {
            Debris d = blast.debris.get(i);
            float snap = d.popT + 3;
            settled = Math.max(settled, d.popT + 6);
            d.position(snap - d.launch, at);
            if (io.github.profetgit.havingablast.Config.get().pops) crumbs(looks.get(d), (float) at[0], (float) at[1], (float) at[2], 5, snap);
            if (!repaired && i % 2 == 0) drop(looks.get(d), (float) at[0], (float) at[1] - d.size / 2, (float) at[2], 0, 0, snap);
        }
        if (!blast.debris.isEmpty() && Styles.vanilla()) cloud();
    }

    private void vanilla() {
        cloud();
        for (int i = 0; i < removed.size(); i++) {
            BlockPos p = removed.get(i);
            if (!repaired && i % 2 == 0) {
                drop(world.get(p), p.getX() + 0.5f, p.getY() + 0.3f, p.getZ() + 0.5f, (random.nextFloat() - 0.5f) * 0.2f, (random.nextFloat() - 0.5f) * 0.2f, 0);
            }
        }
        settled = 34;
    }

    /** How many blocks fly. */
    int pieces() {
        return blast.debris.size();
    }

    /** Schedules the repair: it starts at {@code from} and takes as long as a TNT crater does at this repair speed. */
    void repair(float from, int speed) {
        List<BlockPos> order = new ArrayList<>(removed);
        Vec3 c = blast.center;
        // the server's order: bottom layer first, the outer rim before the middle
        order.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)
            .thenComparingDouble(p -> -((p.getX() + 0.5 - c.x) * (p.getX() + 0.5 - c.x) + (p.getZ() + 0.5 - c.z) * (p.getZ() + 0.5 - c.z))));
        float ticks = (float) Math.ceil(CRATER / (float) Repair.perTick(CRATER, speed));
        boolean animate = mod && io.github.profetgit.havingablast.Config.get().repairAnimation;
        RandomSource r = RandomSource.create(blast.seed ^ 77);
        double[] at = new double[3];
        rebuilt = from;
        for (int i = 0; i < order.size(); i++) {
            BlockPos p = order.get(i);
            float when = from + (float) Math.floor(i * ticks / order.size());
            back.put(p, when);
            float done = when;
            if (animate) {
                Rebuild.Blown b = new Rebuild.Blown(null, 0);
                Debris d = flying.get(p);
                if (d != null) {
                    d.position(d.restT, at);
                    b.rx = at[0];
                    b.ry = at[1];
                    b.rz = at[2];
                    b.size = d.size;
                }
                Rebuild.Flyer f = Rebuild.plan(p, null, 0, b, r);
                flyers.put(p, f);
                done = when + f.dur + Rebuild.SETTLE;
                crumbs(world.get(p), p.getX() + 0.5f, p.getY() + 0.2f, p.getZ() + 0.5f, 2, when + f.dur);
            }
            rebuilt = Math.max(rebuilt, done);
        }
    }

    /** Minecraft's own explosion: the big puffs from its emitter (one for a small blast) and the poof and smoke spray. */
    private void cloud() {
        if (bare) return;
        Vec3 c = blast.center;
        boolean big = blast.radius >= 2;
        for (int k = 0; k < (big ? 8 : 1); k++) {
            for (int i = 0; i < (big ? 6 : 1); i++) {
                Bit b = new Bit();
                b.kind = 2;
                b.born = k;
                b.life = 6 + random.nextInt(4);
                b.x = (float) (c.x + (big ? (random.nextDouble() - random.nextDouble()) * 4 : 0));
                b.y = (float) (c.y + (big ? (random.nextDouble() - random.nextDouble()) * 4 : 0));
                b.z = (float) (c.z + (big ? (random.nextDouble() - random.nextDouble()) * 4 : 0));
                b.size = 2 * (1 - (big ? k / 8f : 1) * 0.5f);
                b.color = grey(0.4f + 0.6f * random.nextFloat());
                // in the world the ground hides the ones that appear under it
                if (b.y >= 0) bits.add(b);
            }
        }
        int n = (int) Math.min(300, blast.radius * blast.radius * blast.radius * 5);
        for (int i = 0; i < n; i++) {
            Vec3 dir = new Vec3(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1).normalize();
            float far = (float) Math.cbrt(random.nextFloat()) * blast.radius;
            float speed = 0.5f / (far / blast.radius + 0.1f) * random.nextFloat() * random.nextFloat() + 0.3f;
            boolean poof = random.nextBoolean();
            float scale = far * (poof ? 0.5f : 1);
            Bit b = new Bit();
            b.kind = 1;
            b.x = (float) (c.x + dir.x * scale);
            b.y = (float) (c.y + dir.y * scale);
            b.z = (float) (c.z + dir.z * scale);
            if (b.y < 0) continue;
            b.vx = (float) dir.x * speed;
            b.vy = (float) dir.y * speed;
            b.vz = (float) dir.z * speed;
            b.gravity = -0.1f;
            b.friction = poof ? 0.9f : 0.96f;
            b.size = poof ? 0.1f * (random.nextFloat() * random.nextFloat() * 6 + 1) : 0.1f * (random.nextFloat() * 0.5f + 0.5f) * 1.5f;
            b.life = poof ? (int) (16 / (random.nextFloat() * 0.8f + 0.2f)) + 2 : (int) (8 / (random.nextFloat() * 0.8f + 0.2f));
            b.color = grey(poof ? 0.7f + 0.3f * random.nextFloat() : 0.3f * random.nextFloat());
            bits.add(b);
        }
    }

    private static int grey(float c) {
        int v = Math.round(c * 255);
        return 0xFF000000 | v << 16 | v << 8 | v;
    }

    /** Block crumbs, as the mod throws them at a pop and a landing. */
    void crumbs(PvStage.Look look, float x, float y, float z, int n, float born) {
        for (int i = 0; i < n; i++) {
            float ox = (random.nextFloat() - 0.5f) * 0.6f, oy = (random.nextFloat() - 0.5f) * 0.6f, oz = (random.nextFloat() - 0.5f) * 0.6f;
            Bit b = new Bit();
            b.born = born;
            b.x = x + ox;
            b.y = Math.max(0.05f, y + oy);
            b.z = z + oz;
            float vx = ox * 0.3f + (random.nextFloat() * 2 - 1) * 0.4f, vy = 0.16f + (random.nextFloat() * 2 - 1) * 0.4f,
                vz = oz * 0.3f + (random.nextFloat() * 2 - 1) * 0.4f;
            float len = (float) Math.sqrt(vx * vx + vy * vy + vz * vz), f = (random.nextFloat() + random.nextFloat() + 1) * 0.06f / Math.max(0.01f, len);
            b.vx = vx * f;
            b.vy = vy * f + 0.1f;
            b.vz = vz * f;
            b.gravity = 1;
            b.friction = 0.98f;
            b.size = 0.1f + 0.1f * random.nextFloat();
            b.life = Math.min(18, (int) (4 / (random.nextFloat() * 0.9f + 0.1f)) + 2);
            b.tex = look.side();
            b.u = random.nextInt(12);
            b.v = random.nextInt(12);
            b.color = 0xFFB0A8A8;
            bits.add(b);
        }
    }

    private void drop(PvStage.Look look, float x, float y, float z, float vx, float vz, float born) {
        Bit b = new Bit();
        b.kind = 3;
        b.born = born;
        b.life = Float.MAX_VALUE;
        b.x = x;
        b.y = Math.max(0, y);
        b.z = z;
        b.vx = vx;
        b.vy = born == 0 ? 0.2f : 0.08f;
        b.vz = vz;
        b.gravity = 1;
        b.friction = 0.98f;
        b.look = look;
        b.u = random.nextInt(628);
        bits.add(b);
    }

    private final Map<BlockPos, Float> heights = new java.util.HashMap<>();

    /** The ground under a point: the floor, or the top of the highest standing block there. */
    private float ground(float x, float y, float z, float t) {
        for (int by = (int) Math.floor(y); by >= 0; by--) {
            BlockPos p = new BlockPos((int) Math.floor(x), by, (int) Math.floor(z));
            if (world.containsKey(p) && (!removed.contains(p) || t < 0) && by + 1 <= y + 0.05f) return by + 1;
        }
        return 0;
    }

    /** Draws the blocks, the debris, the blast and everything it throws, t ticks after the bang (negative: before). */
    void draw(PvStage s, float t) {
        for (Map.Entry<BlockPos, PvStage.Look> e : world.entrySet()) {
            BlockPos p = e.getKey();
            if (t >= 0 && removed.contains(p)) {
                returning(s, p, e.getValue(), t);
                continue;
            }
            float u = t - Blasts.HOLD - (float) Math.min(1, blast.center.distanceTo(Vec3.atCenterOf(p)) / blast.reach) * Blasts.RIPPLE;
            if (mod && t >= 0 && u >= 0 && u <= Rim.LIFE && beside(p) && !world.containsKey(p.above())) {
                PoseStack ps = new PoseStack();
                Rim.wobble(u, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, ps);
                s.cube(ps.last().pose(), e.getValue(), 0);
            } else {
                s.cube(PvStage.at(p.getX(), p.getY(), p.getZ()).last().pose(), e.getValue(), 0);
            }
            if (p.getY() == 0) s.shadow(p.getX() + 0.62f, 0, p.getZ() + 0.62f, 0.75f, 0.5f);
        }
        if (t < 0) return;
        debris(s, t);
        for (Bit b : bits) bit(s, b, t);
        if (mod) {
            if (!bare) explosion(s, t);
            Boom.aftermath(s.sprites.sheet(), blast, t, null);
        }
    }

    private boolean beside(BlockPos p) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) if (removed.contains(p.relative(d))) return true;
        return false;
    }

    private void returning(PvStage s, BlockPos p, PvStage.Look look, float t) {
        Float when = back.get(p);
        if (when == null || t < when) return;
        Rebuild.Flyer f = flyers.get(p);
        if (f == null || t - when >= f.dur + Rebuild.SETTLE) {
            s.cube(PvStage.at(p.getX(), p.getY(), p.getZ()).last().pose(), look, 0);
            if (p.getY() == 0) s.shadow(p.getX() + 0.62f, 0, p.getZ() + 0.62f, 0.75f, 0.5f);
        } else {
            PoseStack ps = new PoseStack();
            Rebuild.pose(f, t - when, 0, 0, 0, ps);
            s.cube(ps.last().pose(), look, 0);
        }
        if (f != null) Boom.poof(s.sprites.sheet(), p.getX() + 0.5, p.getY() + 0.15, p.getZ() + 0.5, 1.1f, t - when - f.dur, null);
    }

    private void debris(PvStage s, float t) {
        float flash = t < Blasts.HOLD && !Styles.active() && !Styles.vanilla() ? 1 - t / Blasts.HOLD : 0;
        for (Debris d : blast.debris) {
            if (DebrisRenderer.shape(d, t) == DebrisRenderer.GONE) continue;
            double x = DebrisRenderer.P[0], y = DebrisRenderer.P[1], z = DebrisRenderer.P[2];
            float scale = DebrisRenderer.scale;
            PoseStack ps = new PoseStack();
            DebrisRenderer.transform(d, 0, 0, 0, ps);
            s.cube(ps.last().pose(), looks.get(d), flash);
            if (t > d.launch) {
                float under = ground((float) x, (float) y - scale * 0.5f, (float) z, t), h = Math.max(0, (float) y - scale * 0.5f - under);
                s.shadow((float) x, under, (float) z, scale * 0.75f * (1 - 0.35f * Math.min(1, h / 6)), 0.65f * (1 - Math.min(1, h / 5)));
            }
        }
    }

    private void bit(PvStage s, Bit b, float t) {
        float age = t - b.born;
        if (age < 0 || age >= b.life) return;
        float x = b.x, y = b.y, z = b.z, px = x, py = y, pz = z, vx = b.vx, vy = b.vy, vz = b.vz;
        boolean physics = b.kind != 2;
        int whole = (int) Math.min(age, 80);
        for (int i = 0; physics && i <= whole; i++) {
            px = x;
            py = y;
            pz = z;
            vy -= 0.04f * b.gravity;
            x += vx;
            y += vy;
            z += vz;
            vx *= b.friction;
            vy *= b.friction;
            vz *= b.friction;
            float floor = b.kind == 1 ? 0 : ground(x, py, z, t);
            if (y < floor && b.gravity > 0) {
                y = floor;
                vy = 0;
                vx *= 0.6f;
                vz *= 0.6f;
            }
        }
        if (physics) {
            float a = age - whole;
            x = age > 80 ? x : px + (x - px) * a;
            y = age > 80 ? y : py + (y - py) * a;
            z = age > 80 ? z : pz + (z - pz) * a;
        }
        if (b.kind == 3) {
            float spin = age / 20 + b.u / 100f, bob = 0.1f + 0.1f * (float) Math.sin(spin * 2);
            PoseStack ps = PvStage.at(x, y + bob, z);
            ps.rotateAround(new org.joml.Quaternionf().rotationY(spin), 0, 0, 0);
            ps.scale(0.28f, 0.28f, 0.28f);
            ps.translate(-0.5f, 0, -0.5f);
            s.cube(ps.last().pose(), b.look, 0);
            s.shadow(x, ground(x, y, z, t), z, 0.2f, 0.6f);
        } else if (b.kind == 2) {
            int frame = Math.min(15, (int) (age * 15 / b.life));
            s.sprite(PvStage.texture("particle/explosion_" + frame), 32, 32, 0, 0, 32, 32, x, y, z, b.size * 2, b.color);
        } else if (b.kind == 1) {
            int frame = 7 - Math.min(7, (int) (age * 7 / b.life));
            s.sprite(PvStage.texture("particle/generic_" + frame), 8, 8, 0, 0, 8, 8, x, y, z, b.size * 2, b.color);
        } else {
            s.sprite(b.tex, 16, 16, b.u, b.v, 4, 4, x, y, z, b.size, b.color);
        }
    }

    /** The mod's explosion in the chosen style. */
    private void explosion(PvStage s, float t) {
        if (!Styles.vanilla()) {
            Styles.Sheet sheet = Styles.sheet();
            if (sheet == null) {
                if (t <= Boom.LIFE + 4) Boom.draw(s.sprites.sheet(), blast, blast.fx, t, null, false);
            } else {
                if (sheet.waveType != null && t < sheet.waveStart[sheet.waveStart.length - 1]) {
                    Styles.flat(s.sprites.on(sheet.waveTex, sheet.waveTexW, sheet.waveTexH), sheet, blast, t, null);
                }
                if (sheet.puffType != null && t < Styles.PUFFS_GONE) Styles.puffs(s.sprites.on(sheet.puffTex, sheet.puffTexW, sheet.puffTexH), sheet, blast, t, null);
                if (t < sheet.total) Styles.picture(s.sprites.on(sheet.tex, sheet.texW, sheet.texH), sheet, blast, t, false, null);
            }
        }
    }
}
