package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Aim;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Breaks one block with the best tool, and waits for sand or gravel that falls into its place. */
public final class DigTask extends Task {
	private static final int MAX_DEPTH = 3;

	private final BlockPos pos;
	private final boolean throughOthers;
	private final int depth;
	private boolean force, askedForTool;
	/** Where the player was before making a tool. Picking up the crafting table may have led them away. */
	private BlockPos workplace;
	private Block block;
	private int tool = -1;
	private int ticks, limit = 100, settled;

	/** @param throughOthers whether blocks that are in the way may be broken as well */
	public DigTask(Bot bot, BlockPos pos, boolean throughOthers) {
		this(bot, pos, throughOthers, 0);
	}

	private DigTask(Bot bot, BlockPos pos, boolean throughOthers, int depth) {
		super(bot);
		this.pos = pos.immutable();
		this.throughOthers = throughOthers;
		this.depth = depth;
	}

	/** Also breaks blocks that PokeMine normally leaves alone. Only for blocks it has placed itself. */
	public DigTask force() {
		force = true;
		return this;
	}

	@Override
	public Result tick() {
		var player = player();
		BlockState state = bot.terrain.state(pos);
		if (state.isAir() || state.getCollisionShape(bot.terrain.level(), pos).isEmpty() && state.getDestroySpeed(bot.terrain.level(), pos) <= 0) {
			if (block != null) {
				bot.onMined(pos, block);
				block = null;
			}
			// Sand and gravel above need a moment to come down.
			if (bot.terrain.fallingInto(pos) || bot.terrain.falls(pos.above())) return ++settled > 60 ? Result.SUCCESS : Result.RUNNING;
			return Result.SUCCESS;
		}
		settled = 0;
		if (takeChildResult() == Result.FAIL && !askedForTool) return Result.FAIL;
		if (workplace != null) {
			BlockPos back = workplace;
			workplace = null;
			if (!bot.feet().equals(back)) return push(new WalkTask(bot, Goal.at(back)));
		}
		if (++ticks > limit) {
			bot.debug("Gave up on breaking {} at {} after {} ticks, from {}, holding {}", Compat.id(state.getBlock()), pos.toShortString(), ticks, player.position(), player.getMainHandItem());
			bot.terrain.avoid(pos);
			return Result.FAIL;
		}
		if (!force && !bot.terrain.breakable(pos) || bot.terrain.touchesLava(pos)) return Result.FAIL;

		int slot = bot.tools.best(state, bot.silkFor(state));
		if (!askedForTool && !force && bot.tools.tooGoodFor(slot, state)) {
			askedForTool = true;
			Task tool = bot.chores.cheapTool();
			if (tool != null) return make(tool);
		}
		if (slot < 0) {
			// Nothing here makes it drop. That matters for wanted blocks, but not for rock that is only in the way.
			if (bot.isWanted(state.getBlock())) {
				bot.needsBetterTool(state);
				return Result.FAIL;
			}
			if (state.requiresCorrectToolForDrops() && !force && !askedForTool) {
				askedForTool = true;
				Task tool = bot.chores.newTool();
				if (tool != null) return make(tool);
				if (!bot.isWorking()) return Result.RUNNING;
			}
			slot = bot.emptyHandSlot();
		}
		if (block != state.getBlock() || tool != slot) {
			tool = slot;
			block = state.getBlock();
			double speed = Math.max(1, bot.tools.speed(state));
			limit = ticks + 80 + (int) (state.getDestroySpeed(bot.terrain.level(), pos) * 100 / speed * (player.isInWater() ? 6 : 2));
		}

		Aim aim = Aim.at(player, pos);
		if (aim == null) {
			BlockPos other = throughOthers && depth < MAX_DEPTH ? Aim.obstacle(player, pos) : null;
			if (other == null || !bot.terrain.breakable(other)) {
				if (throughOthers) bot.terrain.avoid(pos);
				return Result.FAIL;
			}
			return push(new DigTask(bot, other, true, depth + 1));
		}
		boolean aligned = bot.look.at(player, aim.point());
		if (!bot.inv.hold(slot) || !aligned) return Result.RUNNING;
		if (mc.gameMode.continueDestroyBlock(pos, aim.face())) Compat.swing(player, true);
		return Result.RUNNING;
	}

	private Result make(Task tool) {
		workplace = bot.feet();
		return push(tool);
	}

	@Override
	public void end() {
		if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
	}
}
