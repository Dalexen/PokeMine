package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** Picks up the wanted items that lie near the places where something was mined. */
public final class LootTask extends Task {
	private final List<BlockPos> spots;
	private final Set<Integer> givenUp = new HashSet<>();
	private ItemEntity item;
	private int wait, settle;

	public LootTask(Bot bot, List<BlockPos> spots) {
		super(bot);
		this.spots = List.copyOf(spots);
		settle = 12 + bot.lag();
	}

	private ItemEntity nearest() {
		ItemEntity best = null;
		for (BlockPos spot : spots) {
			for (ItemEntity entity : bot.terrain.level().getEntitiesOfClass(ItemEntity.class, new AABB(spot).inflate(3.5, 5, 3.5))) {
				String id = Compat.id(entity.getItem());
				if (!entity.isAlive() || givenUp.contains(entity.getId()) || !bot.isLoot(id) && !id.equals("crafting_table") && !id.equals("furnace") || bot.inv.roomFor(id) == 0) continue;
				if (best == null || entity.distanceToSqr(player()) < best.distanceToSqr(player())) best = entity;
			}
		}
		return best;
	}

	@Override
	public Result tick() {
		Result child = takeChildResult();
		// Items need half a second before they can be picked up, and a moment to land.
		if (settle-- > 0) return Result.RUNNING;
		if (item != null && (!item.isAlive() || child == Result.FAIL)) {
			if (child == Result.FAIL) givenUp.add(item.getId());
			item = null;
		}
		if (item == null) {
			item = nearest();
			wait = 0;
			if (item == null) return Result.SUCCESS;
		}
		BlockPos at = BlockPos.containing(item.getX(), item.getY() + 0.2, item.getZ());
		if (item.distanceToSqr(player()) < 1.7 * 1.7 && Goal.touching(at).reached(bot.feet().getX(), bot.feet().getY(), bot.feet().getZ())) {
			// Right next to it: step closer until it is picked up.
			bot.controls.moveToward(player(), item.getX(), item.getZ());
			bot.controls.sneak = true;
			if (++wait > 30) {
				givenUp.add(item.getId());
				item = null;
			}
			return Result.RUNNING;
		}
		if (++wait > 60) {
			givenUp.add(item.getId());
			item = null;
			return Result.RUNNING;
		}
		WalkTask walk = new WalkTask(bot, Goal.touching(at), 2000, 500, 2);
		return push(bot.isDoing(DetourTask.class) ? walk.careful() : walk);
	}

	@Override
	public Component status() {
		return text("loot");
	}
}
