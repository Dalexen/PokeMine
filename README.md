# PokeMine

A client-side Fabric mod for Minecraft 1.20 to 26.4.1 that mines for you with the poke-hole strategy. It digs a tunnel, pokes holes into both walls, mines every ore it uncovers, then goes back to where it was and carries on.

**[pokemine.noahwilliams.cc](https://pokemine.noahwilliams.cc)** · [Download](https://github.com/Dalexen/PokeMine/releases/latest)

![PokeMine working in a tunnel](docs/tunnel.png)

> [!WARNING]
> Only use PokeMine offline in your own worlds, or on servers that explicitly say automatic mining is allowed. Most servers count it as cheating and ban for it. You use it at your own risk.
>
> The mod shows this when the game starts until you tick **I understand**. On a server it asks whether mining is allowed there, until you tick **Don't ask again on this server**. It never asks in your own worlds.

| | |
| --- | --- |
| ![Pause screen](docs/pause.png) | ![Home page](docs/home.png) |
| ![Ores page](docs/ores.png) | ![Blocks page](docs/blocks.png) |

## What it does

- **Ores:** choose which of the 11 ores to collect. When one comes into view, PokeMine leaves the tunnel, follows the vein, picks everything up and walks back to the block it left. It only reacts to ores that are out in the open, so it is not X-ray.
- **Building blocks:** choose one of about 50 blocks, such as cobblestone, stone, sand, tuff, glass or deepslate tiles, and how many you want. Which ones there are depends on your Minecraft version. PokeMine finds the raw block, then smelts and crafts it.
- **Digs down by itself:** it digs a staircase to the best level for your ores, and mines the ores it sees on the way.
- **The right tool:** it digs with the cheapest pickaxe that does the job, so your iron, diamond and enchanted ones last. Fortune goes to the ores. With Silk Touch it takes stone directly. Without it, it collects cobblestone and smelts that.
- **New tools:** before a pickaxe breaks, it is put away and a new one is crafted from the wood you bring. Stone ones are made before better ones wear out. Wood alone is enough to start. If there is coal, iron is smelted for an iron pickaxe.
- **Mobs:** it defends you with your best weapon and backs away from creepers. You can turn this off.
- **Torches:** it places them at the light level you choose and crafts more. You can turn this off.
- **Time limit:** when the time is up, PokeMine turns off, gives you five seconds to cancel, then saves and logs off from the world or server.

It also:

- eats when you are hungry
- stays away from lava and deep water, bridges caves and digs its way out from under gravel
- logs off at low health, or when a Warden or Wither is near
- stops before the Deep Dark, and near other players if you want
- throws out junk, then puts loot into chests you brought and tells you where they are
- pauses as soon as you press a movement key
- goes on while the game is in the background
- shows what it is doing on the screen, and a summary after logging off

## Use it

Press Escape and click **PokeMine**. Choose what to mine and click **Start mining**.

| Key | |
| --- | --- |
| <kbd>K</kbd> | Start, pause or go on |
| <kbd>J</kbd> | Open the PokeMine menu |

Bring a pickaxe, some logs, coal and food. The home page shows what you have. [All settings are explained here](docs/SETTINGS.md).

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.15 or newer for your Minecraft version.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for the same version in your `mods` folder.
3. Download the PokeMine file for your version from the [releases page](https://github.com/Dalexen/PokeMine/releases) and put it in the same folder.

Servers do not need the mod.

## Good to know

- PokeMine plays by the normal rules: it needs line of sight, reach and time for every block, and it presses the same keys you would.
- Sand and other surface blocks are looked for within 44 blocks of where you stand, so start near some.
- It can still die or lose items, for example in a busy cave. Leave **Log off at low health** on, and do not bring anything you cannot replace.

## Build

You need Java 25 or newer.

```bash
./gradlew build
```

This builds for Minecraft 26.4.1. For another version, add for example `-Pmc=1.21.1`. The mod is saved in `build/<version>/libs`.

All versions share one source tree. Lines between `//#if MC >= 1.21.9` and `//#endif` are only compiled for the versions they name, and almost all of them are in the [`compat`](src/main/java/cc/noahwilliams/pokemine/compat) package. After changing them, run `./gradlew normalizeSources`.

To play through everything in the real game, with screenshots in `build/run/<version>/shots`:

```bash
./gradlew runE2e -Pmc=1.21.1
```

[How PokeMine works inside](docs/HOW_IT_WORKS.md)

## License

[MIT](LICENSE). Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
