package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Compat.Click;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;

/** Smelts a batch in one or more furnaces and waits next to them until it is done. */
public final class SmeltTask extends Task {
	private static final int INPUT = 0, FUEL = 1, OUTPUT = 2;
	private static final int TICKS_PER_ITEM = 200, ITEMS_PER_COAL = 8;

	private static final class Furnace {
		BlockPos pos;
		int items, ticksLeft;
		boolean loaded;
	}

	private final String in, out;
	private final int amount;
	private final List<Furnace> furnaces = new ArrayList<>();
	private int current = -1, done;
	private boolean prepared, taking;
	private int wait;

	public SmeltTask(Bot bot, String in, String out, int amount) {
		super(bot);
		this.in = in;
		this.out = out;
		this.amount = amount;
	}

	@Override
	public Result tick() {
		Result child = takeChildResult();
		if (!prepared) return prepare(child);
		for (Furnace furnace : furnaces) if (furnace.loaded && furnace.ticksLeft > 0) furnace.ticksLeft--;
		if (current >= 0) {
			Furnace furnace = furnaces.get(current);
			if (child == Result.FAIL) {
				// It is gone or out of reach. Go on with the others.
				furnaces.remove(current);
				current = -1;
				return Result.RUNNING;
			}
			if (!(player().containerMenu instanceof AbstractFurnaceMenu menu)) {
				current = -1;
				return Result.RUNNING;
			}
			if (wait-- > 0) return Result.RUNNING;
			if (taking ? empty(furnace, menu) : load(furnace, menu)) {
				player().closeContainer();
				current = -1;
				wait = 3;
			}
			return Result.RUNNING;
		}
		if (wait-- > 0) return Result.RUNNING;
		// Load what is not loaded, then empty what should be done.
		for (int i = 0; i < furnaces.size(); i++) {
			Furnace furnace = furnaces.get(i);
			if (!furnace.loaded) return open(i, false);
		}
		for (int i = 0; i < furnaces.size(); i++) {
			Furnace furnace = furnaces.get(i);
			if (furnace.items > 0 && furnace.ticksLeft <= 0) return open(i, true);
		}
		if (furnaces.stream().anyMatch(f -> f.items > 0)) return Result.RUNNING;
		return done > 0 ? Result.SUCCESS : Result.FAIL;
	}

	/** Shares the batch out between the furnaces and places them. */
	private Result prepare(Result child) {
		int room = Math.min(amount, bot.inv.count(in));
		int fuel = bot.inv.count(Inv::isCoal) * ITEMS_PER_COAL;
		int total = Math.min(room, fuel);
		if (total == 0) return Result.FAIL;
		int wanted = Math.max(1, Math.min(PokeMine.config().furnaces, (total + 31) / 32));
		if (child == Result.FAIL && furnaces.size() > 1 || furnaces.size() == wanted || !furnaces.isEmpty() && bot.inv.count("furnace") == 0) {
			if (child == Result.FAIL) furnaces.remove(furnaces.size() - 1);
			prepared = true;
			int left = Math.min(total, 64 * furnaces.size());
			for (int i = 0; i < furnaces.size(); i++) {
				// Multiples of eight, so no coal is wasted, except for the last one.
				int others = furnaces.size() - i;
				int share = others == 1 ? left : Math.min(left, (left / others + 7) / 8 * 8);
				furnaces.get(i).items = Math.min(64, share);
				left -= furnaces.get(i).items;
			}
			furnaces.removeIf(f -> f.items == 0);
			return Result.RUNNING;
		}
		if (child == Result.FAIL) return Result.FAIL;
		Furnace furnace = new Furnace();
		furnaces.add(furnace);
		return push(new PlaceFurnace(furnace));
	}

	/** Puts one furnace down and remembers where. */
	private final class PlaceFurnace extends Task {
		private final Furnace furnace;
		private final int known = SmeltTask.this.bot.stations().size();

		PlaceFurnace(Furnace furnace) {
			super(SmeltTask.this.bot);
			this.furnace = furnace;
		}

		@Override
		public Result tick() {
			if (player().containerMenu != player().inventoryMenu) {
				player().closeContainer();
				return Result.RUNNING;
			}
			Result child = takeChildResult();
			if (bot.stations().size() > known) {
				furnace.pos = bot.stations().get(bot.stations().size() - 1);
				return Result.SUCCESS;
			}
			if (child != null) return Result.FAIL;
			return push(new StationTask(bot, "furnace", null));
		}
	}

	private Result open(int index, boolean take) {
		current = index;
		taking = take;
		wait = 2;
		return push(new StationTask(bot, "furnace", furnaces.get(index).pos));
	}

	/** Puts in the next stack. Returns true when everything is in. */
	private boolean load(Furnace furnace, AbstractFurnaceMenu menu) {
		int coal = (furnace.items + ITEMS_PER_COAL - 1) / ITEMS_PER_COAL;
		if (!menu.getCarried().isEmpty()) {
			String id = Compat.id(menu.getCarried());
			boolean fuel = Inv.isCoal(id);
			int slot = fuel ? FUEL : INPUT, need = (fuel ? coal : furnace.items) - menu.slots.get(slot).getItem().getCount();
			if (need > 0) {
				click(menu, slot, menu.getCarried().getCount() <= need ? 0 : 1, Click.PICKUP);
			} else {
				putBack(menu);
			}
			return false;
		}
		ItemStack input = menu.slots.get(INPUT).getItem(), burning = menu.slots.get(FUEL).getItem();
		// Coal first: once both are in, the furnace starts to use it up.
		if (!menu.isLit() && burning.getCount() < coal && input.isEmpty()) {
			int slot = bot.inv.find(burning.isEmpty() ? Inv::isCoal : Compat.id(burning)::equals);
			if (slot >= 0) {
				click(menu, Inv.menuSlot(menu, player(), slot), 0, Click.PICKUP);
				return false;
			}
			if (burning.isEmpty()) {
				furnace.items = 0;
				furnace.loaded = true;
				return true;
			}
		}
		if (input.getCount() < furnace.items && !menu.isLit()) {
			int slot = bot.inv.find(in::equals);
			if (slot >= 0) {
				click(menu, Inv.menuSlot(menu, player(), slot), 0, Click.PICKUP);
				return false;
			}
		}
		furnace.items = Math.max(input.getCount(), menu.isLit() ? furnace.items : 0);
		furnace.ticksLeft = furnace.items * TICKS_PER_ITEM + 10;
		furnace.loaded = true;
		return true;
	}

	/** Takes out what is done. Returns true when there is nothing left to do here for now. */
	private boolean empty(Furnace furnace, AbstractFurnaceMenu menu) {
		if (!menu.getCarried().isEmpty()) {
			putBack(menu);
			return false;
		}
		ItemStack output = menu.slots.get(OUTPUT).getItem(), input = menu.slots.get(INPUT).getItem();
		if (!output.isEmpty()) {
			done += output.getCount();
			click(menu, OUTPUT, 0, Click.QUICK_MOVE);
			wait = 2;
			return false;
		}
		if (!input.isEmpty() && (menu.isLit() || !menu.slots.get(FUEL).getItem().isEmpty())) {
			// Slower than expected, for example because the server lags.
			furnace.items = input.getCount();
			furnace.ticksLeft = input.getCount() * TICKS_PER_ITEM / 2 + 20;
			return true;
		}
		for (int slot : new int[] {INPUT, FUEL}) {
			if (menu.slots.get(slot).getItem().isEmpty()) continue;
			click(menu, slot, 0, Click.QUICK_MOVE);
			wait = 2;
			return false;
		}
		furnace.items = 0;
		return true;
	}

	private void putBack(AbstractContainerMenu menu) {
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = bot.inv.get(i);
			if (stack.isEmpty() || ItemStack.isSameItem(stack, menu.getCarried()) && stack.getCount() + menu.getCarried().getCount() <= stack.getMaxStackSize()) {
				click(menu, Inv.menuSlot(menu, player(), i), 0, Click.PICKUP);
				return;
			}
		}
		click(menu, -999, 0, Click.PICKUP);
	}

	private void click(AbstractContainerMenu menu, int slot, int button, Click click) {
		Compat.click(menu.containerId, slot, button, click, player());
	}

	@Override
	public Component status() {
		int seconds = furnaces.stream().mapToInt(f -> f.ticksLeft).max().orElse(0) / 20;
		return text("smelting", new ItemStack(Compat.item(out)).getHoverName(), seconds / 60, String.format("%02d", seconds % 60));
	}

	@Override
	public void end() {
		if (player() != null && player().containerMenu != player().inventoryMenu) player().closeContainer();
	}
}
