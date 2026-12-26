package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.task.CraftTask;
import cc.noahwilliams.pokemine.bot.task.SequenceTask;
import cc.noahwilliams.pokemine.bot.task.SmeltTask;
import cc.noahwilliams.pokemine.bot.task.StationTask;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.data.Recipe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Works out what can be crafted from the inventory, down to logs, and in which order. */
public final class Supplies {
	private static final int TABLE = 4, FURNACE = 8;

	private final Bot bot;
	private final Inv inv;

	Supplies(Bot bot) {
		this.bot = bot;
		this.inv = bot.inv;
	}

	private static Component status(String key) {
		return Component.translatable("pokemine.status." + key);
	}

	/**
	 * The steps that turn wood into sticks and a crafting table.
	 *
	 * @param sticks how many sticks are needed
	 * @param table whether a crafting table is needed
	 * @param extra how many planks are needed on top of that
	 * @return the steps, which may be none, or null when there is not enough wood
	 */
	private List<Task> wood(int sticks, boolean table, int extra) {
		List<Task> steps = new ArrayList<>();
		int stickCrafts = (Math.max(0, sticks - inv.count("stick")) + 3) / 4;
		boolean makeTable = table && inv.count("crafting_table") == 0 && StationTask.tableInReach(bot) == null;
		int planks = stickCrafts * 2 + (makeTable ? TABLE : 0) + extra - inv.count(Inv::isPlanks);
		for (int slot = 0; slot < Inv.SIZE && planks > 0; slot++) {
			String id = Compat.id(inv.get(slot));
			if (!Inv.isLog(id)) continue;
			Recipe recipe = Recipe.planks(id);
			int times = Math.min(inv.get(slot).getCount(), (planks + recipe.count() - 1) / recipe.count());
			steps.add(new CraftTask(bot, recipe, times));
			planks -= times * recipe.count();
		}
		if (planks > 0) return null;
		if (stickCrafts > 0) steps.add(new CraftTask(bot, Recipe.sticks(), stickCrafts));
		if (makeTable) steps.add(new CraftTask(bot, Recipe.craftingTable(), 1));
		return steps;
	}

	private List<Task> wood(int sticks, boolean table) {
		return wood(sticks, table, 0);
	}

	private Task sequence(String status, List<Task> steps, Task... last) {
		if (steps == null) return null;
		steps.addAll(List.of(last));
		return new SequenceTask(bot, status(status), steps);
	}

	/**
	 * Makes a pickaxe.
	 *
	 * @param iron whether it has to be good enough for diamonds
	 */
	public Task pickaxe(boolean iron) {
		boolean diamond = PokeMine.config().diamondTools && inv.count("diamond") >= 3;
		if (!iron && inv.count(Inv::isCobble) >= 3) {
			return sequence("tools", wood(2, true), new CraftTask(bot, Recipe.pickaxe("stone", Inv::isCobble), 1));
		}
		if (hasIron()) return ironPickaxe();
		if (diamond) return sequence("tools", wood(2, true), new CraftTask(bot, Recipe.pickaxe("diamond", "diamond"::equals), 1));
		return iron ? null : woodenPickaxe();
	}

	/** Good enough to get the first cobblestone. */
	private Task woodenPickaxe() {
		return sequence("tools", wood(2, true, 3), new CraftTask(bot, Recipe.pickaxe("wooden", Inv::isPlanks), 1));
	}

	private boolean hasIron() {
		return inv.count("iron_ingot") >= 3 || canSmeltIron(3);
	}

	private Task ironPickaxe() {
		List<Task> steps = wood(2, true);
		if (steps == null) return null;
		int missing = 3 - inv.count("iron_ingot");
		if (missing > 0) {
			if (inv.count("furnace") == 0) steps.add(new CraftTask(bot, Recipe.furnace(), 1));
			steps.add(new SmeltTask(bot, "raw_iron", "iron_ingot", missing));
		}
		return sequence("tools", steps, new CraftTask(bot, Recipe.pickaxe("iron", "iron_ingot"::equals), 1));
	}

	/**
	 * Makes one or two stone pickaxes, or a wooden one to get the first cobblestone, so that better ones are not worn out
	 * on plain rock.
	 *
	 * @param only whether there is no other pickaxe. Otherwise it is more careful with the wood.
	 */
	public Task cheapPickaxe(boolean only) {
		// The last sticks are for an iron pickaxe, if one is still needed.
		int later = bot.wantsIronPickaxe() && bot.tools.pickaxeUses(true, false) == 0 ? 2 : 0;
		int cobble = inv.count(Inv::isCobble);
		if (cobble < 3) return wood((only ? 4 : 6) + later, true, 3) != null ? woodenPickaxe() : null;
		if (wood(2 + later, true) == null) return null;
		int amount = cobble >= 6 && inv.freeSlots() > 3 && wood(4 + later, true) != null ? 2 : 1;
		return sequence("tools", wood(2 * amount, true), new CraftTask(bot, Recipe.pickaxe("stone", Inv::isCobble), amount));
	}

	/** Makes an iron pickaxe to spare a better one, but only from wood that is left over after a stone one. */
	public Task spareIronPickaxe() {
		return hasIron() && wood(4, true) != null ? ironPickaxe() : null;
	}

	private boolean canSmeltIron(int needed) {
		return PokeMine.config().smelt && inv.count("iron_ingot") + inv.count("raw_iron") >= needed && inv.count(Inv::isCoal) > 0
			&& (inv.count("furnace") > 0 || inv.count(Inv::isCobble) >= FURNACE);
	}

	/** Makes a stone sword, but only from wood that is left over after two more pickaxes. */
	public Task sword() {
		if (inv.count(Inv::isCobble) < 2 || wood(5, true) == null) return null;
		return sequence("tools", wood(1, true), new CraftTask(bot, Recipe.sword("stone", Inv::isCobble), 1));
	}

	public Task shovel() {
		if (inv.count(Inv::isCobble) < 1 || wood(4, true) == null) return null;
		return sequence("tools", wood(2, true), new CraftTask(bot, Recipe.shovel("stone", Inv::isCobble), 1));
	}

	/** Makes up to 16 torches, and leaves enough wood for a pickaxe and the fuel for what still has to be smelted. */
	public Task torches() {
		boolean noIron = bot.wantsIronPickaxe() && bot.tools.pickaxeUses(true, false) == 0;
		int coal = inv.count(Inv::isCoal) - (PokeMine.config().smelt && (noIron || bot.building() != null) ? 1 : 0);
		for (int crafts = Math.min(4, coal); crafts > 0; crafts--) {
			if (wood(crafts + 2, true) == null) continue;
			return sequence("torches", wood(crafts, false), new CraftTask(bot, Recipe.torches(), crafts));
		}
		return null;
	}

	/** Smelts something, crafting furnaces for it when there is cobblestone to spare. */
	public Task smelt(String in, String out, int amount) {
		if (inv.count(Inv::isCoal) == 0) return null;
		int have = inv.count("furnace"), wanted = Math.max(1, Math.min(PokeMine.config().furnaces, (amount + 31) / 32));
		int make = Math.min(wanted - have, inv.count(Inv::isCobble) / FURNACE);
		if (have + make <= 0) return null;
		List<Task> steps = make > 0 ? wood(0, true) : new ArrayList<>();
		if (steps == null) {
			// Without a crafting table the furnaces that are there have to do.
			if (have == 0) return null;
			steps = new ArrayList<>();
			make = 0;
		}
		if (make > 0) steps.add(new CraftTask(bot, Recipe.furnace(), make));
		return sequence("smelt", steps, new SmeltTask(bot, in, out, Math.min(amount, 64 * (have + make))));
	}

	/** Whether smelting could start as soon as there is fuel. */
	public boolean canGetFurnace() {
		return inv.count("furnace") > 0 || wood(0, true) != null;
	}

	/** How many pickaxes could still be made from the wood in the inventory. */
	public int spareHandles() {
		int spare = 0;
		while (spare < 32 && wood((spare + 1) * 2, true) != null) spare++;
		return spare;
	}
}
