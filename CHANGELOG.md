# Changelog

## 1.1.0

- Digs down by itself, to the level with the most of your most valuable ore. Before, you had to turn that on. If you want PokeMine to stay on your level, choose **Dig down: stay on this level** on the Tunnel page
- Knows the right level for diamonds: Y -58, or Y 12 in worlds that end at Y 0, as before Minecraft 1.18. The other ores have their old levels there too
- Mines the ores right next to the stairs on the way down. It also lights the stairs and makes tools there
- Digs around dark caves and water on the way down, and gets away from mobs that it cannot reach instead of letting them shoot
- Digs with the cheapest pickaxe that does the job. Iron, diamond and enchanted pickaxes are kept for the ores that need them
- Makes stone pickaxes, or a wooden one to start with, before it wears out better ones. It also makes an iron pickaxe to spare a diamond one. You can turn all of this off with **Save good pickaxes** on the Tools page
- Leaves stairs that you can walk back up. Before, it often dug a shaft that was too steep to climb
- If there is no safe way to the best level, it mines where it got to. If there is nothing but lava around it there, it goes back up a little
- In the Nether, only goes down to ancient debris if you have a pickaxe that can mine it
- Throws out worn stone pickaxes when the inventory is full
- Gets over gaps next to soul sand and mud, and no longer tries the same thing again and again when it is stuck
- Leaves calm endermen and piglins alone in a fight: it does not hit them by accident when they stand next to another mob, and does not look endermen in the eyes
- Steps off magma blocks right away, and sneaks on them so that they do not burn

## 1.0.0

The first release.

- Digs a poke-hole tunnel, mines the ores it uncovers and goes back to where it was
- Collects about 50 kinds of building blocks, and smelts and crafts them if needed
- Picks tools by speed, Fortune and Silk Touch, and makes new ones before they break
- Fights mobs, eats, places torches and keeps away from lava and deep water
- Time limit with automatic log-off, for worlds and servers
- PokeMine button on the pause screen, status display and summary
- Notice when the game starts, and a question on servers. Both have a box to tick so they do not come back
