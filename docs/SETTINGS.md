# Settings

Open them with the PokeMine button on the pause screen or with <kbd>J</kbd>. In the game, every setting explains itself when you point at it. They are saved in `config/pokemine.json`.

## Ores

Turn each ore on or off. A deepslate ore counts as the same ore.

| Setting | At first | |
| --- | --- | --- |
| Stop after | no limit | Stops when this many ore blocks have been mined. |

## Blocks

Choose the block to collect. The text below the blocks says how PokeMine gets it. This only counts when the home page says **Mine: building blocks**.

| Setting | At first | |
| --- | --- | --- |
| Amount | 256 | How many finished blocks to collect. Raw blocks you already have are used too. |
| Ores on the way | on | Also mine the ores chosen on the Ores page when they come into view. |

## Tunnel

**Dig down** decides where the tunnel goes. PokeMine digs a staircase to get there and mines the ores right next to it. It goes around dark caves and water if it can. If there is no safe way to the best level, it mines where it got to.

- *Automatic*, the setting at first, goes to the level with the most of your most valuable chosen ore. If diamonds are ticked, that is Y -58. In worlds that end at Y 0, as before Minecraft 1.18, it is Y 12. For ores that are most common in high mountains, it stays 14 blocks below the ground. In the Nether, it goes to Y 14 if you want ancient debris and have a diamond pickaxe. For tuff and deepslate, it goes to Y -20.
- *Stay on this level* stays where you are. On the surface, it goes down 14 blocks first.
- *To my Y level* goes to the height you set.

| Setting | At first | |
| --- | --- | --- |
| Y level | -54 | The height your feet are at in the tunnel. |
| Hole every … blocks | 3 | How far apart the poke holes are. With 3, almost no ore between two holes is missed. More is faster per block of tunnel. |
| Hole depth | 4 | How deep each poke hole is. 5 is as far as your arm reaches. |
| Tunnel length | 96 | After this many blocks PokeMine moves over and digs back next to the first tunnel, so it stays in one area. |
| Detour | 12 | How far from the tunnel PokeMine goes for ores it can see. |
| Place torches | on | Lights up the tunnel so that no mobs spawn in it. |
| Torch at light | 3 | Places a torch when the light from blocks falls to this level. Mobs only spawn at 0. |
| Bridge gaps | on | Uses cobblestone and other spare blocks to cross caves and holes. |

## Tools

| Setting | At first | |
| --- | --- | --- |
| Craft tools | on | Makes new pickaxes when the old ones are about to break. Bring logs, planks or sticks. Stone comes from mining, and iron is smelted if there is coal. |
| Keep … uses | 10 | A tool with this many uses left is put away instead of broken, so you can still repair it. Only ores that nothing else can mine still use it. |
| Save good pickaxes | on | Digs with your cheapest pickaxe that does the job. With one iron and three stone pickaxes, it digs with the stone ones and takes the iron one for gold, redstone, diamond and emerald ore. When only better ones are left, it makes stone ones first, or a wooden one if there is no cobblestone yet. Turn it off to always dig with the fastest one. |
| Use diamonds | off | Allows PokeMine to craft a diamond pickaxe when there is no iron. |
| Prefer Fortune | on | Uses your pickaxe with the most Fortune for ores, also when it is a good one. |
| Smelt | on | Smelts what needs smelting, such as cobblestone into stone when your pickaxe has no Silk Touch. Furnaces are crafted if needed. |
| Furnaces | 2 | How many furnaces to use at once. Each takes 8 cobblestone. |
| Craft torches | on | Makes torches from coal and wood when they run out, and keeps enough wood for a pickaxe. |
| Throw out junk | on | When the inventory is full, throws away stone, dirt, worn stone pickaxes and the like that you did not ask for. 64 blocks are kept for crafting and bridges. |
| Use chests | on | When the inventory is full, puts the loot into chests that you have with you and leaves them there. The summary tells you where. |

## Safety

| Setting | At first | |
| --- | --- | --- |
| Fight mobs | on | Defends you with your best weapon and backs away from creepers. Leaves neutral mobs alone unless they are angry. |
| Log off at … health | 6 | Leaves the world at once when you have this many half hearts left, touch lava, or a Warden or Wither is near. You have 20 half hearts. |
| Eat | on | Eats the most filling food you have. Golden apples and unsafe food are left alone. |
| Eat at … hunger | 14 | Eats when your hunger bar falls to this many half drumsticks. |
| Avoid the Deep Dark | on | Stops when a sculk shrieker is near, before it calls a Warden. |
| Stop near players | off | Stops when another player comes within 32 blocks. |
| Pause when I move | on | Pauses as soon as you press a movement key, so you can take over at any time. |
| Run in background | on | Goes on when you switch to another window, instead of opening the pause screen. |

## Timer

| Setting | At first | |
| --- | --- | --- |
| Stop after … minutes | 60 | Turns PokeMine off after this time. Pauses do not count, but on a server the time also runs while you have a menu open. |
| Log off when time is up | on | Saves and leaves the world, or disconnects from the server, when the time is up. You get 5 seconds to cancel. |
| Log off when done | off | Also logs off when PokeMine stops for another reason, such as having enough blocks, a full inventory or no tools. |
| Show status | on | Shows what PokeMine is doing in the top left corner. |
| Sounds | on | Plays a sound when PokeMine stops, and reminds you a minute before the time is up. |
