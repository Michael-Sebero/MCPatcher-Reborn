# MCPatcher Reborn

A client-side Forge mod for Minecraft 1.12.2 that brings back MCPatcher's resource-pack
features and the ones OptiFine added later, without shaders or any other OptiFine change.
It reads the OptiFine directory layout (`assets/<namespace>/optifine/...`), so existing
OptiFine resource packs work unchanged. Where MCPatcher used `mcpatcher/...`, that location is
read too.

It replaces and merges [Random-Entity-Textures](https://github.com/Michael-Sebero/Random-Entity-Textures)
and [Custom-Entity-Models](https://github.com/Michael-Sebero/Custom-Entity-Models). The code is
a clean-room implementation written against the documented file formats.

## Requirements

- Minecraft 1.12.2 with Forge 14.23.5.2847 or newer
- [MixinBooter](https://github.com/CleanroomMC/MixinBooter) 10.x
- Do not run it alongside OptiFine, Random-Entity-Textures or Custom-Entity-Models: they all
  implement the same features.

## Features

| Feature | Resource pack location |
|---|---|
| Random entity textures | `optifine/random/entity/**.png`, `.properties`; `optifine/mob/`, `mcpatcher/mob/` |
| Custom entity models (CEM) | `optifine/cem/*.jem`, `*.jpm`, with animations |
| Emissive textures (entities and blocks) | `optifine/emissive.properties`, `*_e.png` |
| Connected textures | `optifine/ctm/**.properties` |
| Custom items (CIT) | `optifine/cit/**.properties` |
| Custom colors | `optifine/colormap/`, `optifine/color.properties`, `optifine/lightmap/` |
| Custom sky | `optifine/sky/world<N>/sky<M>.properties`, `sun.png`, `moon_phases.png` |
| Custom texture animations | `optifine/anim/**.properties` |
| Custom GUIs | `optifine/gui/container/**.properties` |
| Custom loading screens | `optifine/gui/loading/background<dim>.png`, `loading.properties` |
| Custom panorama | `optifine/gui/background<N>/`, `optifine/gui/background.properties` |
| Custom fonts (HD) | `optifine/font/ascii.png` and `.properties` |
| Natural textures | `optifine/natural.properties` (the mod ships a default) |
| Better grass | `optifine/bettergrass.properties` |
| Custom block render layers | `optifine/block.properties` |
| Random entity sounds | `esf/<sound path>.properties` (Entity Sound Features layout) |

### Random entity textures

- **Rule properties:** `textures.N`/`skins.N`, `weights.N`, `biomes.N`, `heights.N`,
  `minHeight`/`maxHeight`, `name.N`, `professions.N` (with careers), `collarColors.N`,
  `colors.N`, `baby.N`, `health.N` (absolute or `%`), `moonPhase.N`, `dayTime.N`,
  `weather.N`, `sizes.N`, `blocks.N` (the block the entity is in or standing on; 1.13+ names
  such as `grass_block` or `poppy` are mapped to their 1.12 blocks) and `nbt.N.<path>`
  (`exists:`, `raw:`, `range:`, patterns, `!` to negate).
- **Variants without a properties file:** numbered files (`creeper2.png`, `creeper3.png`, …)
  are picked up automatically.
- **Dependent textures:** a texture such as `_eyes` or `_armor` uses its parent texture's
  rules.
- **Block entities:** chests, beds and other block entities also get random textures.
- **Spawn conditions:** biome and height are checked where the entity was first seen, so an
  entity keeps its look as it moves.

### Custom entity models

- Reads the OptiFine `.jem`/`.jpm` format: bone boxes, sprites, `submodels`, `attach`,
  `scale` and texture overrides. Boxes may have fractional sizes and per-face UVs (`uvNorth`,
  `uvEast`, …), as in OptiFine 1.17+ and Entity Model Features.
- **Mobs:** every 1.12 mob OptiFine supports, plus `parrot`, `illusioner`, `giant`,
  `elder_guardian` and the layer models `pig_saddle`, `creeper_charge`, `slime_outer`,
  `stray_outer` and `llama_decor`.
- **Armor stands and beds:** `armor_stand` has the biped parts (`head`, `body`, `left_arm`, …)
  besides `right`, `left`, `waist` and `base`; `bed` has `head`, `foot` and `leg1` to `leg4`.
- **Players:** `player` and `player_slim` (which falls back to `player`), with the biped parts
  plus `left_sleeve`, `right_sleeve`, `left_pants`, `right_pants`, `jacket`, `cloak` and `ear`.
  The first-person arm uses the model too; animations can test `is_first_person_hand`.
- **Armor:** `<name>_inner_armor` (leggings) and `<name>_outer_armor` (the rest), with the biped
  parts, for `player`, `player_slim`, `armor_stand`, `zombie`, `husk`, `zombie_villager`,
  `zombie_pigman`, `giant`, `skeleton`, `stray` and `wither_skeleton`. `inner_armor` and
  `outer_armor` apply to all of them. Armor follows the animations of the model under it, except
  for armor models that come from other mods.
- **Packs made for newer versions:** newer file names are accepted when the 1.12 name has no
  file (`evoker`, `vindicator`, `zombified_piglin`, the last with its newer texture when the
  pack ships it). Newer part names are mapped to the 1.12 parts: `root`, villager and witch
  `headwear`/`bodywear`, llama chests, bat ears and feet, and the 1.17+ horse names (`mouth`,
  `left_ear`, `tail`, `saddle`, `headpiece`, bits, reins, chests). A foal with a custom model is
  scaled the 1.17+ way, so its body and legs stay together.
- **`<model>.properties`:** its rules set `rule_index` for the animations. Alternative models
  (`models.N` other than 1) are not supported.
- **Animation expressions:** all OptiFine variables and functions, plus Entity Model Features
  extras: per-entity `var.*`/`varb.*`, `global_var.*`, `keyframe`, easing and spline
  functions, `frame_time`, `rule_index`, `.visible`/`.visible_boxes` and more. Plain numbers
  are accepted as expressions.
- **Animation timing:** animations run after the vanilla pose is set and before the model
  draws, as in OptiFine 1.17+ and Entity Model Features, so packs made for them (such as
  Fresh Animations) can override vanilla parts like `body.rx`.

### Connected textures

- **Methods:** `ctm`, `ctm_compact`, `horizontal`, `vertical`, `horizontal+vertical`,
  `vertical+horizontal`, `top`, `random`, `repeat`, `fixed`, `overlay`, `overlay_ctm`,
  `overlay_random`, `overlay_repeat` and `overlay_fixed`.
- **Options:** `matchTiles`, `matchBlocks`, `connect`, `faces`, `biomes`, `heights`,
  `weights`, `symmetry`, `linked`, `innerSeams`, `tintIndex`, `connectBlocks` and
  `connectTiles`.

### Custom items

- **Types:** `item`, `armor`, `elytra` and `enchantment` (glint).
- **Matching:** item and texture selection by `damage`, `stackSize`, `enchantmentIDs` and
  `enchantmentLevels`, and by `nbt.*` (exact, `pattern:`, `ipattern:`, `regex:`, `iregex:`).
- **Not supported:** `model=`.

### Custom colors

- **Biome colormaps:** `grass`, `foliage`, `water`, `swampgrass`, `swampfoliage`, `pine` and
  `birch`, in the `vanilla`, `grid` or `fixed` format.
- **Other colormaps:** `sky0`, `fog0`, `underwater`, `redstone` and `stem`/`pumpkinstem`/
  `melonstem`.
- **Block colormaps:** custom ones in `optifine/colormap/custom/` and `blocks/`, or set with
  `palette.block.*`.
- **Light maps:** `world-1.png`, `world0.png` and `world1.png`, including night-vision rows.
- **`color.properties` keys:** `text.code.N`, `potion.*`, `sheep.*`, `collar.*`, `dye.*`,
  `map.*`, `egg.shell.*`, `egg.spots.*`, `fog.nether`, `fog.end` and `lilypad`.

### Custom sky

- **Layer properties:** `source`, the fade times (`startFadeIn`, `endFadeIn`, `startFadeOut`,
  `endFadeOut`), `blend`, `rotate`, `speed`, `axis`, `days`, `daysLoop`, `weather`,
  `biomes`, `heights` and `transition`.
- **Blend modes:** `add`, `subtract`, `multiply`, `dodge`, `burn`, `screen`, `replace`,
  `overlay` and `alpha` (or `normal`).
- **Vanilla stars:** hidden in dimensions that have sky layers, as in OptiFine.
- **Changes from OptiFine:** a layer without fade times is always visible (OptiFine rejects
  it), and skies also work in the Nether (`world-1`), the End (`world1`) and in the dimensions
  of other mods (`world<dimension id>`).

#### Sky extensions

These properties add the features of the [Nuit](https://github.com/FlashyReese/nuit) skybox mod
to the same `sky<M>.properties` files. All are optional, and OptiFine ignores them. Layers are
drawn in the order of their numbers.

Times are `hh:mm` or a tick (`06:00` is tick 0). Colors are hex (`ff8800`). *Keyframes* are
`<time>=<value>` pairs separated by spaces; the layer moves smoothly from one to the next and
from the last back to the first.

**What is drawn**

| Property | Default | Meaning |
|---|---|---|
| `type` | `skybox` | `skybox`: the texture `source`. `color`: a plain color. `end`: the vanilla End sky. `decorations`: sun, moon and stars |
| `color` | `ffffff` | The color of `type=color`; tints the other types |
| `alpha` | `1.0` | Highest opacity of the layer |
| `showSun`, `showMoon`, `showStars` | `false` | What `type=decorations` draws |
| `sun`, `moon` | vanilla | Textures for `type=decorations`; the moon has 4x2 phases |

`blend` defaults to `alpha` for `color` and `end`, and to `add` for the others.

**Animated and partial textures** (`type=skybox`)

| Property | Default | Meaning |
|---|---|---|
| `columns`, `rows` | `1` | Frame grid of the texture, read down each column, then left to right |
| `frameDuration` | `50` | Milliseconds per frame |
| `frameDuration.<N>` | | Milliseconds for frame `N`, counted from 1 |
| `interpolate` | `false` | Blend each frame into the next |
| `region` | `0 0 1 1` | `minU minV maxU maxV`: the part of the 3x2 sky layout that the texture covers |

**Time and rotation**

| Property | Default | Meaning |
|---|---|---|
| `clock` | `day` | What drives fades and rotation: `day`, `game` (ignores `/time set`) or a fixed time |
| `fade` | | Keyframes for the opacity, instead of the four fade times: `fade=06:00=0 07:00=1 18:00=1 19:00=0` |
| `fadeDuration` | `24000` | Length of the fade cycle in ticks |
| `rotateMode` | `sun` | `sun` follows the sun, `even` turns at a constant rate. Clocks other than `day` always turn evenly |
| `rotation` | | Keyframes for the orientation, in degrees around x (east), y (up) and z (south): `rotation=0=0,0,0 12000=0,180,0` |
| `axis` | `0 0 1` | Also accepts keyframes: `axis=0=0,1,0 12000=0,0,1` |
| `rotationDuration` | `24000` | Length of the `rotation` and `axis` cycles in ticks |

**Conditions**

| Property | Default | Meaning |
|---|---|---|
| `xRange`, `zRange` | | Block positions, written like `heights`. A leading `!` inverts any of the three |
| `biomes=default` | | Every biome that no other layer of the dimension names |
| `weather` | `clear` | Also `rain_biome`, `rain_thunder`, `snow`, `snow_thunder`, `dry` and `dry_thunder`: rain or thunder only where the biome has rain, snow or neither |
| `effects` | | Show only with one of these potion effects; `!blindness` hides the layer with the effect |
| `visibleUnderwater` | `true` | Whether the layer shows with the camera in water |
| `showInDenseFog` | `true` | Whether it shows in boss fog and in dimensions with dense fog, such as the Nether |
| `transitionIn`, `transitionOut` | `transition` | Seconds to appear and disappear when a condition changes |

**Changes to the vanilla sky.** They follow the visibility of the layer, but not its `alpha`, so a
layer with `alpha=0` can be used only for them.

| Property | Default | Meaning |
|---|---|---|
| `hide` | | Any of `sun`, `moon` and `sunset` (the glow and its fog tint) |
| `fogColor` | | Fog color |
| `voidOpacity` | `1.0` | Opacity of the plane below the horizon; `0` shows the lower half of the sky texture |
| `voidColor` | | Color of that plane |

Example: a slowly turning night sky with its own moon, down to the ground.

```properties
# optifine/sky/world0/sky1.properties
source=./night.png
blend=alpha
fade=18:00=0 19:30=1 04:30=1 06:00=0
rotateMode=even
speed=0.5
hide=moon sunset
fogColor=0a1020
voidOpacity=0
```

```properties
# optifine/sky/world0/sky2.properties
type=decorations
showMoon=true
moon=./moon.png
fade=18:00=0 19:30=1 04:30=1 06:00=0
```

Nuit features without an equivalent: its JSON format (`assets/nuit/sky`), shader overrides, the
mod API, data-pack clocks, the End flash (not in 1.12), and `overworld` skyboxes, because the
vanilla sky is always drawn below the layers.

### Custom GUIs

- **Containers:** anvil, beacon, brewing_stand, chest, crafting, dispenser, enchantment,
  furnace, hopper, horse, villager, shulker_box, creative and inventory.
- **Selection:** by `name`, `biomes` and `heights`, and by the container properties `large`,
  `trapped`, `christmas`, `ender`, `levels`, `variants`, `colors` and `professions`.

### Random entity sounds

This uses the Entity Sound Features layout:

1. Place a properties file at `assets/<ns>/esf/entity/chicken/ambient.properties`. It applies
   to the sound event `<ns>:entity.chicken.ambient`.
2. In that file, choose variants with `sounds.N` and the same rules as random textures.
3. Variant `K` is `ambientK.json` (one `sounds.json` entry) or `ambientK.ogg`.
4. Variants 0 and 1 play the vanilla sound.

## Configuration

`config/mcpatcher-reborn.cfg` (also editable in the in-game mod options):

- Every feature can be switched off.
- `naturalTextures` is off by default.
- `betterGrass` is `OFF`, `FAST` or `FANCY`.
- `debugLogging` logs what each resource pack provides.

## Building

Gradle 9 needs a Java 17+ JVM to run. It compiles the mod with a Java 8 toolchain, which it
downloads automatically.

```bash
./gradlew build
```

The mod jar is written to `build/libs/`. `./gradlew coreTest skyTest` runs the
Minecraft-independent tests and `./gradlew runClient` starts a development client.

## License

GPL-3.0, see [LICENSE](LICENSE).
