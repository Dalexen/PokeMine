package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Takes the crafting table and furnaces along again. */
public final class PackUpTask extends Task {
	private final Deque<BlockPos> left;
	private final List<BlockPos> spots;
	private boolean walked, looted;

	public PackUpTask(Bot bot) {
		super(bot);
		spots = new ArrayList<>(bot.stations());
		left = new ArrayDeque<>(spots);
	}

	@Override
	public Result tick() {
		if (player().containerMenu != player().inventoryMenu) {
			player().closeContainer();
			return Result.RUNNING;
		}
		Result child = takeChildResult();
		while (!left.isEmpty()) {
			BlockPos pos = left.peek();
			String id = Compat.id(bot.terrain.state(pos).getBlock());
			if (!id.equals("crafting_table") && !id.equals("furnace") || child == Result.FAIL && walked) {
				left.poll();
				walked = false;
				child = null;
				continue;
			}
			if (cc.noahwilliams.pokemine.bot.Aim.at(player(), pos) != null) {
				walked = true;
				return push(new DigTask(bot, pos, false).force());
			}
			if (walked) {
				left.poll();
				walked = false;
				continue;
			}
			walked = true;
			return push(new WalkTask(bot, Goal.nextTo(pos), 1500, 400, 2));
		}
		bot.stations().clear();
		if (looted || spots.isEmpty()) return Result.SUCCESS;
		looted = true;
		return push(new LootTask(bot, spots));
	}
}
