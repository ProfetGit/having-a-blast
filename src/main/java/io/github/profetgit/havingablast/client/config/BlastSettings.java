package io.github.profetgit.havingablast.client.config;

import io.github.profetgit.havingablast.Config;
import io.github.profetgit.havingablast.HavingABlast;
import io.github.profetgit.havingablast.client.PvScene;
import io.github.profetgit.havingablast.client.Styles;
import io.github.profetgit.profetsettings.ModDef;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.profetsettings.Setting;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Having a Blast on the shared Profet screen (tools/ProfetSettings). Every value is read live from the config, so a
 * change shows at the next explosion. Labels are plain English, like the old one-page screen. The repair settings apply
 * in singleplayer and on a server this client hosts; on a dedicated server an operator uses /havingablast repair.
 */
public final class BlastSettings {
    private BlastSettings() {
    }

    private static Setting bool(String k, String label, String desc, Function<Config, Boolean> get, BiConsumer<Config, Boolean> set) {
        return Setting.bool(k, label, desc, () -> get.apply(Config.get()), v -> set.accept(Config.get(), v), get.apply(new Config()));
    }

    private static Setting range(String k, String label, String desc, int min, int max, Function<Config, Integer> get, BiConsumer<Config, Integer> set) {
        return Setting.range(k, label, desc, min, max, () -> get.apply(Config.get()), v -> set.accept(Config.get(), v), get.apply(new Config()));
    }

    /** What a mod list's config button opens: the shared screen with this mod selected. */
    public static net.minecraft.client.gui.screens.Screen screen(net.minecraft.client.gui.screens.Screen parent) {
        return ProfetSettings.screen(parent, HavingABlast.MOD_ID);
    }

    public static ModDef create() {
        ModDef m = new ModDef(HavingABlast.MOD_ID, "Having a Blast", "Blast", ProfetSettings.modVersion(HavingABlast.MOD_ID),
            "Cartoon explosions and blast repair", HavingABlast.MOD_ID + ":icon.png")
            .issues("ProfetGit/having-a-blast");
        m.onChange = Config::save;
        m.group("Explosions",
            Setting.choice("style", "Explosion style", "How the blast itself looks; Vanilla is Minecraft's own cloud. Debris, pops and repair are the same in every style.",
                Styles.NAMES, () -> Styles.index(Config.get().style), i -> Config.get().style = Styles.IDS[i], Styles.index(new Config().style)).preview("style"),
            bool("visuals", "Cartoon explosions", "Debris, the blast and pops. Off: everything as in Minecraft, nothing flies.", c -> c.visuals, (c, v) -> c.visuals = v).preview("visuals"),
            range("intensity", "Intensity", "How big the show is: launch power and the size of the blast.", 50, 150, c -> c.intensity, (c, v) -> c.intensity = v)
                .format(v -> v + "%").preview("intensity"),
            bool("pops", "Debris pop into drops", "Off: debris shrink away quietly, no poof or sound.", c -> c.pops, (c, v) -> c.pops = v).preview("pops"),
            range("maxDebris", "Most debris at once", "Beyond this, blasted blocks only crumble into particles.", 100, 4000, c -> c.maxDebris, (c, v) -> c.maxDebris = v).preview("debris"),
            bool("repairAnimation", "Repair animation", "Repaired blocks fly back into place. Off: they just reappear.", c -> c.repairAnimation,
                (c, v) -> c.repairAnimation = v).preview("animation"));
        m.group("Auto repair (singleplayer)",
            bool("creeperRepair", "Creeper blasts repair", "Creeper explosions rebuild themselves after the delay.", c -> c.creeperRepair, (c, v) -> c.creeperRepair = v).preview("repair.creeper"),
            bool("tntRepair", "TNT blasts repair", "TNT and TNT minecart explosions rebuild themselves. Off by default: TNT is often used on purpose.",
                c -> c.tntRepair, (c, v) -> c.tntRepair = v).preview("repair.tnt"),
            bool("bedRepair", "Bed blasts repair", "Beds exploding in the Nether or the End. The bed itself is used up.", c -> c.bedRepair, (c, v) -> c.bedRepair = v).preview("repair.bed"),
            bool("anchorRepair", "Anchor blasts repair", "Respawn anchors exploding outside the Nether. The anchor itself is used up.", c -> c.anchorRepair,
                (c, v) -> c.anchorRepair = v).preview("repair.anchor"),
            bool("crystalRepair", "Crystal blasts repair", "End crystal explosions. The crystal itself is used up.", c -> c.crystalRepair, (c, v) -> c.crystalRepair = v).preview("repair.crystal"),
            bool("fireballRepair", "Fireball blasts repair", "Ghast fireballs, and the fire they start.", c -> c.fireballRepair, (c, v) -> c.fireballRepair = v).preview("repair.fireball"),
            bool("witherRepair", "Wither damage repairs", "The wither's spawn blast, its skulls and the blocks it breaks when hurt.", c -> c.witherRepair,
                (c, v) -> c.witherRepair = v).preview("repair.skull"),
            bool("otherRepair", "Other explosions repair", "Explosions from other mods and anything not listed above.", c -> c.otherRepair, (c, v) -> c.otherRepair = v).preview("repair.other"),
            range("repairDelaySeconds", "Repair delay", "Seconds from the blast until the rebuild starts.", 1, 300, c -> c.repairDelaySeconds,
                (c, v) -> c.repairDelaySeconds = v).format(v -> v + " s").preview("delay"),
            range("repairSpeed", "Repair speed", "How fast the hole rebuilds. 100%: a small hole in about 2 s.", 25, 400, c -> c.repairSpeed, (c, v) -> c.repairSpeed = v)
                .format(v -> v + "%").preview("speed"));
        PvScene.register(m);
        return m;
    }
}
