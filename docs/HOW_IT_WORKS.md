# How PokeMine works

PokeMine runs at the end of every client tick. It never sends a packet the normal game would not send: it holds down the movement keys, turns the player's head, and breaks, places and clicks through the same methods as the player's own mouse.

## Tasks

What it is doing is a stack of tasks. The one on top runs. It can put another one on top of itself, and hears how that one ended.

`TunnelTask` is at the bottom. Each time it runs, it takes the first of these that applies:

1. Something from the list of chores: a new tool, room in the inventory, smelting, a torch.
2. Pick up drops.
3. Mine a wanted ore that is in the open, and what it uncovers.
4. Walk back to the tunnel.
5. Poke the next hole, or dig on to where the next holes go.

On the way down to the level it wants, `WalkTask` asks for the same things at every step, and `DetourTask` mines the ores right next to the stairs. Caves cost a lot on this way, because mobs live there. `Combat` gives up on mobs that it cannot reach, and `PathFinder` then keeps out of their sight.

Because the place in the tunnel is remembered, every detour ends where it began. For sand and other blocks on the surface, `SurfaceTask` takes the place of the tunnel.

Fighting, eating, coming up for air and digging out of gravel come before all of this. So do the reasons to stop: time, health, danger.

## Seeing ores

`Scanner` spreads out from the player through air and water, and only reports blocks that touch the space it has reached. An ore inside solid rock is never reported, even though the client knows about it.

## Finding a way

`PathFinder` is an A* search over places to stand. It can dig, climb and drop, and bridge gaps with spare blocks. Costs are roughly in ticks, so it digs through a wall when that is faster than walking around. It never lets lava or water in by breaking a block, and it keeps the player's head above water. Taking away the floor of a place it could walk back through costs extra, so stairs stay stairs.

## Supplies

`Supplies` works back from what is needed to what is in the inventory. An iron pickaxe, for example, can start from logs, raw iron, coal and cobblestone. Crafting tables and furnaces are placed next to the player and packed up again.

`BuildBlock` holds the chain for every building block, and what Silk Touch changes about it.

`Tools` takes the cheapest tool that makes a block drop what is wanted. Silk Touch and Fortune come first where they matter. `Chores` makes a stone pickaxe as soon as only better ones are left.

## Many Minecraft versions

There is one source tree. Lines between these markers are only compiled for the versions they name:

```java
//#if MC >= 1.21.2
return level.getMinY();
//#else
//$$ return level.getMinBuildHeight();
//#endif
```

The checked-in sources fit the newest version, and the other lines start with `//$$`. `./gradlew normalizeSources` keeps them that way. Everything that differs is in the `compat` package.

`tools/release.py` builds every version in `versions.properties` and gives neighbouring versions one jar if their compiled classes are the same.

## Testing

`./gradlew runE2e -Pmc=1.21.1` starts the real game, accepts the notice, creates a world and plays through every feature. Each scenario builds a place to mine with commands, starts PokeMine and checks what came out. `-Pscenario=ores,sand` runs only some of them.
