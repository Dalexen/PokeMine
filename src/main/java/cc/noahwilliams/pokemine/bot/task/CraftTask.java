package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Compat.Click;
import cc.noahwilliams.pokemine.data.Recipe;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Crafts something by clicking the items into the grid, the way a player does. It looks at the grid before every
 * click instead of following a script, so a slow server cannot get it out of step.
 */
public final class CraftTask extends Task {
	private static final int CLICKS_PER_TICK = 2;

	private final Recipe recipe;
	private final int times;
	/** The steps follow each other. Once the result is taken there is no way back to filling the grid. */
	private enum Step { FILL, TAKE, WAIT, CLEAN }

	private Step step = Step.FILL;
	private boolean taken, failed;
	private int wait, empty, before;

	/** @param times how often to craft it, at most 64 */
	public CraftTask(Bot bot, Recipe recipe, int times) {
		super(bot);
		this.recipe = recipe;
		this.times = Math.min(64, times);
	}

	@Override
	public Result tick() {
		var player = player();
		if (takeChildResult() == Result.FAIL) return Result.FAIL;
		AbstractContainerMenu menu = player.containerMenu;
		if (recipe.table() ? !(menu instanceof CraftingMenu) : menu != player.inventoryMenu) {
			if (taken || failed) return failed ? Result.FAIL : Result.SUCCESS;
			if (menu != player.inventoryMenu) {
				player.closeContainer();
				return Result.RUNNING;
			}
			return push(new StationTask(bot, "crafting_table", null));
		}
		switch (step) {
			case FILL -> {
				for (int i = 0; i < CLICKS_PER_TICK; i++) if (!fill(menu)) break;
			}
			case TAKE -> {
				if (Compat.id(menu.slots.get(0).getItem()).equals(recipe.result())) {
					taken = true;
					before = bot.inv.count(recipe.result());
					wait = 0;
					step = Step.WAIT;
					click(menu, 0, 0, Click.QUICK_MOVE);
				} else if (++empty > 40 + bot.lag()) {
					bot.debug("No {} came out of the crafting grid", recipe.result());
					failed = true;
					step = Step.CLEAN;
				} else {
					// The grid is checked again in between, because a slow server may still correct it.
					step = Step.FILL;
				}
			}
			case WAIT -> {
				// The server works out how many it really is. Until it answers, the grid may still look full.
				boolean all = bot.inv.count(recipe.result()) >= before + times * recipe.count() && isEmpty(menu);
				if (++wait < 6 + bot.lag() || !all && wait < 60 + bot.lag()) return Result.RUNNING;
				failed = bot.inv.count(recipe.result()) <= before;
				wait = 0;
				step = Step.CLEAN;
			}
			case CLEAN -> {
				// Put back whatever is left, so nothing falls on the ground when the grid closes.
				if (!clean(menu) && ++wait < 100) return Result.RUNNING;
				if (menu != player.inventoryMenu) player.closeContainer();
				bot.chores.crafted(recipe.result(), !failed);
				return failed ? Result.FAIL : Result.SUCCESS;
			}
		}
		return Result.RUNNING;
	}

	private boolean isEmpty(AbstractContainerMenu menu) {
		for (int i = 0; i < recipe.cells().size(); i++) if (!menu.slots.get(i + 1).getItem().isEmpty()) return false;
		return true;
	}

	/** Does the next click toward a full grid. Returns whether there is more to do in this tick. */
	private boolean fill(AbstractContainerMenu menu) {
		ItemStack carried = menu.getCarried();
		int missing = -1;
		for (int i = 0; i < recipe.cells().size(); i++) {
			Predicate<String> wanted = recipe.cells().get(i);
			if (wanted == null) continue;
			ItemStack there = menu.slots.get(i + 1).getItem();
			int lacking = times - there.getCount();
			if (lacking <= 0) continue;
			if (!carried.isEmpty() && wanted.test(Compat.id(carried)) && (there.isEmpty() || Compat.id(there).equals(Compat.id(carried)))) {
				// The whole stack at once when it fits, otherwise one by one.
				click(menu, i + 1, carried.getCount() <= lacking ? 0 : 1, Click.PICKUP);
				return true;
			}
			if (missing < 0) missing = i;
		}
		if (!carried.isEmpty()) {
			putBack(menu);
			return true;
		}
		if (missing < 0) {
			step = Step.TAKE;
			return false;
		}
		ItemStack there = menu.slots.get(missing + 1).getItem();
		Predicate<String> wanted = recipe.cells().get(missing);
		int source = bot.inv.find(there.isEmpty() ? wanted : Compat.id(there)::equals);
		if (source < 0) {
			failed = true;
			step = Step.CLEAN;
			return false;
		}
		click(menu, Inv.menuSlot(menu, player(), source), 0, Click.PICKUP);
		return true;
	}

	private boolean clean(AbstractContainerMenu menu) {
		if (!menu.getCarried().isEmpty()) {
			putBack(menu);
			return false;
		}
		for (int i = 0; i < recipe.cells().size(); i++) {
			if (menu.slots.get(i + 1).getItem().isEmpty()) continue;
			if (bot.inv.freeSlots() == 0) return true;
			click(menu, i + 1, 0, Click.QUICK_MOVE);
			return false;
		}
		return true;
	}

	private void putBack(AbstractContainerMenu menu) {
		ItemStack carried = menu.getCarried();
		int target = -1;
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = bot.inv.get(i);
			if (stack.isEmpty() && target < 0) target = i;
			if (ItemStack.isSameItem(stack, carried) && stack.getCount() + carried.getCount() <= stack.getMaxStackSize()) {
				target = i;
				break;
			}
		}
		if (target < 0) click(menu, -999, 0, Click.PICKUP);
		else click(menu, Inv.menuSlot(menu, player(), target), 0, Click.PICKUP);
	}

	private void click(AbstractContainerMenu menu, int slot, int button, Click click) {
		Compat.click(menu.containerId, slot, button, click, player());
	}

	@Override
	public Component status() {
		var item = Compat.item(recipe.result());
		return text("crafting", item == null ? recipe.result() : new ItemStack(item).getHoverName());
	}

	@Override
	public void end() {
		if (player() != null && player().containerMenu != player().inventoryMenu) player().closeContainer();
	}
}
