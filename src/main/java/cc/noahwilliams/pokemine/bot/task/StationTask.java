package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Aim;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;

/** Opens a crafting table, furnace or chest, placing it next to the player first if there is none yet. */
public final class StationTask extends Task {
	private final String kind;
	private BlockPos pos;
	private boolean opening, carved;
	private int wait, tries;

	/** @param pos the one to open, or null to use or place any */
	public StationTask(Bot bot, String kind, BlockPos pos) {
		super(bot);
		this.kind = kind;
		this.pos = pos;
	}

	@Override
	public Result tick() {
		var player = player();
		Result child = takeChildResult();
		if (opening && player.containerMenu != player.inventoryMenu) return Result.SUCCESS;
		if (pos == null) pos = existing();
		if (pos == null) {
			if (child == Result.FAIL) {
				bot.debug("No place for a {} at {}{}", kind, bot.feet().toShortString(), carved ? " again" : "");
				if (carved) return Result.FAIL;
				carved = true;
				return carve();
			}
			if (bot.inv.count(kind) == 0) return Result.FAIL;
			return push(new PlaceTask(bot, kind, places(), placed -> {
				pos = placed;
				wait = 4;
				bot.addStation(placed);
			}));
		}
		if (wait-- > 0) return Result.RUNNING;
		if (!Compat.id(bot.terrain.state(pos).getBlock()).equals(kind) || tries >= 4) return Result.FAIL;
		Aim aim = Aim.at(player, pos);
		if (aim == null) return Result.FAIL;
		if (!bot.look.at(player, aim.point()) || player.isShiftKeyDown()) return Result.RUNNING;
		bot.expectMenu();
		mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(aim.point(), aim.face(), pos, false));
		Compat.swing(player, false);
		opening = true;
		tries++;
		wait = 20 + bot.lag();
		return Result.RUNNING;
	}

	/** One that PokeMine has placed, or for crafting tables any that is in reach. */
	private BlockPos existing() {
		for (BlockPos station : bot.stations()) {
			if (Compat.id(bot.terrain.state(station).getBlock()).equals(kind) && !kind.equals("furnace") && Aim.at(player(), station) != null) return station;
		}
		return kind.equals("crafting_table") ? tableInReach(bot) : null;
	}

	/** A crafting table that can be used from here, or null. */
	public static BlockPos tableInReach(Bot bot) {
		for (BlockPos near : BlockPos.betweenClosed(bot.feet().offset(-4, -1, -4), bot.feet().offset(4, 3, 4))) {
			if (Compat.id(bot.terrain.state(near).getBlock()).equals("crafting_table") && Aim.at(net.minecraft.client.Minecraft.getInstance().player, near) != null) return near.immutable();
		}
		return null;
	}

	/** Free places around the player: first the floor, then on top of something, then niches in the walls. */
	private List<BlockPos> places() {
		List<BlockPos> places = new ArrayList<>();
		BlockPos feet = bot.feet();
		for (int up = 0; up <= 1; up++) {
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos cell = feet.relative(d).above(up);
				if (bot.terrain.state(cell).canBeReplaced() && !bot.terrain.lava(cell)) places.add(cell);
			}
		}
		// Behind the player first, so that the way ahead stays clear.
		Direction behind = player().getDirection().getOpposite();
		places.sort((a, b) -> Boolean.compare(b.equals(feet.relative(behind)), a.equals(feet.relative(behind))));
		return places;
	}

	/** Makes room by digging a niche into a wall. */
	private Result carve() {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos cell = bot.feet().relative(d).above();
			if (bot.terrain.breakable(cell) && !bot.terrain.touchesWater(cell) && bot.terrain.floor(cell.below())) return push(new DigTask(bot, cell, false));
		}
		return Result.FAIL;
	}
}
