package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import net.minecraft.core.BlockPos;

/** Leaves the way for the wanted ores that can be seen from it, picks up what they drop and comes back. */
final class DetourTask extends Task {
	/** How far from the way it goes. Whatever is further away is on the other side of a cave. */
	static final int NEAR = 5;

	private final BlockPos start;
	private final int radius;
	private boolean returning;

	DetourTask(Bot bot, int radius) {
		super(bot);
		this.start = bot.feet();
		this.radius = radius;
	}

	static boolean worthIt(Bot bot, int radius) {
		return !bot.loot().isEmpty() || VeinTask.find(bot, bot.feet(), radius, radius, radius, true) != null;
	}

	@Override
	public Result tick() {
		takeChildResult();
		// If there is no way back, the walk goes on from here.
		if (returning) return Result.SUCCESS;
		if (!bot.loot().isEmpty()) return push(new LootTask(bot, bot.takeLoot()));
		if (!bot.goalReached() && bot.inv.freeSlots() > 0 && VeinTask.find(bot, start, radius, radius, radius, true) != null) {
			return push(new VeinTask(bot, start, radius, radius, radius, true));
		}
		returning = true;
		return bot.feet().equals(start) ? Result.SUCCESS : push(new WalkTask(bot, Goal.at(start)));
	}
}
