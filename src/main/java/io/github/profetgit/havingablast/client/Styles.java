package io.github.profetgit.havingablast.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.havingablast.Config;
import io.github.profetgit.havingablast.HavingABlast;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//? if <26.4
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Explosion styles other than the classic one: a hand-animated pixel flipbook per blast (dev/art/explosions, exported
 * by export.py), drawn as one upright billboard standing on the ground at the blast and turning only around the
 * vertical axis. The art is 10 px per block at a TNT's size and scales with the blast like the classic effect.
 */
public final class Styles {
    /** The first is the default; "classic" is the mod's cartoon fireball, "vanilla" Minecraft's own explosion cloud. */
    public static final String[] IDS = {"halo", "classic", "vanilla"};
    public static final String[] NAMES = {"Smoke Halo", "Classic", "Vanilla"};
    /** -Dhavingablast.style=<id>: overrides the config (test runs). */
    static final String FORCED = System.getProperty("havingablast.style", "");
    private static final Map<String, Sheet> SHEETS = new HashMap<>();

    private Styles() {
    }

    static final class Sheet {
        /** The textures behind the render types (the settings previews draw them in the GUI). */
        Identifier tex, topTex, waveTex, puffTex;
        RenderType type;
        int w, h, cols;
        float texW, texH, ax, ay, ppb, glow, top, total;
        float[] start;
        // the view from above (null: this style has none)
        RenderType topType;
        int tw, th, tcols;
        float topTexW, topTexH, tax, tay;
        float[] lift;
        // the shockwave on the ground (null: this style has none)
        RenderType waveType;
        int ww, wh, wcols;
        float waveTexW, waveTexH, wax, way;
        float[] waveStart, reach;
        // the dust puffs rolling along the shockwave's front (null: a flat wave only)
        RenderType puffType;
        int pw, ph, pcols, variants, stages;
        float puffTexW, puffTexH;
    }

    public static int index(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }

    static String current() {
        String s = FORCED.isEmpty() ? Config.get().style : FORCED;
        // an id this version doesn't have (a dropped style) is the default look
        return IDS[index(s)];
    }

    /** True when the mod leaves Minecraft's own explosion particles in place and draws no blast of its own. */
    static boolean vanilla() {
        return "vanilla".equals(current());
    }

    /** The flipbook of the chosen style, or null for the other styles (or when the style's files are missing). */
    static Sheet sheet() {
        String id = current();
        if ("classic".equals(id) || "vanilla".equals(id)) return null;
        if (!SHEETS.containsKey(id)) SHEETS.put(id, load(id));
        return SHEETS.get(id);
    }

    /** True when a flipbook style replaces the classic fireball, ring, mushroom, sparks and embers. */
    static boolean active() {
        return sheet() != null;
    }

    private static Sheet load(String id) {
        String base = "/assets/havingablast/textures/fx/style_" + id;
        try (InputStream png = Styles.class.getResourceAsStream(base + ".png"); InputStream js = Styles.class.getResourceAsStream(base + ".json")) {
            if (png == null || js == null) throw new IllegalStateException("missing " + base);
            JsonObject o = JsonParser.parseReader(new InputStreamReader(js, StandardCharsets.UTF_8)).getAsJsonObject();
            Sheet s = new Sheet();
            s.w = o.get("w").getAsInt();
            s.h = o.get("h").getAsInt();
            s.cols = o.get("cols").getAsInt();
            JsonArray ticks = o.getAsJsonArray("ticks"), anchor = o.getAsJsonArray("anchor");
            s.start = new float[ticks.size() + 1];
            for (int i = 0; i < ticks.size(); i++) s.start[i + 1] = s.start[i] + ticks.get(i).getAsFloat();
            s.total = s.start[ticks.size()];
            s.ax = anchor.get(0).getAsFloat();
            s.ay = anchor.get(1).getAsFloat();
            s.ppb = o.get("ppb").getAsFloat();
            s.glow = o.get("glow").getAsFloat();
            s.top = o.has("top") ? o.get("top").getAsFloat() : 0;
            NativeImage img = NativeImage.read(png);
            s.texW = img.getWidth();
            s.texH = img.getHeight();
            s.tex = id("fx/style_" + id);
            s.type = texture(s.tex, img);
            if (o.has("above")) loadAbove(s, id, base, o.getAsJsonObject("above"));
            if (o.has("wave")) loadWave(s, id, base, o.getAsJsonObject("wave"));
            if (o.has("puff")) loadPuff(s, id, base, o.getAsJsonObject("puff"));
            return s;
        } catch (Exception e) {
            HavingABlast.LOG.error("Having a Blast: cannot load explosion style {}, using the classic one", id, e);
            return null;
        }
    }

    private static void loadAbove(Sheet s, String id, String base, JsonObject o) throws Exception {
        try (InputStream png = Styles.class.getResourceAsStream(base + "_top.png")) {
            if (png == null) throw new IllegalStateException("missing " + base + "_top.png");
            s.tw = o.get("w").getAsInt();
            s.th = o.get("h").getAsInt();
            s.tcols = o.get("cols").getAsInt();
            s.tax = o.getAsJsonArray("anchor").get(0).getAsFloat();
            s.tay = o.getAsJsonArray("anchor").get(1).getAsFloat();
            JsonArray lift = o.getAsJsonArray("lift");
            s.lift = new float[lift.size()];
            for (int i = 0; i < lift.size(); i++) s.lift[i] = lift.get(i).getAsFloat();
            NativeImage img = NativeImage.read(png);
            s.topTexW = img.getWidth();
            s.topTexH = img.getHeight();
            s.topTex = id("fx/style_" + id + "_top");
            s.topType = texture(s.topTex, img);
        }
    }

    private static void loadWave(Sheet s, String id, String base, JsonObject o) throws Exception {
        try (InputStream png = Styles.class.getResourceAsStream(base + "_wave.png")) {
            if (png == null) throw new IllegalStateException("missing " + base + "_wave.png");
            s.ww = o.get("w").getAsInt();
            s.wh = o.get("h").getAsInt();
            s.wcols = o.get("cols").getAsInt();
            s.wax = o.getAsJsonArray("anchor").get(0).getAsFloat();
            s.way = o.getAsJsonArray("anchor").get(1).getAsFloat();
            JsonArray ticks = o.getAsJsonArray("ticks"), reach = o.getAsJsonArray("reach");
            s.waveStart = new float[ticks.size() + 1];
            for (int i = 0; i < ticks.size(); i++) s.waveStart[i + 1] = s.waveStart[i] + ticks.get(i).getAsFloat();
            s.reach = new float[reach.size()];
            for (int i = 0; i < reach.size(); i++) s.reach[i] = reach.get(i).getAsFloat();
            NativeImage img = NativeImage.read(png);
            s.waveTexW = img.getWidth();
            s.waveTexH = img.getHeight();
            s.waveTex = id("fx/style_" + id + "_wave");
            s.waveType = texture(s.waveTex, img);
        }
    }

    private static void loadPuff(Sheet s, String id, String base, JsonObject o) throws Exception {
        try (InputStream png = Styles.class.getResourceAsStream(base + "_puff.png")) {
            if (png == null) throw new IllegalStateException("missing " + base + "_puff.png");
            s.pw = o.get("w").getAsInt();
            s.ph = o.get("h").getAsInt();
            s.pcols = o.get("cols").getAsInt();
            s.variants = o.get("variants").getAsInt();
            s.stages = o.get("stages").getAsInt();
            NativeImage img = NativeImage.read(png);
            s.puffTexW = img.getWidth();
            s.puffTexH = img.getHeight();
            s.puffTex = id("fx/style_" + id + "_puff");
            s.puffType = texture(s.puffTex, img);
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("havingablast", path);
    }

    private static RenderType texture(Identifier tex, NativeImage img) {
        //? if <26.4 {
        Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(() -> "havingablast fx", img));
        //?} else {
        /*try (img) { Minecraft.getInstance().getTextureManager().registerProvider(tex, new net.minecraft.client.renderer.texture.ExternalTextureProvider(net.minecraft.client.renderer.texture.TextureResources.from2dImage(() -> "havingablast fx", img))); }
        *///?}
        return RenderTypes.entityCutout(tex);
    }

    /** The frame showing at tick t, given each frame's start tick (and the end of the last one). */
    static int frame(float[] start, float t) {
        int f = 0;
        while (f + 1 < start.length - 1 && start[f + 1] <= t) f++;
        return f;
    }

    /** Looking down on a blast steeper than this (degrees) draws the view from above; below the second, the side view again. */
    private static final float ABOVE = 44, BACK = 38;
    /** The side view leans back toward a camera that looks down on it, by up to this much (degrees). */
    private static final float MAX_LEAN = 30;

    private static boolean drawable(Sheet s, Blast b, float now, double cx, double cy, double cz) {
        if (Float.isNaN(b.t0) || b.fx == null || b.fx.water) return false;
        float t = now - b.t0;
        return t >= 0 && t < s.total && b.center.distanceToSqr(cx, cy, cz) <= 192 * 192;
    }

    private static double ground(Blast b) {
        return b.fx.ground ? b.fx.groundY : b.center.y - 0.5;
    }

    /** How steeply the camera looks down on the blast, in degrees (negative from below). */
    private static float elevation(Blast b, double cx, double cy, double cz) {
        double dx = b.center.x - cx, dz = b.center.z - cz;
        return (float) Math.toDegrees(Math.atan2(cy - ground(b) - 1.5, Math.sqrt(dx * dx + dz * dz)));
    }

    /** Submits every live blast's flipbook frame, one geometry batch per view (under water the classic bubbles stay). */
    static void submit(float now, Quaternionf rot, double cx, double cy, double cz, PoseStack ps, SubmitNodeCollector c, ClientLevel level) {
        Sheet s = sheet();
        if (s == null) return;
        boolean side = false, above = false;
        for (Blast b : Blasts.blasts) {
            if (!drawable(s, b, now, cx, cy, cz)) continue;
            // two thresholds, so a camera hovering at the edge doesn't swap pictures back and forth
            b.fromAbove = s.topType != null && elevation(b, cx, cy, cz) > (b.fromAbove ? BACK : ABOVE);
            if (b.fromAbove) above = true;
            else side = true;
        }
        if (s.waveType != null) wave(s, now, rot, cx, cy, cz, ps, c, level);
        if (side) batch(s, false, now, rot, cx, cy, cz, ps, c, level);
        if (above) batch(s, true, now, rot, cx, cy, cz, ps, c, level);
    }

    /** Directions probed around a blast, and how many must be clear for it to throw a shockwave. */
    private static final int PROBES = 16, OPEN = 12;

    /**
     * Whether the blast has room for a shockwave: between 4 and 8 blocks out, a block above the ground, most directions
     * are clear. In a tunnel or a room the flat wave ran through the walls. Read once, at the blast's first frame.
     */
    private static boolean open(Blast b, ClientLevel level) {
        if (b.open == 0) {
            int clear = 0;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int i = 0; i < PROBES; i++) {
                double angle = i * Math.PI * 2 / PROBES;
                boolean hit = false;
                for (double d = 4; d <= 8 && !hit; d += 0.8) {
                    p.set(b.center.x + Math.cos(angle) * d, b.fx.groundY + 1.2, b.center.z + Math.sin(angle) * d);
                    hit = !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
                }
                if (!hit) clear++;
            }
            b.open = (byte) (clear >= OPEN ? 1 : -1);
        }
        return b.open > 0;
    }

    private static boolean waving(Sheet s, Blast b, float now, double cx, double cy, double cz, ClientLevel level) {
        return drawable(s, b, now, cx, cy, cz) && b.fx.ground && now - b.t0 < s.waveStart[s.waveStart.length - 1] && open(b, level);
    }

    /** The shockwave's pixel size in blocks at frame f: it never comes closer than 2.5 blocks to the camera. */
    private static float wavePixel(Sheet s, Blast b, int f, double cx, double cy, double cz) {
        float px = Boom.scale(b) * 0.75f / s.ppb;
        double height = cy - b.fx.groundY;
        if (height * height >= 6.25) return px;
        float room = (float) (Math.hypot(b.center.x - cx, b.center.z - cz) - Math.sqrt(6.25 - height * height));
        float reach = s.reach[f] * px;
        return reach > room ? px * Math.max(0, room) / reach : px;
    }

    /** Lit by the blast for a moment, then by the place: a pale ring glowing in a dark cave looked like paper. */
    private static int waveLight(Blast b, float t, ClientLevel level) {
        int raw = DebrisRenderer.lightAt(level, b.center.x, b.center.y + 1, b.center.z);
        int lit = Math.max(LightCoordsUtil.block(raw), 6);
        return LightCoordsUtil.withBlock(raw, Math.round(15 + (lit - 15) * Boom.smooth((t - 1.25f) / 5f)));
    }

    /** The shockwave: a picture flat on the ground racing out from the blast, and the dust standing up along its front. */
    private static void wave(Sheet s, float now, Quaternionf rot, double cx, double cy, double cz, PoseStack ps, SubmitNodeCollector c, ClientLevel level) {
        boolean any = false;
        for (Blast b : Blasts.blasts) if (waving(s, b, now, cx, cy, cz, level)) any = true;
        if (!any) return;
        Compat.geometry(c, ps, s.waveType, (pose, vc) -> {
            long n0 = System.nanoTime();
            Boom.Writer w = new Boom.Writer(vc, pose.pose(), pose.transformNormal(0, 1, 0, new Vector3f()), rot, cx, cy, cz);
            for (Blast bl : Blasts.blasts) {
                // torn pieces lying flat read as paper scraps (sooner from a low view): the puffs carry the front on alone
                if (waving(s, bl, now, cx, cy, cz, level)) flat(w, s, bl, now - bl.t0, level);
            }
            DebrisRenderer.spentNanos += System.nanoTime() - n0;
        });
        if (s.puffType == null) return;
        Compat.geometry(c, ps, s.puffType, (pose, vc) -> {
            long n0 = System.nanoTime();
            Boom.Writer w = new Boom.Writer(vc, pose.pose(), pose.transformNormal(0, 1, 0, new Vector3f()), rot, cx, cy, cz);
            int left = MAX_PUFFED;
            for (Blast bl : Blasts.blasts)
                if (left > 0 && drawable(s, bl, now, cx, cy, cz) && bl.fx.ground && now - bl.t0 < PUFFS_GONE && open(bl, level)) {
                    puffs(w, s, bl, now - bl.t0, level);
                    left--;
                }
            DebrisRenderer.spentNanos += System.nanoTime() - n0;
        });
    }

    /** The flat picture of one shockwave at tick t, if it still shows. */
    static void flat(Boom.Writer w, Sheet s, Blast bl, float t, ClientLevel level) {
        if (s.puffType != null && t >= (bl.fromAbove ? FLAT_FROM_ABOVE : FLAT_FROM_SIDE)) return;
        int f = frame(s.waveStart, t);
        float px = wavePixel(s, bl, f, w.cx, w.cy, w.cz);
        if (px <= 0) return;
        Vector3f a = new Vector3f(s.ww * px * 0.5f, 0, 0), b = new Vector3f(0, 0, -s.wh * px * 0.5f);
        float u0 = (f % s.wcols) * s.ww / s.waveTexW, v0 = (f / s.wcols) * s.wh / s.waveTexH;
        float x = (float) (bl.center.x - w.cx) + (s.ww * 0.5f - s.wax) * px, z = (float) (bl.center.z - w.cz) + (s.wh * 0.5f - s.way) * px;
        w.quad(x, (float) (bl.fx.groundY + 0.02 - w.cy), z, a, b, u0, v0, u0 + s.ww / s.waveTexW, v0 + s.wh / s.waveTexH, Boom.WHITE,
            waveLight(bl, t, level));
    }

    /** Dust puffs along one shockwave, blasts that get them at once, and the latest tick any of them lives to. */
    private static final int PUFFS = 34, MAX_PUFFED = 24;
    static final float PUFFS_GONE = 8.75f, FLAT_FROM_SIDE = 2.5f, FLAT_FROM_ABOVE = 4.4f;

    /** The wave's front at tick t (px of the wave picture), growing smoothly between its drawings and never shrinking. */
    private static float front(Sheet s, float t) {
        float before = 0, at = 0;
        for (int i = 0; i < s.reach.length && s.waveStart[i] <= t; i++) {
            before = s.waveStart[i];
            at = Math.max(at, s.reach[i]);
        }
        int next = frame(s.waveStart, t) + 1;
        if (next >= s.reach.length || s.reach[next] <= at) return at;
        float u = Math.min(1, (t - before) / (s.waveStart[next] - before));
        return at + (s.reach[next] - at) * u;
    }

    private static float random(long seed, int i, int n) {
        long x = (seed + i * 0x9E3779B97F4A7C15L + n * 0xC2B2AE3D27D4EB4FL) * 0xBF58476D1CE4E5B9L;
        return ((x ^ (x >>> 31)) >>> 40) / (float) (1 << 24);
    }

    /**
     * Round dust puffs riding the wave's front, each its own size, place and short life, so the front rolls and thins
     * out instead of switching off.
     */
    static void puffs(Boom.Writer w, Sheet s, Blast bl, float t, ClientLevel level) {
        float px = wavePixel(s, bl, frame(s.waveStart, Math.min(t, s.waveStart[s.waveStart.length - 1] - 0.01f)), w.cx, w.cy, w.cz);
        float radius = front(s, t) * px;
        if (radius <= 0) return;
        int light = waveLight(bl, t, level);
        float size = s.ph * Boom.scale(bl) * 0.75f / s.ppb;
        Vector3f a = new Vector3f(), b = new Vector3f();
        for (int i = 0; i < PUFFS; i++) {
            float born = 0.5f + random(bl.seed, i, 0), life = 3.5f + random(bl.seed, i, 1) * 3.75f;
            float u = (t - born) / life;
            if (u < 0 || u >= 1) continue;
            double angle = (i + random(bl.seed, i, 2) * 0.8f) * Math.PI * 2 / PUFFS;
            float r = radius * (0.82f + 0.2f * random(bl.seed, i, 3));
            double x = bl.center.x + Math.cos(angle) * r, z = bl.center.z + Math.sin(angle) * r;
            // sunk a little into the ground, then lifting as it comes apart
            double y = bl.fx.groundY + size * (0.36f + 0.22f * u * u);
            float k = w.nearFade(x, y, z);
            if (k <= 0) continue;
            int stage = Math.min(s.stages - 1, (int) (u * s.stages));
            int variant = (int) (random(bl.seed, i, 4) * s.variants) % s.variants;
            float u0 = ((stage % s.pcols) * s.pw * s.variants + variant * s.pw) / s.puffTexW, v0 = (stage / s.pcols) * s.ph / s.puffTexH;
            float u1 = u0 + s.pw / s.puffTexW, v1 = v0 + s.ph / s.puffTexH;
            if (random(bl.seed, i, 5) < 0.25f) {
                float swap = u0;
                u0 = u1;
                u1 = swap;
            }
            a.set(w.right).mul(size * 0.5f * k);
            b.set(w.up).mul(size * 0.5f * k);
            w.quad((float) (x - w.cx), (float) (y - w.cy), (float) (z - w.cz), a, b, u0, v0, u1, v1, Boom.WHITE, light);
        }
    }

    private static void batch(Sheet s, boolean above, float now, Quaternionf rot, double cx, double cy, double cz, PoseStack ps, SubmitNodeCollector c, ClientLevel level) {
        Compat.geometry(c, ps, above ? s.topType : s.type, (pose, vc) -> {
            long n0 = System.nanoTime();
            Boom.Writer w = new Boom.Writer(vc, pose.pose(), pose.transformNormal(0, 1, 0, new Vector3f()), rot, cx, cy, cz);
            for (Blast bl : Blasts.blasts) {
                if (bl.fromAbove != above || !drawable(s, bl, now, cx, cy, cz)) continue;
                picture(w, s, bl, now - bl.t0, above, level);
            }
            DebrisRenderer.spentNanos += System.nanoTime() - n0;
        });
    }

    /** One blast's flipbook picture at tick t. */
    static void picture(Boom.Writer w, Sheet s, Blast bl, float t, boolean above, ClientLevel level) {
        int raw = DebrisRenderer.lightAt(level, bl.center.x, bl.center.y + 1, bl.center.z);
        int lit = Math.max(LightCoordsUtil.block(raw), 6);
        int light = t < s.glow ? LightCoordsUtil.FULL_BRIGHT
            : LightCoordsUtil.withBlock(raw, Math.round(15 + (lit - 15) * Boom.smooth((t - s.glow) / 6f)));
        // 10 px per block at a TNT's size (Boom.scale 4/3 at 100 %), growing and shrinking with the blast
        float px = Boom.scale(bl) * 0.75f / s.ppb;
        // under a low ceiling the whole picture shrinks until its highest drawn row fits (the classic dome does too)
        double room = Boom.ceiling(bl.fx, bl, t, level) - 0.1 - ground(bl);
        if (above) fromAbove(w, s, bl, frame(s.start, t), px, room, light);
        else fromSide(w, s, bl, frame(s.start, t), px, room, light);
    }

    /** One upright picture standing on the ground, turned around the vertical axis, leaning back when looked down on. */
    private static void fromSide(Boom.Writer w, Sheet s, Blast bl, int f, float px, double room, int light) {
        Vector3f side = new Vector3f(w.right.x, 0, w.right.z);
        if (side.lengthSquared() < 1e-6f) side.set(1, 0, 0);
        side.normalize();
        Vector3f away = new Vector3f((float) (bl.center.x - w.cx), 0, (float) (bl.center.z - w.cz));
        if (away.lengthSquared() < 1e-6f) away.set(0, 0, 1);
        away.normalize();
        double lean = s.topType == null ? 0 : Math.toRadians(Math.max(0, Math.min(MAX_LEAN, elevation(bl, w.cx, w.cy, w.cz) - 12)));
        Vector3f rise = new Vector3f(away).mul((float) Math.sin(lean)).add(0, (float) Math.cos(lean), 0);
        float alongSide = (s.w * 0.5f - s.ax) * px, up = (s.ay - s.h * 0.5f) * px;
        double gy = ground(bl);
        float k = w.nearFade(bl.center.x + side.x * alongSide + rise.x * up, gy + rise.y * up, bl.center.z + side.z * alongSide + rise.z * up);
        if (k <= 0) return;
        float high = (s.ay - s.top) * px * k * rise.y;
        if (high > room) k *= (float) Math.max(0.3, room / high);
        double ox = bl.center.x + (side.x * alongSide + rise.x * up) * k;
        double oy = gy + rise.y * up * k;
        double oz = bl.center.z + (side.z * alongSide + rise.z * up) * k;
        Vector3f a = new Vector3f(side).mul(s.w * px * 0.5f * k);
        Vector3f b = rise.mul(s.h * px * 0.5f * k);
        float u0 = (f % s.cols) * s.w / s.texW, v0 = (f / s.cols) * s.h / s.texH;
        float lift = 0.5f;
        w.quad((float) (ox - w.cx) + w.toCam.x * lift, (float) (oy - w.cy) + w.toCam.y * lift, (float) (oz - w.cz) + w.toCam.z * lift,
            a, b, u0, v0, u0 + s.w / s.texW, v0 + s.h / s.texH, Boom.WHITE, light);
    }

    /**
     * The view from above: a picture lying at the height of the side frame's middle, tipped halfway toward the camera.
     * Its top points the way the camera faces, so the painted light stays upper left on screen like every other sprite.
     */
    private static void fromAbove(Boom.Writer w, Sheet s, Blast bl, int f, float px, double room, int light) {
        double y = ground(bl) + Math.max(0.3, Math.min(s.lift[f] * px, room));
        float k = w.nearFade(bl.center.x, y, bl.center.z);
        if (k <= 0) return;
        Vector3f n = new Vector3f((float) (w.cx - bl.center.x), (float) (w.cy - y), (float) (w.cz - bl.center.z)).normalize().add(0, 1, 0).normalize();
        Quaternionf tip = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), n);
        Vector3f side = new Vector3f(w.right.x, 0, w.right.z);
        if (side.lengthSquared() < 1e-6f) side.set(1, 0, 0);
        side.normalize();
        Vector3f ahead = new Vector3f(side.z, 0, -side.x);
        Vector3f a = tip.transform(new Vector3f(side).mul(s.tw * px * 0.5f * k));
        Vector3f b = tip.transform(ahead.mul(s.th * px * 0.5f * k));
        float alongA = (s.tw * 0.5f - s.tax) / (s.tw * 0.5f), alongB = (s.tay - s.th * 0.5f) / (s.th * 0.5f);
        float u0 = (f % s.tcols) * s.tw / s.topTexW, v0 = (f / s.tcols) * s.th / s.topTexH;
        w.quad((float) (bl.center.x - w.cx) + a.x * alongA + b.x * alongB, (float) (y - w.cy) + a.y * alongA + b.y * alongB,
            (float) (bl.center.z - w.cz) + a.z * alongA + b.z * alongB, a, b, u0, v0, u0 + s.tw / s.topTexW, v0 + s.th / s.topTexH, Boom.WHITE, light);
    }
}
