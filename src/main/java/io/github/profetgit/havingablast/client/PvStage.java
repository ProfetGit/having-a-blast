package io.github.profetgit.havingablast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.havingablast.Config;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.profetsettings.Preview;
import io.github.profetgit.profetsettings.Rows;
import io.github.profetgit.profetsettings.Skin;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The stage the settings previews play on: a small 3D view drawn in the GUI, in a soft pool of light on the box's own
 * dark. Block space is the world's (y up, 1 = a block, the floor at y 0 is not drawn, only shadows); the camera looks
 * down from the +x +z side without perspective. Textures are the player's own, so resource packs apply. Every quad is
 * collected and drawn back to front.
 */
abstract class PvStage extends Preview {
    /** The art is made for a W x H GUI pixel box. */
    static final int W = 198, H = 150;
    static final float MS = 50;
    /** Toward the camera, and the camera's right and up, in block space. */
    static final Vector3f VIEW = new Vector3f(1, 0.8f, 1).normalize(), RIGHT = new Vector3f(1, 0, -1).normalize(),
        UP = new Vector3f(-0.4f, 1, -0.4f).normalize();
    static final Quaternionf CAMERA = new Quaternionf().setFromNormalized(new Matrix3f(RIGHT, UP, VIEW));
    /** The sprite writer's camera: far along the view, so nothing shrinks for being near it. */
    static final float FAR = 200;
    /** Draw layers: ground shadows, flat things on the ground, everything that stands. */
    static final int SHADOWS = 0, GROUND = 1, STANDING = 2;
    private static final Identifier GLOW = art("glow"), SHADOW = art("shadow_item"), PLAIN = art("white");
    // warm light on top, cool shade on the right
    private static final int LIT_TOP = 0xFFF5E3, LIT_LEFT = 0xD2C2BC, LIT_RIGHT = 0x918AA3, LIT_DARK = 0x6A6478;

    private static final class Face {
        float depth;
        int layer, color, rw, rh, u, v, tw, th;
        Identifier tex;
        final Matrix3x2f m = new Matrix3x2f();
    }

    private final List<Face> faces = new ArrayList<>();
    private float originX, originY, half;
    private final Vector3f t0 = new Vector3f(), t1 = new Vector3f(), t2 = new Vector3f(), n = new Vector3f();
    final SpriteWriter sprites = new SpriteWriter();

    private static Identifier art(String name) {
        return Gfx.id("havingablast", "textures/gui/preview/" + name + ".png");
    }

    static Identifier texture(String path) {
        return Gfx.id("minecraft", "textures/" + path + ".png");
    }

    static Identifier block(String name) {
        return texture("block/" + name);
    }

    /** The loop's length in ms with the settings as they are. */
    abstract float period();

    /** Adds this moment of the scene, ms into its loop. Call {@link #camera} first. */
    abstract void scene(float ms);

    /** Why the scene shows something other than the hovered option's effect, or null. */
    String note() {
        return null;
    }

    /** The key the scene presses, or null; and whether it is down now. */
    KeyMapping key(float ms) {
        return null;
    }

    boolean keyDown(float ms) {
        return false;
    }

    /** How much of the stage is faded out at the loop's seam, 0 to 1. */
    float curtain(float ms) {
        return 0;
    }

    private int boxX, boxY;

    /** Block size (half a block's width on screen, GUI px) and where the block-space origin sits in the box. */
    void camera(float halfWidth, float fromCentre, float fromTop) {
        half = halfWidth;
        originX = boxX + W / 2f + fromCentre;
        // the stage steps up to keep the note's line clear
        originY = boxY + fromTop - (note() != null ? 6 : 0);
    }

    static int signature() {
        Config k = Config.get();
        return Objects.hash(Styles.current(), k.visuals, k.intensity, k.maxDebris, k.pops, k.repairAnimation, k.creeperRepair, k.tntRepair, k.bedRepair,
            k.anchorRepair, k.crystalRepair, k.fireballRepair, k.witherRepair, k.repairDelaySeconds, k.repairSpeed);
    }

    @Override
    public void render(Gfx g, Ctx c, int x, int y, int w, int h) {
        float ms = clock(c, signature(), period());
        boxX = x + (w - W) / 2;
        boxY = y;
        backdrop(g);
        faces.clear();
        scene(ms);
        faces.sort(Comparator.<Face>comparingInt(f -> f.layer).thenComparingDouble(f -> f.depth));
        for (Face f : faces) {
            g.push();
            g.mul(f.m);
            g.blit(f.tex, 0, 0, f.u, f.v, Math.abs(f.rw), Math.abs(f.rh), f.rw, f.rh, f.tw, f.th, f.color);
            g.pop();
        }
        float hidden = curtain(ms);
        if (hidden > 0.004f) {
            hidden = Math.min(1, hidden);
            g.rect(x, y + 2, w, h - 4, Skin.argb(Math.round(hidden * 255), Skin.IN_BG & 0xFFFFFF));
            float a = g.alpha;
            g.alpha *= hidden;
            backdrop(g);
            g.alpha = a;
        }
        String note = note();
        if (note != null) {
            // over the smoke, never under it
            g.nextStratum();
            List<String> lines = Rows.wrap(g, note, w - 8, 2);
            int top = y + h - 3 - lines.size() * 10;
            for (int i = 0; i < lines.size(); i++) g.vanilla(lines.get(i), x + (w - g.vanillaWidth(lines.get(i))) / 2, top + i * 10 + 1, 0xFFF0A566, true);
        }
        KeyMapping key = key(ms);
        if (key != null) {
            g.nextStratum();
            g.binding(key, x + w / 2f, y + (note == null ? 126 : 110), c.sz.fs, keyDown(ms));
        }
    }

    private void backdrop(Gfx g) {
        g.pushTranslate(boxX, boxY);
        g.scale(0.5f, 0.5f);
        g.blit(GLOW, 0, 0, 0, 0, W * 2, H * 2, W * 2, H * 2);
        g.pop();
    }

    float screenX(float x, float z) {
        return originX + (x - z) * half;
    }

    float screenY(float x, float y, float z) {
        return originY + (x + z) * half * 0.5f - y * half * 1.25f;
    }

    static float depth(Vector3f p) {
        return p.dot(VIEW);
    }

    /**
     * One textured parallelogram: the texture region (u, v, rw, rh; negative sizes mirror) from the corner {@code o} along
     * {@code a} (the texture's right) and {@code b} (its down), all in block space. Seen from behind it isn't drawn.
     */
    void quad(Identifier tex, int tw, int th, int u, int v, int rw, int rh, Vector3f o, Vector3f a, Vector3f b, int color, int layer, float depth) {
        if (rw == 0 || rh == 0 || color >>> 24 < 3) return;
        float x = screenX(o.x, o.z), y = screenY(o.x, o.y, o.z);
        float ax = screenX(o.x + a.x, o.z + a.z) - x, ay = screenY(o.x + a.x, o.y + a.y, o.z + a.z) - y;
        float bx = screenX(o.x + b.x, o.z + b.z) - x, by = screenY(o.x + b.x, o.y + b.y, o.z + b.z) - y;
        if (ax * by - ay * bx <= 0.01f) return;
        Face f = new Face();
        f.tex = tex;
        f.tw = tw;
        f.th = th;
        f.u = u;
        f.v = v;
        f.rw = rw;
        f.rh = rh;
        int w = Math.abs(rw), h = Math.abs(rh);
        f.m.set(ax / w, ay / w, bx / h, by / h, x, y);
        f.color = color;
        f.layer = layer;
        f.depth = depth;
        faces.add(f);
    }

    /** A block's textures; sides serve all four. */
    record Look(Identifier top, Identifier side, Identifier bottom) {
        static Look all(String name) {
            Identifier t = block(name);
            return new Look(t, t, t);
        }
    }

    /** The unit cube's faces: corner, texture right, texture down (outward normal = down x right). */
    private static final float[][] CUBE = {
        {0, 1, 0, 1, 0, 0, 0, 0, 1}, {0, 1, 1, 1, 0, 0, 0, -1, 0}, {1, 1, 1, 0, 0, -1, 0, -1, 0},
        {1, 1, 0, -1, 0, 0, 0, -1, 0}, {0, 1, 0, 0, 0, 1, 0, -1, 0}, {0, 0, 1, 1, 0, 0, 0, 0, -1}};

    /** A unit cube from (0, 0, 0) under the transform {@code m}, shaded by the way each face points. */
    void cube(Matrix4f m, Look look, float white) {
        float d = depth(m.transformPosition(0.5f, 0.5f, 0.5f, n));
        for (int i = 0; i < 6; i++) {
            float[] c = CUBE[i];
            face(m, i == 0 ? look.top() : i == 5 ? look.bottom() : look.side(), 16, 16, 0, 0, 16, 16,
                c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], white, d);
        }
    }

    /** One face of a model under {@code m}: its corner, its texture's right and down edges, in the model's own units. */
    void face(Matrix4f m, Identifier tex, int tw, int th, int u, int v, int rw, int rh, float ox, float oy, float oz,
        float ax, float ay, float az, float bx, float by, float bz, float white, float depth) {
        Vector3f o = m.transformPosition(ox, oy, oz, new Vector3f());
        Vector3f a = m.transformDirection(ax, ay, az, new Vector3f()), b = m.transformDirection(bx, by, bz, new Vector3f());
        n.set(b).cross(a);
        if (n.lengthSquared() < 1e-12f) return;
        n.normalize();
        quad(tex, tw, th, u, v, rw, rh, o, a, b, shade(n), STANDING, depth);
        if (white > 0.01f) quad(PLAIN, 16, 16, 0, 0, 16, 16, o, a, b, (Math.round(Math.min(1, white) * 255) << 24) | 0xFFFFFF, STANDING, depth);
    }

    private static int shade(Vector3f n) {
        float top = n.y > 0 ? n.y * n.y : 0, left = n.z > 0 ? n.z * n.z : 0, right = n.x > 0 ? n.x * n.x : 0;
        float dark = Math.max(0, 1 - top - left - right);
        int out = 0xFF000000;
        for (int s = 16; s >= 0; s -= 8) {
            float c = top * (LIT_TOP >> s & 255) + left * (LIT_LEFT >> s & 255) + right * (LIT_RIGHT >> s & 255) + dark * (LIT_DARK >> s & 255);
            out |= Math.min(255, Math.round(c)) << s;
        }
        return out;
    }

    /** A camera-facing sprite, {@code size} blocks across. */
    void sprite(Identifier tex, int tw, int th, int u, int v, int rw, int rh, float x, float y, float z, float size, int color) {
        t1.set(RIGHT).mul(size);
        t2.set(UP).mul(-size * Math.abs(rh) / Math.abs(rw));
        t0.set(x, y, z);
        float d = depth(t0);
        t0.sub(t1.x * 0.5f, t1.y * 0.5f, t1.z * 0.5f).sub(t2.x * 0.5f, t2.y * 0.5f, t2.z * 0.5f);
        quad(tex, tw, th, u, v, rw, rh, t0, t1, t2, color, STANDING, d);
    }

    /** A picture facing the player over the stage, {@code size} GUI px square, its middle (x, y) from the box's corner. */
    void overlay(Identifier tex, float x, float y, float size) {
        if (size < 0.5f) return;
        Face f = new Face();
        f.tex = tex;
        f.tw = f.th = f.rw = f.rh = 16;
        f.m.set(size / 16, 0, 0, size / 16, boxX + x - size / 2, boxY + y - size / 2);
        f.color = 0xFFFFFFFF;
        f.layer = STANDING + 1;
        faces.add(f);
    }

    /** A soft contact shadow on the ground at height y, {@code radius} blocks. */
    void shadow(float x, float y, float z, float radius, float alpha) {
        if (alpha <= 0.01f || radius <= 0.02f) return;
        // the picture is a flat ellipse twice as wide as tall: laid along the screen's axes, on the ground
        t1.set(RIGHT).mul(radius * 2.6f);
        t2.set(1, 0, 1).normalize().mul(radius * 2.6f);
        t0.set(x, y + 0.01f, z).sub(t1.x * 0.5f, 0, t1.z * 0.5f).sub(t2.x * 0.5f, 0, t2.z * 0.5f);
        quad(SHADOW, 64, 32, 0, 0, 64, 32, t0, t1, t2, Math.round(Math.min(1, alpha) * 255) << 24 | 0xFFFFFF, SHADOWS, 0);
    }

    /** The mod's own sprite writer, drawing into the stage: the explosion code writes its quads here unchanged. */
    final class SpriteWriter {
        private Identifier tex;
        private int tw, th;
        private final Boom.Writer writer = new Boom.Writer(null, new Matrix4f(), new Vector3f(0, 1, 0), CAMERA, VIEW.x * FAR, VIEW.y * FAR, VIEW.z * FAR) {
            @Override
            void quad(float x, float y, float z, Vector3f a, Vector3f b, float u0, float v0, float u1, float v1, int color, int light) {
                Vector3f centre = new Vector3f((float) (x + cx), (float) (y + cy), (float) (z + cz));
                boolean flat = a.y == 0 && b.y == 0;
                Vector3f o = new Vector3f(centre).sub(a).add(b);
                PvStage.this.quad(tex, tw, th, Math.round(u0 * tw), Math.round(v0 * th), Math.round((u1 - u0) * tw), Math.round((v1 - v0) * th), o,
                    new Vector3f(a).mul(2), new Vector3f(b).mul(-2), color, flat ? GROUND : STANDING, depth(centre));
            }
        };

        /** The writer, bound to this texture for what is drawn next. */
        Boom.Writer on(Identifier texture, float width, float height) {
            tex = texture;
            tw = Math.round(width);
            th = Math.round(height);
            writer.aftermath = 0;
            return writer;
        }

        Boom.Writer sheet() {
            Sprites.type();
            return on(Sprites.SHEET, 256, 768);
        }
    }

    static PoseStack at(double x, double y, double z) {
        PoseStack ps = new PoseStack();
        ps.translate(x, y, z);
        return ps;
    }
}
