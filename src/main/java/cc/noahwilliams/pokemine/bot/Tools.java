package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.data.BuildBlock.Silk;
import cc.noahwilliams.pokemine.data.Ore;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Picks the right tool for a block, going by what it is worth, speed, durability and enchantments. */
public final class Tools {
	/** Pickaxes from best to worst. */
	private static final String[] TIERS = {"netherite", "diamond", "iron", "copper", "stone", "golden", "wooden"};
	private static final int STONE = 3, IRON = 5;

	private final Inv inv;

	Tools(Inv inv) {
		this.inv = inv;
	}

	/** How much there is to lose when a tool wears out. Enchanted ones are worth more than plain ones of better material. */
	private static int worth(ItemStack stack) {
		String id = Compat.id(stack);
		int worth = 0;
		for (int i = 0; i < TIERS.length; i++) if (id.startsWith(TIERS[i] + "_")) worth = TIERS.length - i;
		return stack.isEnchanted() ? worth + TIERS.length : worth;
	}

	/** Whether this is a plain pickaxe that costs next to nothing. */
	public static boolean cheap(ItemStack stack) {
		return Compat.id(stack).endsWith("_pickaxe") && worth(stack) <= STONE;
	}

	/** Uses left before the tool breaks. Things that cannot break have plenty. */
	public static int usesLeft(ItemStack stack) {
		return stack.getMaxDamage() > 0 ? stack.getMaxDamage() - stack.getDamageValue() : Integer.MAX_VALUE;
	}

	/** Whether a tool still has more uses than the player wants to keep in reserve. */
	public static boolean fit(ItemStack stack) {
		if (stack.getMaxDamage() <= 0) return true;
		// A reserve that is large for the tool would leave a wooden pickaxe with nothing.
		return usesLeft(stack) > Math.min(PokeMine.config().toolReserve, stack.getMaxDamage() / 4);
	}

	/**
	 * The inventory slot with the best tool for a block.
	 *
	 * @param silk what Silk Touch does to the thing that is wanted from this block
	 * @return the slot, or -1 when nothing here would make the block drop what is wanted
	 */
	public int best(BlockState state, Silk silk) {
		boolean ore = Ore.ofBlock(Compat.id(state.getBlock())) != null;
		int slot = best(state, silk, ore, false);
		// Worn tools are only used for ores that nothing else here can mine, and never until they break.
		return slot < 0 && ore ? best(state, silk, true, true) : slot;
	}

	private int best(BlockState state, Silk silk, boolean ore, boolean worn) {
		int best = -1;
		double bestScore = 0;
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = inv.get(i);
			if (stack.getMaxDamage() > 0 && (worn ? usesLeft(stack) < 2 : !fit(stack))) continue;
			if (state.requiresCorrectToolForDrops() && !stack.isCorrectToolForDrops(state)) continue;
			boolean silky = Compat.enchantment(stack, "silk_touch") > 0;
			if (silk == Silk.NEEDED && !silky || silk == Silk.HURTS && silky) continue;
			double speed = stack.getDestroySpeed(state);
			int efficiency = Compat.enchantment(stack, "efficiency");
			if (speed > 1) speed += efficiency > 0 ? efficiency * efficiency + 1 : 0;
			// Do not wear out things that are no faster than a hand.
			else if (stack.getMaxDamage() > 0) continue;
			double score = speed;
			// Between two that both do the job, the one that is worth less. A bare hand comes after all of them.
			if (PokeMine.config().savePickaxes && stack.getMaxDamage() > 0) score += 1000 * (2 * TIERS.length + 1 - worth(stack));
			if (silky) score += silk == Silk.HELPS ? 1_000_000 : -20;
			if (ore && PokeMine.config().preferFortune && !Compat.id(state.getBlock()).equals("ancient_debris")) score += 100_000 * Compat.enchantment(stack, "fortune");
			// Between equals, the one that is already in the hand or the hotbar.
			if (i == Compat.selectedSlot(net.minecraft.client.Minecraft.getInstance().player)) score += 0.2;
			else if (i < 9) score += 0.1;
			if (score > bestScore) {
				best = i;
				bestScore = score;
			}
		}
		return best;
	}

	/** The fastest speed at which anything in the inventory digs this block. */
	public double speed(BlockState state) {
		int slot = best(state, Silk.NEUTRAL);
		if (slot < 0) return 0;
		ItemStack stack = inv.get(slot);
		double speed = stack.getDestroySpeed(state);
		int efficiency = Compat.enchantment(stack, "efficiency");
		return speed > 1 && efficiency > 0 ? speed + efficiency * efficiency + 1 : speed;
	}

	/** The best weapon, or -1 to use whatever is in the hand. */
	public int weapon() {
		for (String kind : new String[] {"_sword", "_axe"}) {
			for (String tier : TIERS) {
				for (int i = 0; i < Inv.SIZE; i++) {
					ItemStack stack = inv.get(i);
					if (Compat.id(stack).equals(tier + kind) && fit(stack)) return i;
				}
			}
		}
		// Pickaxes are for mining, so one that is easy to replace has to do.
		int best = -1;
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = inv.get(i);
			if (!Compat.id(stack).endsWith("_pickaxe") || !fit(stack)) continue;
			if (best < 0 || (worth(stack) < worth(inv.get(best))) == PokeMine.config().savePickaxes && worth(stack) != worth(inv.get(best))) best = i;
		}
		return best;
	}

	public boolean hasSword() {
		for (int i = 0; i < Inv.SIZE; i++) if (Compat.id(inv.get(i)).endsWith("_sword") && fit(inv.get(i))) return true;
		return false;
	}

	private static boolean minesDiamonds(ItemStack stack) {
		String id = Compat.id(stack);
		return id.equals("iron_pickaxe") || id.equals("diamond_pickaxe") || id.equals("netherite_pickaxe");
	}

	/** Mining uses left on all pickaxes of at least this tier together, without the reserve. */
	public int pickaxeUses(boolean ironOrBetter, boolean withoutSilk) {
		long uses = 0;
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = inv.get(i);
			if (!Compat.id(stack).endsWith("_pickaxe") || !fit(stack)) continue;
			if (ironOrBetter && !minesDiamonds(stack)) continue;
			if (withoutSilk && Compat.enchantment(stack, "silk_touch") > 0) continue;
			uses += Math.min(usesLeft(stack), 100_000);
		}
		return (int) Math.min(uses, Integer.MAX_VALUE);
	}

	/** Whether the tool in this slot is a pickaxe to spare, and this is a block that a stone one could mine as well. */
	public boolean tooGoodFor(int slot, BlockState state) {
		if (slot < 0 || !PokeMine.config().savePickaxes || state.is(BlockTags.NEEDS_IRON_TOOL) || state.is(BlockTags.NEEDS_DIAMOND_TOOL)) return false;
		ItemStack stack = inv.get(slot);
		if (!Compat.id(stack).endsWith("_pickaxe") || cheap(stack)) return false;
		return Ore.ofBlock(Compat.id(state.getBlock())) == null || !PokeMine.config().preferFortune || Compat.enchantment(stack, "fortune") == 0;
	}

	/** Whether there is a plain pickaxe in good shape that costs next to nothing. */
	public boolean hasCheapPickaxe() {
		for (int i = 0; i < Inv.SIZE; i++) if (cheap(inv.get(i)) && fit(inv.get(i))) return true;
		return false;
	}

	/** Whether an iron pickaxe would spare a better one, because that is all there is for ores that need iron. */
	public boolean ironWouldHelp() {
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = inv.get(i);
			if (!minesDiamonds(stack) || !fit(stack)) continue;
			if (worth(stack) == IRON || PokeMine.config().preferFortune && Compat.enchantment(stack, "fortune") > 0) return false;
		}
		return true;
	}

	/** Whether any pickaxe in good shape has Silk Touch. */
	public boolean hasSilkTouch() {
		for (int i = 0; i < Inv.SIZE; i++) {
			ItemStack stack = inv.get(i);
			if (Compat.id(stack).endsWith("_pickaxe") && fit(stack) && Compat.enchantment(stack, "silk_touch") > 0) return true;
		}
		return false;
	}
}
