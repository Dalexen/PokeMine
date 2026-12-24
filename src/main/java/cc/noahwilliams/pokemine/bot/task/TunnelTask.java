package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.Config;
import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Goal;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.data.BuildBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * The poke-hole strategy: a tunnel one block wide and two high, with a hole into both walls every few blocks. When a
 * wanted ore shows up anywhere in the open, it is mined first, and then the tunnel goes on from where it was.
 */
public final class TunnelTask extends Task {
	private enum Doing { NOTHING, LEVEL, HOLE, ADVANCE, TURN, RETURN }

	private Doing doing = Doing.NOTHING;
	/** Where the tunnel is now. PokeMine always comes back here after a detour. */
	private BlockPos anchor;
	private BlockPos next;
	private Direction dir;
	/** The side on which the next tunnel goes. */
	private Direction shift;
	private Integer level;
	private boolean onLevel;
	/** Whether it could not get to the level it wanted, and how often it went up from there because of lava all around. */
	private boolean settled;
	private int climbs;
	private int length, failures, turnFailures, levelFailures;
	private int holesDone;
	private int lastScan = -1, scanWait;

	/** @param level the feet level to dig on, or null for the current one */
	public TunnelTask(Bot bot, Integer level) {
		super(bot);
		this.level = level;
		this.onLevel = level == null;
	}

	@Override
	public Result tick() {
		Config config = PokeMine.config();
		Result child = takeChildResult();
		if (dir == null) {
			dir = player().getDirection();
			shift = dir.getClockWise();
		}
		finishStep(child, config);
		if (!bot.isWorking()) return Result.RUNNING;

		if (!onLevel) {
			if (bot.feet().getY() == level) {
				onLevel = true;
			} else {
				doing = Doing.LEVEL;
				return push(new WalkTask(bot, Goal.level(level), 2500 * (1 + 4 * levelFailures), Double.POSITIVE_INFINITY, 80).between(this::onTheWay));
			}
		}
		if (anchor == null) {
			Task step = bot.chores.stepOff();
			if (step != null) return push(step);
			anchor = bot.feet();
		}

		if (bot.goalReached()) {
			if (!bot.loot().isEmpty()) return push(new LootTask(bot, bot.takeLoot()));
			bot.finish(Bot.Ending.GOAL, "goal");
			return Result.RUNNING;
		}
		Task chore = bot.chores.next(anchor.relative(dir, -3));
		if (chore != null) return push(chore);
		if (!bot.isWorking()) return Result.RUNNING;

		// First what lies around, so that no more is mined than needed.
		if (!bot.loot().isEmpty()) return push(new LootTask(bot, bot.takeLoot()));

		// Then ores.
		BuildBlock block = bot.building();
		boolean rock = block != null && block.where() == BuildBlock.Where.ROCK && !bot.needsFuel();
		int radius = rock ? Math.min(5, config.detour) : config.detour;
		if (lastScan != bot.session().blocksMined() || scanWait-- <= 0) {
			if (VeinTask.find(bot, anchor, radius, rock ? 0 : radius, rock ? 2 : radius, false) != null) {
				return push(new VeinTask(bot, anchor, radius, rock ? 0 : radius, rock ? 2 : radius));
			}
			lastScan = bot.session().blocksMined();
			scanWait = 40;
		}

		// Then back to the tunnel.
		if (!bot.feet().equals(anchor)) {
			doing = Doing.RETURN;
			return push(new WalkTask(bot, Goal.at(anchor)));
		}
		if (!rock && holesDone < 2) {
			Direction side = holesDone++ == 0 ? dir.getCounterClockWise() : dir.getClockWise();
			doing = Doing.HOLE;
			return push(new HoleTask(bot, anchor, side));
		}
		return advance(config, rock);
	}

	/** What there is to do on the way to the level: the same as in the tunnel, but without poke holes. */
	private Task onTheWay() {
		if (bot.goalReached()) {
			if (!bot.loot().isEmpty()) return new LootTask(bot, bot.takeLoot());
			bot.finish(Bot.Ending.GOAL, "goal");
			return null;
		}
		Task chore = bot.chores.next(bot.feet().relative(player().getDirection(), -3).above(3));
		if (chore != null || !bot.isWorking()) return chore;
		// Rock is everywhere, so there is no need to look for it.
		if (bot.building() != null && bot.building().where() == BuildBlock.Where.ROCK) return null;
		if (lastScan == bot.session().blocksMined() && scanWait-- > 0) return null;
		lastScan = bot.session().blocksMined();
		scanWait = 8;
		int radius = Math.min(PokeMine.config().detour, DetourTask.NEAR);
		return DetourTask.worthIt(bot, radius) ? new DetourTask(bot, radius) : null;
	}

	/** Draws the conclusions from how the last step ended. */
	private void finishStep(Result child, Config config) {
		if (child == null) return;
		Doing done = doing;
		doing = Doing.NOTHING;
		boolean ok = child == Result.SUCCESS;
		switch (done) {
			case LEVEL -> {
				if (!ok && ++levelFailures >= 3) {
					if (config.level == Config.Level.CUSTOM || bot.outside()) {
						bot.finish(Bot.Ending.STUCK, "level");
					} else {
						// There is something to be found here as well.
						level = bot.feet().getY();
						levelFailures = 0;
						if (!settled) bot.say(net.minecraft.network.chat.Component.translatable("pokemine.chat.level", level));
						settled = true;
					}
				}
			}
			case RETURN -> {
				// The way back is gone, so the tunnel goes on from here.
				if (!ok) anchor = bot.feet();
			}
			case ADVANCE -> {
				if (ok) {
					length += Math.abs(next.getX() - anchor.getX()) + Math.abs(next.getZ() - anchor.getZ());
					anchor = next;
					holesDone = 0;
					failures = turnFailures = 0;
				} else {
					failures++;
				}
			}
			case TURN -> {
				if (ok) {
					anchor = next;
					dir = dir.getOpposite();
					length = holesDone = failures = turnFailures = 0;
				} else if (++turnFailures == 1) {
					shift = shift.getOpposite();
				} else if (turnFailures == 2) {
					// Neither side works. Try to go back past the start.
					dir = dir.getOpposite();
					failures = 0;
				} else if (settled && climbs++ < 3) {
					// Most likely right above a sea of lava. Higher up there is more rock.
					level = bot.feet().getY() + 10;
					onLevel = false;
					anchor = null;
					length = holesDone = failures = turnFailures = 0;
				} else {
					bot.finish(Bot.Ending.STUCK, "stuck");
				}
			}
			default -> {}
		}
	}

	private Result advance(Config config, boolean rock) {
		boolean turn = failures >= 4 || config.tunnelLength > 0 && length >= config.tunnelLength;
		if (!turn) {
			int step = rock ? 6 : config.holeSpacing;
			// If the next place is no good, for example because of lava, aim for one behind it.
			for (int i = step + failures * 3; i <= 28; i++) {
				BlockPos place = anchor.relative(dir, i);
				if (!canStand(place)) continue;
				next = place;
				doing = Doing.ADVANCE;
				return push(new WalkTask(bot, Goal.at(place), 4000, 1500 + 60 * i, 3));
			}
		}
		// Far enough over that the holes of both tunnels do not meet.
		int distance = rock ? 11 : 2 * config.holeDepth + 2;
		for (int i = distance; i < distance + 8; i++) {
			BlockPos place = anchor.relative(shift, i);
			if (!canStand(place)) continue;
			next = place;
			doing = Doing.TURN;
			return push(new WalkTask(bot, Goal.at(place), 4000, 3000, 3));
		}
		next = anchor;
		doing = Doing.NOTHING;
		finishTurn();
		return Result.RUNNING;
	}

	private void finishTurn() {
		doing = Doing.TURN;
		finishStep(Result.FAIL, PokeMine.config());
	}

	private boolean canStand(BlockPos feet) {
		return bot.terrain.loaded(feet) && clearable(feet) && clearable(feet.above())
			&& (bot.terrain.floor(feet.below()) || PokeMine.config().bridge && bot.terrain.open(feet.below()));
	}

	private boolean clearable(BlockPos pos) {
		return bot.terrain.open(pos) || bot.terrain.breakable(pos);
	}

	@Override
	public Component status() {
		if (!onLevel) return text(level < bot.feet().getY() ? "down" : "level", level);
		if (bot.needsFuel()) return text("fuel");
		return text("tunnel");
	}
}
