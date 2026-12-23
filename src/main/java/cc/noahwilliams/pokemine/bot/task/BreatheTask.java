package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Gets the player's head out of the water and waits until there is enough air again. */
public final class BreatheTask extends Task {
	private static final int ENOUGH = 280;

	private int ticks, nextWay;

	public BreatheTask(Bot bot) {
		super(bot);
	}

	@Override
	public Result tick() {
		var player = player();
		takeChildResult();
		if (player.getAirSupply() >= Math.min(ENOUGH, player.getMaxAirSupply()) || ++ticks > 600) return Result.SUCCESS;
		if (!player.isUnderWater()) {
			// Stay afloat.
			bot.controls.jump = player.isInWater();
			return Result.RUNNING;
		}
		if (!airAbove() && ticks >= nextWay) {
			nextWay = ticks + 60;
			return push(new WalkTask(bot, Goal.air(bot.terrain), 2500, 800, 2));
		}
		bot.controls.jump = true;
		return Result.RUNNING;
	}

	/** Whether swimming straight up leads to air. */
	private boolean airAbove() {
		BlockPos.MutableBlockPos pos = bot.feet().above().mutable();
		for (int i = 0; i < 24; i++) {
			if (!bot.terrain.openOrWater(pos)) return false;
			if (!bot.terrain.water(pos)) return true;
			pos.move(0, 1, 0);
		}
		return false;
	}

	@Override
	public Component status() {
		return text("breathing");
	}
}
