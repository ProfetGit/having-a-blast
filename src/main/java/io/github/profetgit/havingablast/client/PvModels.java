package io.github.profetgit.havingablast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The things that set blasts off on the preview stage, built from the game's own textures. */
final class PvModels {
    private static final PvStage.Look TNT = new PvStage.Look(PvStage.block("tnt_top"), PvStage.block("tnt_side"), PvStage.block("tnt_bottom"));
    private static final PvStage.Look ANCHOR = new PvStage.Look(PvStage.block("respawn_anchor_top_off"), PvStage.block("respawn_anchor_side4"),
        PvStage.block("respawn_anchor_bottom"));

    private PvModels() {
    }

    /**
     * A lit TNT standing in its block, `fuse` ticks before the bang: the mod's cartoon pose and sparkler, or Minecraft's
     * own blink and last swell.
     */
    static void tnt(PvStage s, double x, double y, double z, float fuse, float grow) {
        PoseStack ps = PvStage.at(x, y + 0.5, z);
        ps.scale(grow, grow, grow);
        float white;
        Anticipation.Lit lit = null;
        if (BlastClient.visuals() && grow >= 1) {
            lit = new Anticipation.Lit();
            lit.x = x;
            lit.y = y;
            lit.z = z;
            lit.fuse = fuse;
            lit.age = lit.shown = Math.max(0, 80 - fuse);
            lit.sinceLand = 100;
            lit.seed = 3;
            lit.ground = true;
            Anticipation.cur = lit;
            Anticipation.tnt(ps);
            Anticipation.cur = null;
            white = 0.75f * Anticipation.curve(80 - fuse, Anticipation.GLOW_T, Anticipation.GLOW);
        } else {
            float g = Math.max(0, Math.min(1, 1 - fuse / 10));
            float swell = 1 + g * g * g * g * 0.3f;
            ps.scale(swell, swell, swell);
            white = grow >= 1 && (int) (fuse / 5) % 2 == 0 ? 0.75f : 0;
        }
        ps.translate(-0.5f, -0.5f, -0.5f);
        s.cube(ps.last().pose(), TNT, white);
        s.shadow((float) x + 0.12f, 0, (float) z + 0.12f, 0.8f * grow, 0.55f);
        if (lit != null && lit.tip) {
            Boom.fuse(s.sprites.sheet(), new double[] {lit.tx, lit.ty, lit.tz, 0, 0, 0, lit.age, fuse, lit.seed});
        }
    }

    /** A creeper on its feet at (x, y, z), `swelling` from 0 to 1 on its way to the bang. */
    static void creeper(PvStage s, double x, double y, double z, float swelling, float age, float grow) {
        PoseStack ps = PvStage.at(x, y, z);
        ps.rotateAround(new Quaternionf().rotationY(0.5f), 0, 0, 0);
        ps.scale(grow, grow, grow);
        float white = 0;
        if (BlastClient.visuals()) {
            Anticipation.creeper(swelling, age, ps);
        } else {
            float g = swelling, wobble = 1 + (float) Math.sin(g * 100) * g * 0.01f;
            g = g * g * g * g;
            ps.scale((1 + g * 0.4f) * wobble, (1 + g * 0.1f) / wobble, (1 + g * 0.4f) * wobble);
            if ((int) (swelling * 10) % 2 != 0) white = 0.7f * Math.max(0.5f, Math.min(1, swelling));
        }
        Identifier skin = PvStage.texture("entity/creeper/creeper");
        for (int i = 0; i < 4; i++) {
            float lx = (i & 1) == 0 ? -4 : 0, lz = (i & 2) == 0 ? -6 : 2;
            box(s, ps, skin, 64, 32, lx, 0, lz, lx + 4, 6, lz + 4, 0, 16, 4, 6, 4, white);
        }
        box(s, ps, skin, 64, 32, -4, 6, -2, 4, 18, 2, 16, 16, 8, 12, 4, white);
        box(s, ps, skin, 64, 32, -4, 18, -4, 4, 26, 4, 0, 0, 8, 8, 8, white);
        s.shadow((float) x + 0.1f, 0, (float) z + 0.1f, 0.55f * grow, 0.6f);
    }

    /** A red bed along z, its pillow end in the block at (x, y, z - 1), its foot in the one in front. */
    static void bed(PvStage s, double x, double y, double z, float grow) {
        PoseStack ps = PvStage.at(x + 0.5, y, z);
        ps.scale(grow, grow, grow);
        ps.translate(-0.5, 0, 0);
        for (int part = 0; part < 2; part++) {
            float z0 = part - 1, top = 9 / 16f, h = 6 / 16f;
            //? if >=26.1 {
            String name = part == 0 ? "red_bed_head" : "red_bed_foot";
            flat(s, ps, PvStage.block(name + "_up"), 16, 16, 0, 0, 16, 16, 0, top, z0, 1, 0, 0, 0, 0, 1);
            flat(s, ps, PvStage.block(name + "_east"), 16, 16, 0, 7, 16, 6, 1, top, z0 + 1, 0, 0, -1, 0, -h, 0);
            if (part == 1) flat(s, ps, PvStage.block(name + "_south"), 16, 16, 0, 7, 16, 6, 0, top, 1, 1, 0, 0, 0, -h, 0);
            //?} else {
            /*Identifier skin = PvStage.texture("entity/bed/red");
            int v = part * 22;
            flat(s, ps, skin, 64, 64, 6, 6 + v, 16, 16, 0, top, z0, 1, 0, 0, 0, 0, 1);
            flat(s, ps, skin, 64, 64, 22, 6 + v, 6, 16, 1, top, z0, 0, -h, 0, 0, 0, 1);
            if (part == 1) flat(s, ps, skin, 64, 64, 22, 22, 16, 6, 0, top, 1, 1, 0, 0, 0, -h, 0);
            *///?}
        }
        PvStage.Look wood = PvStage.Look.all("oak_planks");
        for (int i = 0; i < 4; i++) {
            PoseStack leg = PvStage.at(x + ((i & 1) == 0 ? 0 : 13 / 16f * grow), y, z + ((i & 2) == 0 ? -grow : 13 / 16f * grow));
            leg.scale(3 / 16f * grow, 3 / 16f * grow, 3 / 16f * grow);
            s.cube(leg.last().pose(), wood, 0);
        }
        s.shadow((float) x + 0.7f, 0, (float) z + 0.3f, 1.2f * grow, 0.55f);
    }

    private static void flat(PvStage s, PoseStack ps, Identifier tex, int tw, int th, int u, int v, int rw, int rh, float ox, float oy, float oz,
        float ax, float ay, float az, float bx, float by, float bz) {
        float depth = PvStage.depth(ps.last().pose().transformPosition(ox + (ax + bx) / 2, oy + (ay + by) / 2, oz + (az + bz) / 2, new Vector3f()));
        s.face(ps.last().pose(), tex, tw, th, u, v, rw, rh, ox, oy, oz, ax, ay, az, bx, by, bz, 0, depth);
    }

    /** A charged respawn anchor filling the block at (x, y, z). */
    static void anchor(PvStage s, double x, double y, double z, float grow) {
        PoseStack ps = PvStage.at(x + 0.5, y, z + 0.5);
        ps.scale(grow, grow, grow);
        ps.translate(-0.5, 0, -0.5);
        s.cube(ps.last().pose(), ANCHOR, 0);
        s.shadow((float) x + 0.62f, 0, (float) z + 0.62f, 0.8f * grow, 0.55f);
    }

    /** An end crystal over (x, y, z), turning and bobbing. */
    static void crystal(PvStage s, double x, double y, double z, float age, float grow) {
        Identifier skin = PvStage.texture("entity/end_crystal/end_crystal");
        PoseStack base = PvStage.at(x, y, z);
        base.scale(grow * 0.9f, grow * 0.9f, grow * 0.9f);
        box(s, base, skin, 64, 32, -6, 0, -6, 6, 4, 6, 0, 16, 12, 4, 12, 0);
        float spin = age * 3 * (float) Math.PI / 180, bob = (float) Math.sin(age * 0.2f) / 2 + 0.5f;
        Quaternionf tilt = new Quaternionf().rotationAxis((float) Math.PI / 3, new Vector3f(1, 0, 1).normalize());
        PoseStack ps = PvStage.at(x, y + (1.05 + 0.15 * (bob * bob + bob) * 0.5) * grow, z);
        ps.scale(grow, grow, grow);
        // core first: the glass shells are drawn over it
        PoseStack[] shells = new PoseStack[3];
        float[] size = {0.875f * 0.765625f, 0.875f, 1};
        for (int i = 0; i < 3; i++) {
            PoseStack shell = PvStage.at(0, 0, 0);
            shell.last().pose().set(ps.last().pose());
            for (int turn = 2; turn >= i; turn--) {
                shell.rotateAround(new Quaternionf().rotationY(spin), 0, 0, 0);
                shell.rotateAround(tilt, 0, 0, 0);
            }
            shell.scale(size[i], size[i], size[i]);
            shells[i] = shell;
        }
        for (int i = 0; i < 3; i++) box(s, shells[i], skin, 64, 32, -6.5f, -6.5f, -6.5f, 6.5f, 6.5f, 6.5f, i == 0 ? 32 : 0, 0, 8, 8, 8, 0);
        s.shadow((float) x + 0.1f, 0, (float) z + 0.1f, 0.7f * grow, 0.5f);
    }

    /** A ghast's fireball or a wither's skull at (x, y, z) on its way in. */
    static void shot(PvStage s, boolean skull, double x, double y, double z, float age) {
        if (skull) {
            PoseStack ps = PvStage.at(x, y, z);
            ps.rotateAround(new Quaternionf().rotationY(0.55f).rotateX(0.35f), 0, 0, 0);
            box(s, ps, PvStage.texture("entity/wither/wither"), 64, 64, -7, -7, -7, 7, 7, 7, 0, 35, 8, 8, 8, 0);
        } else {
            s.sprite(PvStage.texture("item/fire_charge"), 16, 16, 0, 0, 16, 16, (float) x, (float) y, (float) z, 1.5f, 0xFFFFFFFF);
        }
    }

    /** A box of an entity model: corners in model pixels (16 to a block), its texture unwrapped from (u, v) as w x h x d. */
    private static void box(PvStage s, PoseStack ps, Identifier tex, int tw, int th, float x0, float y0, float z0, float x1, float y1, float z1,
        int u, int v, int w, int h, int d, float white) {
        float k = 1 / 16f;
        x0 *= k;
        y0 *= k;
        z0 *= k;
        x1 *= k;
        y1 *= k;
        z1 *= k;
        var m = ps.last().pose();
        float depth = PvStage.depth(m.transformPosition((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, new Vector3f()));
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        s.face(m, tex, tw, th, u + d, v, w, d, x0, y1, z0, dx, 0, 0, 0, 0, dz, white, depth);
        s.face(m, tex, tw, th, u + d, v + d, w, h, x0, y1, z1, dx, 0, 0, 0, -dy, 0, white, depth);
        s.face(m, tex, tw, th, u + d + w, v + d, d, h, x1, y1, z1, 0, 0, -dz, 0, -dy, 0, white, depth);
        s.face(m, tex, tw, th, u, v + d, d, h, x0, y1, z0, 0, 0, dz, 0, -dy, 0, white, depth);
        s.face(m, tex, tw, th, u + d + w + d, v + d, w, h, x1, y1, z0, -dx, 0, 0, 0, -dy, 0, white, depth);
    }
}
