![Having a Blast](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/banner.webp)

<p align="center">
<a href="https://github.com/ProfetGit"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/buttons/github.webp" alt="GitHub" width="23.96%"></a>
<a href="https://ko-fi.com/profetgit"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/buttons/kofi.webp" alt="Ko-fi" width="23.96%"></a>
</p>

**One boom, bouncy blocks.** Having a Blast turns every explosion into a cartoon: the blasted blocks burst out as real blocks, fly, bounce and pop into their drops. And if you want, creeper holes fix themselves. For Minecraft 26.1.2, 26.2 and 26.3 on Fabric, Quilt, NeoForge and Forge, and for 1.20.1, 1.21.1 and 1.21.11 on all four, plus 1.21.4 and 1.21.8 on Fabric and Quilt. Install it on your client for the show, on a server for the auto repair, or on both.

![Features](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-features.webp)

- **Cartoon explosions, in your style.** **Smoke Halo** (default): a fiery burst, a rising ring of smoke and a dust shockwave across the ground. **Classic**: a glowing pixel-art fireball dome, a fiery shockwave ring, a little mushroom cloud and flying sparks. Or **Vanilla**: Minecraft's own cloud. The flying blocks and the repair work with all three.
- **Blocks you can follow.** The blasted blocks fly out on real arcs, tumble, squash and bounce where they land, then pop one after another into their drops.
- **Wind-up.** Lit TNT plays a cartoon fuse: it hops, rattles and gulps itself bigger with a sparkler on top. Creepers swell further.
- **Live previews.** Every setting shows what it does, right in the settings screen.
- **Auto repair** for creeper, TNT, bed, respawn anchor, end crystal, ghast fireball and wither blasts. Each has its own switch, and all are off by default. After a delay the hole rebuilds itself, bottom row first, with the blocks hopping back out of the ground.
- **Nothing lost, nothing duplicated.** Blocks that will be repaired drop nothing, chests keep their contents, item frames, paintings and armor stands come back items and all, and a block you placed in the hole is never overwritten.
- **Works on any server.** The visuals are client-side, so they show on vanilla servers and Realms too.
- **Light.** Built for 60 fps and above, even with a hundred TNT going off at once.

Explosion look closely modelled on [Explosive Enhancement](https://github.com/Superkat32/Explosive-Enhancement) by Superkat32.

![One TNT: every block takes flight. Blown up? It rebuilds itself.](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/clips/showcase.webp)

![How to use](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-how-to-use.webp)

Just blow something up. The cartoon explosions are on from the start. To turn on auto repair, open the settings (singleplayer) or use `/havingablast repair` (servers).

![Settings](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-settings.webp)

Open them with the copper golem button in the game menu, in Mod Menu (Fabric, Quilt) or the Mods list (NeoForge, Forge), and hover an option to see its preview: explosion style, cartoon explosions on or off, intensity, pops, the most debris at once, the repair animation, one repair switch per explosion type, the repair delay (30 seconds by default) and the repair speed. They're saved in `config/havingablast.json`.

![Commands](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-commands.webp)

For operators, on a server with the mod:

- `/havingablast repair <creeper|tnt|bed|anchor|crystal|fireball|wither> [true|false]`: turn repair on or off for one explosion type.
- `/havingablast repair delay [seconds]`: how long after the blast the rebuild starts.
- `/havingablast repair speed [percent]`: how fast the hole rebuilds (25 to 400, default 100).
- `/havingablast repair status`: what's switched on and how many blocks are waiting.
- `/havingablast repair now`: rebuild everything that's waiting right away.

![Compatibility](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-compatibility.webp)

- Works with Sodium, Iris shaders and Mob Reactions.
- With Explosive Enhancement installed, its fireball is used; the flying blocks and the repair still work.
- With [Explosion Overhaul](https://www.curseforge.com/projects/1296203) (1.21.1 NeoForge, 1.20.1 Forge and Fabric), auto repair rebuilds its craters and the glass it shatters.
- A client without the mod can join a server with it: blocks just come back without the animation. A client with the mod can join any server.

![Installation](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-installation.webp)

Put the jar for your loader in your `mods` folder: Fabric or Quilt, NeoForge or Forge, for Minecraft 26.1.2, 26.2, 26.3, 1.21.11, 1.21.1 or 1.20.1 (1.21.4 and 1.21.8 on Fabric or Quilt only). No other mods needed. To uninstall, remove the jar; blocks still waiting for repair then stay broken.

![Good to know](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-good-to-know.webp)

- The thing that exploded is used up: repair brings back the blocks, never the TNT, crystal, bed or anchor.
- Pending repairs survive restarts and unloaded chunks.

![More from Profet](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-more-from-profet.webp)

<!-- promo:start -->
<p align="center">
<a href="https://www.curseforge.com/minecraft/mc-mods/tidy-pockets"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/tidy-pockets.webp" alt="Tidy Pockets: One click. All sorted. Client side." width="49%"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/far-out-zoom"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/far-out-zoom.webp" alt="Far Out Zoom: The horizon, up close. Client side." width="49%"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/travelers-lantern"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/travelers-lantern.webp" alt="Traveler's Lantern: Your light. Hands free. Client or server." width="49%"></a>
<a href="https://github.com/ProfetGit/overreacting-mobs"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/overreacting-mobs.webp" alt="Overreacting Mobs: One hit. Big drama. Client side." width="49%"></a>
</p>
<!-- promo:end -->

![Support](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-support.webp)

Having a Blast is free. If it gave you a good laugh, a coffee helps fund the next update.

[![Support me on Ko-fi](https://raw.githubusercontent.com/ProfetGit/assets/main/kofi-banner.webp)](https://ko-fi.com/profetgit)

Want your own server to play on with friends? My BisectHosting affiliate link gives you 25% off the first month, and I get a small commission.

[![Get 25% off your first month at BisectHosting](https://raw.githubusercontent.com/ProfetGit/assets/main/bisecthosting-banner.webp)](https://url-shortener.curseforge.com/Pp2BN)

![License](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/title-license.webp)

All rights reserved, with permissions: you can use it anywhere, include it in modpacks with credit, and show it in videos. Full terms: [LICENSE](https://github.com/ProfetGit/having-a-blast/blob/main/LICENSE).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

![](https://raw.githubusercontent.com/ProfetGit/having-a-blast/main/docs/desc/divider.webp)
