package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.Config;
import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.task.JunkTask;
import cc.noahwilliams.pokemine.bot.task.PlaceTask;
import cc.noahwilliams.pokemine.bot.task.SequenceTask;
import cc.noahwilliams.pokemine.bot.task.StoreTask;
import cc.noahwilliams.pokemine.bot.task.WalkTask;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.data.BuildBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;

/** Things that have to be done between mining: new tools, room in the inventory, smelting and torches. */
public final class Chores {
	/** Free slots that crafting a tool from logs takes. */
	private static final int ROOM = 3;

	private final Bot bot;
	private final Inv inv;
	private BlockPos lastTorch;
	private boolean triedSword, triedShovel;
	/** When to try again after something did not work, so that it is not tried on every tick. */
	private int nextTool, nextStone, nextSmelt, nextTorch, nextStep;
	private int failedCrafts;
	/** How often it tried to make a stone or an iron pickaxe since there was one, to give up when that never works. */
	private int stoneTries, ironTries;

	Chores(Bot bot) {
		this.bot = bot;
		this.inv = bot.inv;
	}

	/**
	 * The next thing to do, or null to go on mining. Stops the bot when it cannot go on.
	 *
	 * @param away a block in the direction where things can be thrown
	 */
	public Task next(BlockPos away) {
		Config config = PokeMine.config();
		Task task = stepOff();
		if (task != null) return task;
		task = tools(config, away);
		if (task != null || !bot.isWorking()) return task;
		task = room(config, away);
		if (task != null || !bot.isWorking()) return task;
		task = process(config);
		if (task != null || !bot.isWorking()) return task;
		return torch(config);
	}

	/** A task that leaves a floor that burns, or null when there is no need. */
	public Task stepOff() {
		if (!bot.terrain.hot(bot.feet().below()) || bot.ticks() < nextStep) return null;
		nextStep = bot.ticks() + 100;
		return new WalkTask(bot, Goal.safeFloor(bot.terrain));
	}

	/** A task that makes a new tool in the middle of other work, or null when there is no need or no way to. */
	public Task newTool() {
		// Making one can take some digging as well, and must not start over because of that.
		return bot.isDoing(SequenceTask.class) ? null : tools(PokeMine.config(), null);
	}

	/** A task that makes a stone pickaxe in the middle of other work, so that a better one is not worn out, or null. */
	public Task cheapTool() {
		Config config = PokeMine.config();
		return bot.isDoing(SequenceTask.class) || !config.craftTools || bot.terrain.hot(bot.feet().below()) ? null : cheapPickaxe(config, bot.building(), null);
	}

	/** Stops when something needed cannot be crafted, for example because the server only allows known recipes. */
	public void crafted(String result, boolean worked) {
		BuildBlock block = bot.building();
		if (worked) failedCrafts = 0;
		else if ((result.endsWith("_pickaxe") && bot.tools.pickaxeUses(false, false) == 0 || block != null && block.chain().contains(result)) && ++failedCrafts >= 3) bot.finish(Bot.Ending.TOOLS, "recipe");
	}

	/** @param away where junk can be thrown to make room for tools, or null to keep it */
	private Task tools(Config config, BlockPos away) {
		BuildBlock block = bot.building();
		boolean withoutSilk = block != null && block.silk() == BuildBlock.Silk.HURTS;
		boolean needsPickaxe = block == null || block.where() != BuildBlock.Where.SURFACE || block.id().contains("sandstone") || block.id().contains("ice");
		if (needsPickaxe && inv != null && bot.tools.pickaxeUses(false, withoutSilk) == 0) {
			Task task = config.craftTools && config.savePickaxes ? bot.supplies.cheapPickaxe(true) : null;
			if (task == null && config.craftTools) task = bot.supplies.pickaxe(bot.wantsIronPickaxe());
			if (task == null && config.craftTools) task = bot.supplies.pickaxe(!bot.wantsIronPickaxe());
			if (task != null) return task;
			bot.finish(Bot.Ending.TOOLS, bot.tools.pickaxeUses(false, false) > 0 ? "silk" : config.craftTools ? "wood" : "tools");
			return null;
		}
		if (!config.craftTools) return null;
		if (config.savePickaxes && needsPickaxe) {
			Task task = cheapPickaxe(config, block, away);
			if (task != null) return task;
		}
		boolean noIron = bot.tools.pickaxeUses(true, false) == 0, spare = !noIron && config.savePickaxes && bot.tools.ironWouldHelp();
		if (!noIron && !spare) {
			ironTries = 0;
		} else if (bot.ticks() >= nextTool && ironTries < 3 && bot.wantsIronPickaxe() && (noIron || inv.freeSlots() >= ROOM)) {
			nextTool = bot.ticks() + 100;
			Task task = noIron ? bot.supplies.pickaxe(true) : bot.supplies.spareIronPickaxe();
			if (task != null) {
				ironTries++;
				return task;
			}
		}
		if (config.fight && !triedSword && !bot.tools.hasSword() && inv.count(Inv::isCobble) > 8) {
			triedSword = true;
			Task task = bot.supplies.sword();
			if (task != null) return task;
		}
		if (block != null && block.where() == BuildBlock.Where.SURFACE && !needsPickaxe && !triedShovel
			&& inv.find(id -> id.endsWith("_shovel")) < 0) {
			triedShovel = true;
			return bot.supplies.shovel();
		}
		return null;
	}

	/** A stone or wooden pickaxe when all that is left are better ones, or null. */
	private Task cheapPickaxe(Config config, BuildBlock block, BlockPos away) {
		if (bot.tools.hasCheapPickaxe()) {
			stoneTries = 0;
			return null;
		}
		// No use when Silk Touch does the work, and what is about to be smelted is not for tools.
		if (bot.ticks() < nextStone || stoneTries >= 3 || bot.enoughRaw() || block != null && block.silk() == BuildBlock.Silk.HELPS && bot.tools.hasSilkTouch()) return null;
		Task task = bot.supplies.cheapPickaxe(false);
		if (task == null) return null;
		nextStone = bot.ticks() + 100;
		if (inv.freeSlots() < ROOM) return away != null && config.dropJunk && JunkTask.next(bot) >= 0 ? new JunkTask(bot, away) : null;
		stoneTries++;
		return task;
	}

	private Task room(Config config, BlockPos away) {
		if (inv.freeSlots() > 1) return null;
		if (config.dropJunk && JunkTask.next(bot) >= 0) return new JunkTask(bot, away);
		if (inv.freeSlots() > 0 && bot.building() == null) return null;
		// Smelting and crafting first: smooth stone and the rest may stack better, and fuel gets used up.
		if (bot.ticks() >= nextSmelt) {
			Task task = processNow(config);
			if (task != null) return task;
		}
		if (config.useChests && inv.count("chest") > 0) return new StoreTask(bot);
		if (inv.freeSlots() == 0) bot.finish(Bot.Ending.FULL, "full");
		return null;
	}

	/** Turns raw blocks into finished ones once there are enough. */
	private Task process(Config config) {
		if (bot.building() == null || !bot.enoughRaw() || bot.ticks() < nextSmelt) return null;
		return processNow(config);
	}

	private Task processNow(Config config) {
		BuildBlock block = bot.building();
		if (block == null) return null;
		for (BuildBlock.Step step : block.steps()) {
			int have = inv.count(step.in());
			int wanted = have;
			if (config.blockAmount > 0) {
				// Only as many as are still missing, not counting what is already further along.
				double missing = config.blockAmount - bot.session().collected;
				for (String later : block.chain()) {
					if (!later.equals(block.id()) && !later.equals(step.in()) && block.worth(later) > 0 && block.chain().indexOf(later) > block.chain().indexOf(step.in())) {
						missing -= inv.count(later) * block.worth(later);
					}
				}
				wanted = Math.min(have, (int) Math.ceil(missing / block.worth(step.in()) - 1e-6));
			}
			if (wanted <= 0) continue;
			Task task;
			if (step.smelt()) {
				if (!config.smelt) return null;
				task = bot.supplies.smelt(step.in(), step.out(), wanted);
			} else {
				int times = Math.min(64, (wanted + 3) / 4);
				if (have < times * 4) times = have / 4;
				if (times == 0) continue;
				task = new cc.noahwilliams.pokemine.bot.task.CraftTask(bot, cc.noahwilliams.pokemine.data.Recipe.square(step.in(), step.out(), step.count()), times);
			}
			if (task == null) nextSmelt = bot.ticks() + 100;
			return task;
		}
		return null;
	}

	private Task torch(Config config) {
		if (!config.torches || bot.ticks() < nextTorch) return null;
		BlockPos feet = bot.feet();
		var level = bot.terrain.level();
		if (level.getBrightness(LightLayer.BLOCK, feet) > config.torchLight || level.getBrightness(LightLayer.SKY, feet) > 7) return null;
		if (lastTorch != null && lastTorch.distManhattan(feet) < 5 && Compat.id(bot.terrain.state(lastTorch).getBlock()).equals("torch")) return null;
		if (inv.count("torch") == 0) {
			Task task = config.craftTorches ? bot.supplies.torches() : null;
			if (task == null) nextTorch = bot.ticks() + 200;
			return task;
		}
		if (!bot.terrain.state(feet).isAir() || !bot.terrain.supports(feet.below())) return null;
		bot.debug("Torch at {}, light {}, last {} {}", feet.toShortString(), level.getBrightness(LightLayer.BLOCK, feet), lastTorch, lastTorch == null ? "" : Compat.id(bot.terrain.state(lastTorch).getBlock()));
		nextTorch = bot.ticks() + 20;
		return new PlaceTask(bot, "torch", List.of(feet), placed -> lastTorch = placed);
	}
}
