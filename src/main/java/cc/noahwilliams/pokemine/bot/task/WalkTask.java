package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.PathFinder;
import cc.noahwilliams.pokemine.bot.Task;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;

/** Goes somewhere, digging, climbing and bridging as needed. Plans again when something gets in the way. */
public final class WalkTask extends Task {
	private static final Supplier<Task> NOTHING = () -> null;

	private final Goal goal;
	private final int maxNodes;
	private final double maxCost;
	private int plansLeft;
	private PathFinder.Path path;
	private int index, stuck, waiting, alarms;
	/** Gives something to do between two steps, or null. */
	private Supplier<Task> between = NOTHING;
	private boolean paused;
	/** Whether to stay out of caves and water, and whether to stay here when there is no whole way to the goal. */
	private boolean shy, sure;
	/** Where it got stuck on this walk, so that it does not try the same thing over and over. */
	private final Set<BlockPos> trouble = new HashSet<>();

	/**
	 * @param maxNodes how hard to search for a way
	 * @param maxCost roughly how many ticks the way may take
	 * @param plans how often to plan again before giving up
	 */
	public WalkTask(Bot bot, Goal goal, int maxNodes, double maxCost, int plans) {
		super(bot);
		this.goal = goal;
		this.maxNodes = maxNodes;
		this.maxCost = maxCost;
		this.plansLeft = plans;
	}

	/** A walk of normal length. */
	public WalkTask(Bot bot, Goal goal) {
		this(bot, goal, 3500, 2500, 5);
	}

	/** Asks for something else to do at every step. The walk goes on when that is done, from wherever the player is then. */
	WalkTask between(Supplier<Task> between) {
		this.between = between;
		shy = true;
		return this;
	}

	/** Only goes when all of the way is known, and stays out of caves and water where it can. */
	WalkTask careful() {
		shy = sure = true;
		return this;
	}

	private boolean pauses() {
		Task task = between.get();
		if (task == null) return !bot.isWorking();
		path = null;
		paused = true;
		push(task);
		return true;
	}

	private boolean reached(BlockPos feet) {
		return goal.reached(feet.getX(), feet.getY(), feet.getZ());
	}

	@Override
	public Result tick() {
		var player = player();
		BlockPos feet = bot.feet();
		if (takeChildResult() == Result.FAIL) {
			if (path != null && index < path.cells().size()) trouble.add(path.cells().get(index));
			path = null;
		}

		// There is something ahead now that is better left alone.
		if (path != null && alarms != bot.combat.alarms()) {
			path = null;
			plansLeft++;
		}

		if (path == null) {
			boolean settled = player.onGround() || player.isInWater() || player.onClimbable();
			if (!settled) return ++waiting > 80 ? Result.FAIL : Result.RUNNING;
			// Hanging over an edge: back to the block that holds the player, because nothing works from there.
			BlockPos hold = player.onGround() ? bot.ledge(player) : null;
			if (hold != null && ++stuck < 60 && !bot.controls.center(player, hold, 0.3)) return Result.RUNNING;
			waiting = 0;
			if (reached(feet)) return Result.SUCCESS;
			if (pauses()) return Result.RUNNING;
			if (paused) plansLeft++;
			paused = false;
			if (plansLeft-- <= 0) return Result.FAIL;
			int filler = PokeMine.config().bridge ? bot.inv.count(Inv::isFiller) : 0;
			path = new PathFinder(bot.terrain, bot.tools, filler).avoiding(bot.combat.lairs(), shy).without(trouble).find(feet, goal, maxNodes, maxCost);
			if (path == null || sure && !path.complete()) return Result.FAIL;
			if (between != NOTHING) bot.debug("Way: {}", path.cells().stream().map(BlockPos::toShortString).toList());
			alarms = bot.combat.alarms();
			index = 1;
			stuck = 0;
		}

		List<BlockPos> cells = path.cells();
		if (index >= cells.size()) {
			BlockPos last = cells.get(cells.size() - 1);
			if (path.complete() && feet.equals(last) && !bot.controls.center(player, last, 0.22) && ++stuck < 40) return Result.RUNNING;
			boolean done = path.complete() && reached(feet);
			path = null;
			return done ? Result.SUCCESS : Result.RUNNING;
		}

		BlockPos here = cells.get(index - 1), next = cells.get(index);
		if (++stuck > 70) {
			bot.debug("Stuck between {} and {}, planning again. At {}, water {}, ground {}", here.toShortString(), next.toShortString(), player.position(), player.isInWater(), player.onGround());
			trouble.add(next);
			path = null;
			return Result.RUNNING;
		}
		if (feet.equals(next) && (player.onGround() || player.isInWater())) {
			// Corners need to be exact, or the player gets caught on them.
			boolean straight = index + 1 < cells.size() && isStraight(here, next, cells.get(index + 1));
			if (straight || bot.controls.center(player, next, 0.2)) {
				index++;
				stuck = 0;
				if (pauses()) return Result.RUNNING;
				if (!straight) return Result.RUNNING;
				return tick();
			}
			return Result.RUNNING;
		}
		if (!feet.equals(here) && !feet.equals(next) && player.onGround()) {
			// Knocked off the path, or the server moved the player.
			if (++waiting > 10) {
				waiting = 0;
				path = null;
			}
		} else {
			waiting = 0;
		}

		int up = next.getY() - here.getY();
		boolean straightDown = next.getX() == here.getX() && next.getZ() == here.getZ();
		if (feet.equals(here)) {
			// To the middle first, or the player hangs on the blocks around the hole.
			if (straightDown && player.onGround() && !bot.controls.center(player, here, 0.15)) return Result.RUNNING;
			for (BlockPos block : toClear(here, next)) {
				if (bot.terrain.lava(block)) {
					path = null;
					return Result.RUNNING;
				}
				if (!bot.terrain.openOrWater(block)) {
					stuck = 0;
					if (!bot.terrain.breakable(block)) {
						path = null;
						return Result.RUNNING;
					}
					return push(new DigTask(bot, block, true));
				}
			}
			if (up >= 0 && !bot.terrain.floor(next.below())) {
				stuck = 0;
				if (up > 0 || !PokeMine.config().bridge) {
					path = null;
					return Result.RUNNING;
				}
				return push(new BridgeTask(bot, here, next));
			}
		}

		if (straightDown) return Result.RUNNING;
		if (up > 0 && player.isInWater() && stuck % 30 < 14 && !bot.controls.center(player, here, 0.18)) {
			// Swimming up only works right below the opening. A current may have pushed the player away from it.
			bot.controls.jump = true;
			return Result.RUNNING;
		}
		double x = next.getX() + 0.5, z = next.getZ() + 0.5;
		bot.look.along(player, x, z);
		bot.controls.moveToward(player, x, z);
		bot.controls.jump = up > 0 && player.getY() < next.getY() - 0.05 || player.isInWater() && up >= 0;
		return Result.RUNNING;
	}

	private static boolean isStraight(BlockPos a, BlockPos b, BlockPos c) {
		return a.getY() == b.getY() && b.getY() == c.getY()
			&& b.getX() - a.getX() == c.getX() - b.getX() && b.getZ() - a.getZ() == c.getZ() - b.getZ();
	}

	/** The blocks that must be out of the way for one step, from top to bottom. */
	private static List<BlockPos> toClear(BlockPos here, BlockPos next) {
		List<BlockPos> blocks = new ArrayList<>(4);
		if (next.getY() > here.getY()) blocks.add(here.above(2));
		int top = Math.max(here.getY(), next.getY()) + 1;
		for (int y = top; y >= next.getY(); y--) blocks.add(new BlockPos(next.getX(), y, next.getZ()));
		return blocks;
	}
}
