# Changelog

## 0.2.20 — 2026-12-22

- Now also runs on Minecraft Java 26.4.1 (Fabric, NeoForge and Forge).
- "Other explosions" repair now covers more modded blasts: rockets and grenades from Timeless and Classics Zero, and the holes Create Big Cannons shots punch through walls (their explosions were covered already).

## 0.2.18 — 2026-12-14

- Now also runs on Minecraft Java 26.4 (Fabric, Quilt, NeoForge and Forge).
- Updated settings screen.

- Fixed: with particle mods (Subtle Effects and similar), the sparks and flames of a lit TNT came from the plain block's place while ours was swelling and hopping. They now come from the top of the block as you see it.

## 0.2.17 — 2026-12-07

- New: an **Other explosions** repair switch (off by default; `/havingablast repair other true`). It covers block-breaking blasts that are none of the listed kinds: other mods' explosions, the Sulfur Cube, and the End dragon respawn spikes. Until now those were never repaired.
- Fixed: a blast the repair doesn't cover, set off inside one it does (a modded bomb a creeper triggers), left its holes inside the repaired crater. They now go back with the crater.
- Fixed: leaving a world kept that world's server in memory until the next world was opened, even with every repair switch off.
- Fixed: the game crashing at startup with Sodium Dynamic Lights on 1.20.1 (Fabric and Forge). That mod replaces how paintings and item frames update, and one of our repair hooks there was required; it now steps aside. With Sodium Dynamic Lights installed, a frame or painting whose wall breaks after the blast drops as in vanilla instead of joining the repair.
- Fixed: the game refusing to start on Fabric and Quilt with an older Fabric Loader, which is common in 1.20.1 and 1.21 modpacks. The mod and its bundled settings library now work with Fabric Loader 0.15.0 or newer on those versions.
- Made the mod safer next to dynamic-light mods (Sodium Dynamic Lights, LambDynamicLights, Cheap Lighting and similar). Each spot's light is now looked up once per frame instead of many times, which avoids stutter in big explosions while those mods are installed. If a light mod ever fails inside that lookup, the explosion effects switch to plain light for the rest of the session instead of crashing the game.
- Forge 1.20.1 and 1.21.1 now carry the same, newer settings screen as every other version.

## 0.2.13 — 2026-12-02

- Fixed: on Minecraft 1.20.1 the **Classic** explosion style showed only the shockwave and flying blocks. The fireball, smoke, sparks and bubbles now show, and so do the sparkler on lit TNT and the little dust puffs.

## 0.2.12 — 2026-12-02

- Fixed: on Minecraft 1.20.1 the explosion's smoke cloud never showed (only the shockwave and flying blocks). It now plays like on the other versions.

## 0.2.11 — 2026-12-01

- Now also runs on Minecraft Java 26.1.2 (Fabric, Quilt, NeoForge and Forge).
- New explosion look, **Smoke Halo**, now the default: a fiery burst, a rising ring of smoke and a dust shockwave across the ground. In the settings you can switch to **Classic** (the earlier cartoon fireball) or **Vanilla** (Minecraft's own cloud). Flying blocks, pops and repair work the same with all three.
- Lit TNT now plays a cartoon fuse: it jumps, hops, rattles and gulps itself bigger, with a sparkler on top, until it bursts.
- New settings screen with a live preview for every option. Open it with the copper golem button in the game menu, or from your mod list.
- Fixed: the Forge and NeoForge files claimed to work on newer game versions than they were made for, and crashed at startup there. They now tell you which version they need.
- Auto repair now works with **Explosion Overhaul: A new level of destruction**: the crater and the glass it shatters come back like any other blast damage.

## 0.2.10 — 2026-11-13

- Now also runs on Minecraft Java 1.20.1 (Fabric, Quilt, NeoForge and Forge) and, on 1.21.1, with NeoForge and Forge as well as Fabric and Quilt. Nothing changes on the other versions.

## 0.2.9 — 2026-11-12

- Now also runs on Minecraft Java 1.21.1, 1.21.4, 1.21.8 and 1.21.11 (Fabric and Quilt), and on 1.21.11 with NeoForge and Forge. Nothing changes on 26.2 and 26.3 except what is listed below.
- Flying pieces cast a faint, soft shadow on the ground (it shrinks and fades with height and follows the Entity Shadows video option).
- Flying blocks on 1.21.x were lit the same on every face; they are now shaded by the way each face points in the world, as on 26.x (a face turned up is bright however the piece tumbled).
- Flying debris take their light from the game's own light lookup, so light added by other mods (Traveler's Lantern) reaches them like it does blocks and entities.
- Fixed the mod's textures and text missing on 1.21.1, 1.21.4 and 1.21.8.

## 0.2.8 (unreleased)

- Now also runs on Minecraft Java 1.21.11 with NeoForge, Forge and Quilt (1.21.11 Fabric was already there).
- Flying debris take their light from the game's own light lookup, so light added by other mods (Traveler's Lantern) reaches them like it does blocks and entities.

## 0.2.7 (unreleased)

- Fixed the mod's textures and text missing on Minecraft Java 1.21.1, 1.21.4 and 1.21.8 (its resource pack metadata was in the 1.21.9 format). Nothing changes on 26.2 and 26.3.

## 0.2.6 (unreleased)

- Now also runs on Minecraft Java 1.21.1, 1.21.4, 1.21.8 and 1.21.11 (Fabric). Nothing changes on 26.2 and 26.3.

## 0.2.5 (unreleased)

- Blocks that pop into their drops no longer leave a smoke puff; they just crumble with their plop. The dust where blocks land and the puff when a repaired block drops in are small again.

## 0.2.4 (unreleased)

- A new, rounder explosion:
  - a big glowing fireball dome that swells up, pales and breaks into puffs;
  - a fiery shockwave ring across the ground;
  - round puffs thrown up into a little mushroom cloud, cooling from yellow through orange and red to grey;
  - white sparks as the fireball fades.
- No more black outlines or pixel art turned to slanted angles; the smoke no longer floats off into the sky, the ring never sweeps under your feet, and in a cave the fireball and smoke fit under the ceiling.
- Fixed: with Fabric API but without Sodium, the flying blocks were invisible (only their poofs showed).

## 0.2.2 (unreleased)

- Repair speed setting: `/havingablast repair speed <25-400>` (percent) and a slider in the settings. 100% is the old speed; 200% rebuilds a 1000-TNT crater (about 27,000 blocks) in about 11 seconds instead of 22.

## 0.2.1 (unreleased)

- The repair animation lands cleanly: no more flickering as blocks drop into place. A block no longer blinks out for a few frames between its fly-in and the real block showing up (a see-through hole), no longer bulges over its neighbours (striped z-fighting) or bares their edges as it settles (thin lines along walls and floors). It lands with one short squash instead of a bouncy wobble.

## 0.2.0 (unreleased)

- Item frames (with their item and rotation), glow item frames, paintings and armor stands (with their equipment) come back with a repair instead of dropping. They hang back up with a puff once the wall is in. One whose spot a player built over drops as usual.
- Repair for more blasts, each with its own toggle (all off by default): beds, respawn anchors, end crystals, ghast fireballs and the wither (its spawn blast, its skulls and the blocks it breaks when hurt). The bed, anchor or crystal that exploded is used up, like TNT. `/havingablast repair bed|anchor|crystal|fireball|wither <true|false>`.
- Fire a repairing blast starts (a bed, an anchor, a fireball) is put out by the repair, and what it burned comes back.
- Fixed: a crater floor that fire had stood on (after a bed or fireball blast) wasn't rebuilt.

## 0.1.0 (unreleased)

First build.

- Cartoon explosions for TNT, creepers and every other block-breaking blast, drawn on the client (works on any server):
  - an anticipation beat: primed TNT pumps through its last ticks and holds until the server's bang; the creeper's swell is pushed further;
  - a star impact flash, a layered pixel-art fireball that cools into a smoke column and breaks apart, spark streaks, a ground shockwave with a dust skirt, embers;
  - the blasted blocks burst out as mixed-size debris in a ripple from the centre, tumble on real arcs, squash and bounce where they land, and pop one after another into their drops (the real item drops stay hidden until then);
  - grass, podzol, mycelium, paths and farmland fly as dirt (scorched), except some pieces from the crater's rim;
  - the crater's rim jiggles; dust puffs where debris land hard;
  - under water: bubbles, no fire;
  - attached blocks (torches, doors, signs) fly with the blast; blocks a player mines or a piston moves nearby are left alone;
  - smoke and dust never cover your view up close; pieces that fall into the void just drop out of sight.
- Creeper and TNT auto repair (server side, both off by default): after a delay the blast rebuilds itself, bottom row first, with no dropped items and no duplication, surviving restarts and unloaded chunks. Players' own blocks in the hole are never overwritten. `/havingablast repair creeper|tnt <true|false>`, `delay <seconds>`, `status`, `now`.
- Repair animation on clients with the mod: blocks hop back out of the ground into their slots.
- Settings screen (Mod Menu on Fabric, the mods list on NeoForge and Forge) and `config/havingablast.json`: cartoon explosions on/off, intensity, most debris at once, pops, repair animation, creeper and TNT repair, repair delay.
- Works with Sodium, Iris shaders and Explosive Enhancement (its puff is used when it's installed).
- Mod icon (shown in Mod Menu and the NeoForge/Forge mods list).
