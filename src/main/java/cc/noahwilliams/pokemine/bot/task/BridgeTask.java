package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Aim;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Sneaks to the edge of a block and puts another one next to it. */
final class BridgeTask extends Task {
	private final BlockPos here, next;
	private int ticks, wait;

	BridgeTask(Bot bot, BlockPos here, BlockPos next) {
		super(bot);
		this.here = here;
		this.next = next;
	}

	@Override
	public Result tick() {
		var player = player();
		if (bot.terrain.floor(next.below())) return Result.SUCCESS;
		if (++ticks > 100) return Result.FAIL;
		bot.controls.sneak = true;
		int slot = bot.inv.find(Inv::isFiller);
		if (slot < 0) return Result.FAIL;
		if (!bot.inv.hold(slot)) return Result.RUNNING;

		Direction d = Direction.NORTH;
		for (Direction side : Direction.Plane.HORIZONTAL) if (here.relative(side).equals(next)) d = side;
		BlockPos support = here.below();
		Vec3 point = Vec3.atCenterOf(support).add(d.getStepX() * 0.5, 0.1, d.getStepZ() * 0.5);
		double over = (player.getX() - support.getX() - 0.5) * d.getStepX() + (player.getZ() - support.getZ() - 0.5) * d.getStepZ();
		if (over < 0.68) bot.controls.moveToward(player, here.getX() + 0.5 + d.getStepX() * 0.76, here.getZ() + 0.5 + d.getStepZ() * 0.76);
		boolean aligned = bot.look.at(player, point);
		if (over > 0.55 && aligned && player.isShiftKeyDown() && wait-- <= 0 && Aim.clickable(player, support, d, point)) {
			mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(point, d, support, false));
			Compat.swing(player, false);
			wait = 6;
		}
		return Result.RUNNING;
	}

	@Override
	public Component status() {
		return text("bridging");
	}
}
