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
 * Crafts something by clicking the items into the grid, the way a player does.
 *
 * <p>Every change of the grid makes the server send back what the grid and the inventory looked like at that moment.
 * With a slow connection that is out of date when it arrives. So all clicks that belong together are made in one tick,
 * and nothing is decided until the answer to the last one is here.
 */
public final class CraftTask extends Task {
	private static final int MAX_CLICKS = 300, TRIES = 3;

	private enum Step { FILL, RESULT, TAKEN, CLEAN }

	private final Recipe recipe;
	private final int times;
	private Step step = Step.FILL;
	private boolean taken, failed;
	/** Ticks since the last click, how many the server took to answer, and how often the grid was filled. */
	private int since, answer, tries;
	private int before;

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
		since++;
		switch (step) {
			case FILL -> {
				tries++;
				step = Step.RESULT;
				for (int i = 0; i < MAX_CLICKS; i++) if (!fill(menu)) break;
				since = 0;
			}
			case RESULT -> {
				if (Compat.id(menu.slots.get(0).getItem()).equals(recipe.result()) && isFull(menu)) {
					answer = since;
					bot.answered(answer);
					taken = true;
					before = bot.inv.count(recipe.result());
					click(menu, 0, 0, Click.QUICK_MOVE);
					since = 0;
					step = Step.TAKEN;
				} else if (since > 30 + 2 * bot.lag()) {
					bot.debug("No {} came out of the crafting grid", recipe.result());
					failed = tries >= TRIES;
					step = failed ? Step.CLEAN : Step.FILL;
				}
			}
			case TAKEN -> {
				// The server works out how many it really is. Until it answers, the grid may still look full.
				boolean all = bot.inv.count(recipe.result()) >= before + times * recipe.count() && isEmpty(menu);
				if (since < answer + 4 || !all && since < 60 + 2 * answer) return Result.RUNNING;
				failed = bot.inv.count(recipe.result()) <= before;
				step = Step.CLEAN;
			}
			case CLEAN -> {
				// Put back whatever is left, so nothing falls on the ground when the grid closes.
				if (!isEmpty(menu) || !menu.getCarried().isEmpty()) {
					if (since < bot.lag() + 4) return Result.RUNNING;
					since = 0;
					if (tries++ < TRIES * 2) {
						for (int i = 0; i < MAX_CLICKS; i++) if (clean(menu)) break;
						return Result.RUNNING;
					}
				}
				if (menu != player.inventoryMenu) player.closeContainer();
				bot.debug("Crafting {} {}", recipe.result(), failed ? "failed" : "worked");
				bot.chores.crafted(recipe.result(), !failed);
				return failed ? Result.FAIL : Result.SUCCESS;
			}
		}
		return Result.RUNNING;
	}

	/** Whether every slot of the grid holds enough of the right thing. */
	private boolean isFull(AbstractContainerMenu menu) {
		for (int i = 0; i < recipe.cells().size(); i++) {
			Predicate<String> wanted = recipe.cells().get(i);
			ItemStack there = menu.slots.get(i + 1).getItem();
			if (wanted == null ? !there.isEmpty() : there.getCount() < times || !wanted.test(Compat.id(there))) return false;
		}
		return true;
	}

	private boolean isEmpty(AbstractContainerMenu menu) {
		for (int i = 0; i < recipe.cells().size(); i++) if (!menu.slots.get(i + 1).getItem().isEmpty()) return false;
		return true;
	}

	/** Does the next click toward a full grid. Returns whether there is more to do. */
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
		if (missing < 0) return false;
		ItemStack there = menu.slots.get(missing + 1).getItem();
		Predicate<String> wanted = recipe.cells().get(missing);
		int source = bot.inv.find(there.isEmpty() ? wanted : Compat.id(there)::equals);
		if (source < 0) return false;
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
