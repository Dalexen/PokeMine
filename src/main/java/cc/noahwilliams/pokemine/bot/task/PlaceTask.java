package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Aim;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Places a block from the inventory in the first of several places where that is possible. */
public final class PlaceTask extends Task {
	private final String item;
	private final List<BlockPos> places;
	private final Consumer<BlockPos> placed;
	private int place, tries, wait, ticks;

	public PlaceTask(Bot bot, String item, List<BlockPos> places, Consumer<BlockPos> placed) {
		super(bot);
		this.item = item;
		this.places = places;
		this.placed = placed;
	}

	@Override
	public Result tick() {
		var player = player();
		if (place >= places.size() || ++ticks > 200) return Result.FAIL;
		BlockPos cell = places.get(place);
		if (tries > 0 && Compat.id(bot.terrain.state(cell).getBlock()).equals(item)) {
			placed.accept(cell);
			return Result.SUCCESS;
		}
		if (wait-- > 0) return Result.RUNNING;
		if (tries >= 3 || !bot.terrain.state(cell).canBeReplaced()) return nextPlace();
		int slot = bot.inv.find(item::equals);
		if (slot < 0) return Result.FAIL;
		if (!bot.controls.center(player, bot.feet(), 0.2)) return Result.RUNNING;

		for (Direction d : new Direction[] {Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP}) {
			BlockPos support = cell.relative(d);
			var state = bot.terrain.state(support);
			Direction face = d.getOpposite();
			if (!state.isFaceSturdy(bot.terrain.level(), support, face)) continue;
			Vec3 point = Vec3.atCenterOf(cell).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
			if (!Aim.clickable(player, support, face, point)) continue;
			// Clicking a furnace or table opens it, unless the player sneaks.
			boolean sneak = state.hasBlockEntity() || Compat.id(state.getBlock()).equals("crafting_table");
			bot.controls.sneak = sneak;
			boolean aligned = bot.look.at(player, point);
			if (!bot.inv.hold(slot) || !aligned || sneak && !player.isShiftKeyDown()) return Result.RUNNING;
			mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(point, face, support, false));
			Compat.swing(player, false);
			tries++;
			wait = 5;
			return Result.RUNNING;
		}
		return nextPlace();
	}

	private Result nextPlace() {
		place++;
		tries = 0;
		return place >= places.size() ? Result.FAIL : Result.RUNNING;
	}
}
