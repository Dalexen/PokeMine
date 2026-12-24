package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Aim;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Mines every wanted block that is in the open around a point. Each one that is broken can uncover more, so whole
 * veins are followed. Going back to where it started is up to the task that pushed this one.
 */
final class VeinTask extends Task {
	private final BlockPos anchor;
	private final int radius, down, up;
	private BlockPos target;
	/** A block that held back water until it was mined. */
	private BlockPos leak;
	private boolean walked, digging;
	/** Whether to leave alone what lies in water or far into a cave. */
	private final boolean careful;
	/** Blocks left before going to pick up what lies around. */
	private int left;
	private int failures, wait;

	VeinTask(Bot bot, BlockPos anchor, int radius, int down, int up) {
		this(bot, anchor, radius, down, up, false);
	}

	VeinTask(Bot bot, BlockPos anchor, int radius, int down, int up, boolean careful) {
		super(bot);
		this.anchor = anchor;
		this.radius = radius;
		this.down = down;
		this.up = up;
		this.careful = careful;
		left = Math.max(1, Math.min(24, bot.missing()));
	}

	/** The nearest wanted block in the open that has not been given up on, or null. */
	static BlockPos find(Bot bot, BlockPos anchor, int radius, int down, int up, boolean careful) {
		BlockPos feet = bot.feet();
		List<BlockPos> found = bot.scanner.exposed(feet, anchor, radius, down, up, bot.wantedBlocks());
		found.removeIf(pos -> bot.isSkipped(pos) || careful && bot.terrain.touchesWater(pos));
		return found.stream().min(Comparator.comparingDouble(pos -> {
			// What is below comes last, so the floor stays where it is as long as possible.
			double below = Math.max(0, feet.getY() - pos.getY()) * 6.0;
			return pos.distSqr(feet.above()) + below * below + (pos.equals(feet.below()) ? 400 : 0);
		})).orElse(null);
	}

	@Override
	public Result tick() {
		Result child = takeChildResult();
		if (target != null && (bot.terrain.state(target).isAir() || !bot.isWanted(bot.terrain.state(target).getBlock()))) {
			target = null;
			failures = 0;
		}
		if (leak != null && target == null) {
			BlockPos hole = leak;
			leak = null;
			int filler = bot.inv.find(Inv::isFiller);
			if (filler >= 0 && bot.terrain.state(hole).canBeReplaced()) {
				digging = false;
				return push(new PlaceTask(bot, Compat.id(bot.inv.get(filler)), List.of(hole), placed -> {}));
			}
		}
		if (bot.goalReached() || bot.inv.freeSlots() == 0 || left <= 0) return Result.SUCCESS;
		if (target != null && child == Result.FAIL && digging) {
			// On a slow server, a block that seemed to be gone may have come back and be in the way.
			if (++failures >= 3) {
				bot.skip(target);
				failures = 0;
			} else {
				wait = 15 * failures;
			}
			target = null;
		}
		if (wait > 0) {
			wait--;
			return Result.RUNNING;
		}
		if (target == null) {
			target = find(bot, anchor, radius, down, up, careful);
			walked = false;
			if (target == null) return Result.SUCCESS;
		}
		if (bot.terrain.touchesLava(target)) {
			bot.skipForLava(target);
			target = null;
			return Result.RUNNING;
		}
		if (bot.tools.best(bot.terrain.state(target), bot.silkFor(bot.terrain.state(target))) < 0) {
			Task tool = bot.chores.newTool();
			if (tool != null) {
				digging = false;
				return push(tool);
			}
			if (!bot.isWorking()) return Result.RUNNING;
			bot.needsBetterTool(bot.terrain.state(target));
			bot.skip(target);
			target = null;
			return Result.RUNNING;
		}
		if (bot.terrain.touchesWater(target)) leak = target;
		boolean below = target.equals(bot.feet().below());
		if (!below && Aim.at(player(), target) != null) {
			left--;
			digging = true;
			return push(new DigTask(bot, target, false));
		}
		if (!walked) {
			walked = digging = true;
			if (careful) return push(new WalkTask(bot, Goal.nextTo(target), 1500, 140, 3).careful());
			return push(new WalkTask(bot, Goal.nextTo(target), 3000, 60 * radius, 3));
		}
		left--;
		digging = true;
		return push(new DigTask(bot, target, true));
	}

	@Override
	public Component status() {
		return target == null || bot.terrain.state(target).isAir() ? null : text("vein", bot.terrain.state(target).getBlock().getName());
	}
}
