package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Compat.Click;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** The player's inventory. Slots 0 to 8 are the hotbar, 9 to 35 the rest. */
public final class Inv {
	public static final int SIZE = 36;
	private static final Set<String> COBBLE = Set.of("cobblestone", "cobbled_deepslate", "blackstone");

	private LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	public ItemStack get(int slot) {
		return player().getInventory().getItem(slot);
	}

	/** Counts items. The predicate gets the item id. */
	public int count(Predicate<String> which) {
		int count = 0;
		for (int i = 0; i < SIZE; i++) {
			ItemStack stack = get(i);
			if (!stack.isEmpty() && which.test(Compat.id(stack))) count += stack.getCount();
		}
		return count;
	}

	public int count(String id) {
		return count(id::equals);
	}

	/** The first slot with such an item, the hotbar first, or -1. */
	public int find(Predicate<String> which) {
		for (int i = 0; i < SIZE; i++) {
			ItemStack stack = get(i);
			if (!stack.isEmpty() && which.test(Compat.id(stack))) return i;
		}
		return -1;
	}

	public int freeSlots() {
		int free = 0;
		for (int i = 0; i < SIZE; i++) if (get(i).isEmpty()) free++;
		return free;
	}

	/** How many more of an item fit in, counting free slots and stacks that are not full. */
	public int roomFor(String id) {
		int room = 0;
		for (int i = 0; i < SIZE; i++) {
			ItemStack stack = get(i);
			if (stack.isEmpty()) room += 64;
			else if (Compat.id(stack).equals(id)) room += stack.getMaxStackSize() - stack.getCount();
		}
		return room;
	}

	/**
	 * Takes the item in a slot into the main hand. Swaps it into the hotbar first if it is not there.
	 *
	 * @return whether it is in the hand now. If not, call this again on the next tick.
	 */
	public boolean hold(int slot) {
		LocalPlayer player = player();
		if (slot < 9) {
			if (Compat.selectedSlot(player) != slot) Compat.selectSlot(player, slot);
			return true;
		}
		if (player.containerMenu != player.inventoryMenu) player.closeContainer();
		int target = leastImportantHotbarSlot();
		Compat.click(player.inventoryMenu.containerId, slot, target, Click.SWAP, player);
		Compat.selectSlot(player, target);
		return false;
	}

	private int leastImportantHotbarSlot() {
		int best = 0, bestValue = Integer.MAX_VALUE;
		for (int i = 0; i < 9; i++) {
			ItemStack stack = get(i);
			int value = stack.isEmpty() ? 0 : importance(stack);
			if (value < bestValue) {
				best = i;
				bestValue = value;
			}
		}
		return best;
	}

	private static int importance(ItemStack stack) {
		if (stack.getMaxDamage() > 0) return 4;
		if (Compat.nutrition(stack) > 0 || Compat.id(stack).equals("torch")) return 3;
		return stack.getItem() instanceof net.minecraft.world.item.BlockItem ? 1 : 2;
	}

	/** Where an inventory slot is inside the menu that is open. */
	public static int menuSlot(AbstractContainerMenu menu, LocalPlayer player, int slot) {
		if (menu == player.inventoryMenu) return slot < 9 ? 36 + slot : slot;
		// Every other menu ends with the 27 main slots and the 9 hotbar slots.
		int start = menu.slots.size() - 36;
		return slot < 9 ? start + 27 + slot : start + slot - 9;
	}

	// Kinds of items

	public static boolean isCobble(String id) {
		return COBBLE.contains(id);
	}

	public static boolean isLog(String id) {
		return id.endsWith("_log") || id.endsWith("_wood") || id.endsWith("_stem") && !id.contains("mushroom") && !id.contains("melon") && !id.contains("pumpkin")
			|| id.endsWith("_hyphae") || id.equals("bamboo_block") || id.equals("stripped_bamboo_block");
	}

	public static boolean isPlanks(String id) {
		return id.endsWith("_planks");
	}

	public static boolean isCoal(String id) {
		return id.equals("coal") || id.equals("charcoal");
	}

	/** Blocks that are fine to leave behind when bridging a gap. */
	public static boolean isFiller(String id) {
		return isCobble(id) || Set.of("netherrack", "dirt", "tuff", "andesite", "diorite", "granite", "stone", "deepslate", "end_stone", "basalt").contains(id);
	}
}
