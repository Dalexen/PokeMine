package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Aim;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/** Digs one poke hole: one block wide and high, at eye level, as deep as the settings say or the arm reaches. */
final class HoleTask extends Task {
	private final BlockPos feet;
	private final Direction side;
	private int lean, failures;

	HoleTask(Bot bot, BlockPos feet, Direction side) {
		super(bot);
		this.feet = feet;
		this.side = side;
	}

	@Override
	public Result tick() {
		if (takeChildResult() == Result.FAIL && ++failures > 3) return end("digging failed");
		// From the start every time: on a slow server, a block that looked broken can come back for a moment.
		for (int depth = 1; depth <= PokeMine.config().holeDepth; depth++) {
			BlockPos cell = feet.above().relative(side, depth);
			if (bot.terrain.open(cell)) continue;
			if (!bot.terrain.breakable(cell) || bot.terrain.touchesWater(cell)) return Result.SUCCESS;
			if (Aim.at(player(), cell) == null) {
				// The last block is only in reach from right at the wall.
				if (++lean > 12) return end("out of reach");
				bot.controls.moveToward(player(), feet.getX() + 0.5 + side.getStepX(), feet.getZ() + 0.5 + side.getStepZ());
				bot.controls.sneak = true;
				return Result.RUNNING;
			}
			return push(new DigTask(bot, cell, false));
		}
		return Result.SUCCESS;
	}

	private Result end(String why) {
		bot.debug("The hole at {} to the {} is not finished: {}", feet, side, why);
		return Result.SUCCESS;
	}

	@Override
	public Component status() {
		return text("poking");
	}
}
