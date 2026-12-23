package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Compat.Click;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

/** Puts the loot into a chest from the inventory and leaves the chest behind. */
public final class StoreTask extends Task {
	private int slot, stored, wait;
	private boolean opened;

	public StoreTask(Bot bot) {
		super(bot);
	}

	@Override
	public Result tick() {
		if (takeChildResult() == Result.FAIL) return Result.FAIL;
		if (!(player().containerMenu instanceof ChestMenu)) {
			if (opened) return stored > 0 ? Result.SUCCESS : Result.FAIL;
			opened = true;
			wait = 3;
			return push(new StationTask(bot, "chest", null));
		}
		AbstractContainerMenu menu = player().containerMenu;
		if (wait-- > 0) return Result.RUNNING;
		while (slot < Inv.SIZE) {
			ItemStack stack = bot.inv.get(slot);
			String id = Compat.id(stack);
			// Coal and iron are left in the inventory as far as crafting may need them.
			boolean keep = stack.isEmpty() || !bot.isLoot(id) || Inv.isCoal(id) && bot.inv.count(Inv::isCoal) - stack.getCount() < 32
				|| id.equals("iron_ingot") && bot.inv.count("iron_ingot") - stack.getCount() < 6;
			if (keep) {
				slot++;
				continue;
			}
			int before = stack.getCount();
			Compat.click(menu.containerId, Inv.menuSlot(menu, player(), slot), 0, Click.QUICK_MOVE, player());
			int moved = before - bot.inv.get(slot).getCount();
			if (moved > 0) {
				stored += moved;
				bot.session().stored(id, moved);
			}
			slot++;
			wait = 1;
			return Result.RUNNING;
		}
		// The chest stays here, so it must not be packed up later.
		BlockPos chest = null;
		for (BlockPos station : bot.stations()) if (Compat.id(bot.terrain.state(station).getBlock()).equals("chest")) chest = station;
		if (chest != null) {
			bot.stations().remove(chest);
			if (stored > 0) bot.session().chest(chest);
		}
		player().closeContainer();
		return Result.RUNNING;
	}

	@Override
	public Component status() {
		return text("storing");
	}

	@Override
	public void end() {
		if (player() != null && player().containerMenu != player().inventoryMenu) player().closeContainer();
	}
}
