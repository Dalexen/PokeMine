package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/** Collects blocks that lie around on the surface, such as sand, walking from one patch to the next. */
public final class SurfaceTask extends Task {
	private static final int RANGE = 44, HEIGHT = 14;

	private BlockPos target;
	private int failures;

	public SurfaceTask(Bot bot) {
		super(bot);
	}

	@Override
	public Result tick() {
		Result child = takeChildResult();
		if (target != null && child != null) {
			if (child == Result.FAIL) {
				bot.skip(target);
				failures++;
			} else {
				failures = 0;
			}
			target = null;
		}
		if (bot.goalReached()) {
			if (!bot.loot().isEmpty()) return push(new LootTask(bot, bot.takeLoot()));
			bot.finish(Bot.Ending.GOAL, "goal");
			return Result.RUNNING;
		}
		BlockPos feet = bot.feet();
		Task chore = bot.chores.next(feet.relative(player().getDirection().getOpposite(), 3));
		if (chore != null) return push(chore);
		if (!bot.isWorking()) return Result.RUNNING;
		if (bot.needsFuel()) {
			bot.finish(Bot.Ending.STUCK, "coal");
			return Result.RUNNING;
		}
		if (bot.loot().size() >= Math.min(16, bot.missing())) return push(new LootTask(bot, bot.takeLoot()));
		if (VeinTask.find(bot, feet, 8, 3, 4, false) != null) return push(new VeinTask(bot, feet, 8, 3, 4));
		if (!bot.loot().isEmpty()) return push(new LootTask(bot, bot.takeLoot()));

		target = failures > 8 ? null : nearest(feet);
		if (target == null) {
			bot.finish(Bot.Ending.STUCK, "nowhere");
			return Result.RUNNING;
		}
		return push(new WalkTask(bot, Goal.nextTo(target), 5000, Double.POSITIVE_INFINITY, 12));
	}

	/** The nearest wanted block within view distance that has air next to it. */
	private BlockPos nearest(BlockPos feet) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (int x = -RANGE; x <= RANGE; x++) {
			for (int z = -RANGE; z <= RANGE; z++) {
				if (!bot.terrain.loaded(pos.set(feet.getX() + x, feet.getY(), feet.getZ() + z))) continue;
				for (int y = -HEIGHT; y <= HEIGHT; y++) {
					double distance = x * x + z * z + 4.0 * y * y;
					if (distance >= bestDistance) continue;
					pos.set(feet.getX() + x, feet.getY() + y, feet.getZ() + z);
					if (!bot.isWanted(bot.terrain.state(pos).getBlock()) || bot.isSkipped(pos) || !inAir(pos)) continue;
					best = pos.immutable();
					bestDistance = distance;
				}
			}
		}
		return best;
	}

	private boolean inAir(BlockPos pos) {
		for (Direction d : Direction.values()) if (d != Direction.DOWN && bot.terrain.state(pos.relative(d)).isAir()) return true;
		return false;
	}

	@Override
	public Component status() {
		return text("surface");
	}
}
