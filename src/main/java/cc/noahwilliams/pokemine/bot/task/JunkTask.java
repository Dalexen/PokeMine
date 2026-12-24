package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.bot.Tools;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Compat.Click;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Throws away blocks that nobody asked for, backward so they are not picked up again. */
public final class JunkTask extends Task {
	private static final Set<String> JUNK = Set.of("cobblestone", "cobbled_deepslate", "stone", "deepslate", "granite", "diorite", "andesite",
		"tuff", "calcite", "dripstone_block", "pointed_dripstone", "dirt", "gravel", "flint", "sand", "red_sand", "sandstone", "clay_ball",
		"netherrack", "basalt", "smooth_basalt", "blackstone", "magma_block", "soul_sand", "soul_soil", "end_stone", "rotten_flesh",
		"spider_eye", "poisonous_potato", "sulfur", "cinnabar");
	/** Cobblestone and the like kept for bridges, furnaces and tools. */
	private static final int KEEP = 64;

	private final BlockPos away;
	private int wait;

	/** @param away a block in the direction to throw things */
	public JunkTask(Bot bot, BlockPos away) {
		super(bot);
		this.away = away;
	}

	/** The next slot to throw out, or -1. */
	public static int next(Bot bot) {
		int cobble = bot.inv.count(Inv::isCobble), filler = bot.inv.count(Inv::isFiller);
		for (int i = Inv.SIZE - 1; i >= 0; i--) {
			ItemStack stack = bot.inv.get(i);
			String id = Compat.id(stack);
			// Worn stone pickaxes pile up, and are not worth repairing.
			if (Tools.cheap(stack) && !Tools.fit(stack) && bot.tools.pickaxeUses(false, false) > 0) return i;
			if (stack.isEmpty() || !JUNK.contains(id) || bot.isLoot(id)) continue;
			if (Inv.isCobble(id) && cobble - stack.getCount() < KEEP) continue;
			if (Inv.isFiller(id) && !Inv.isCobble(id) && filler - stack.getCount() < KEEP) continue;
			return i;
		}
		return -1;
	}

	@Override
	public Result tick() {
		if (player().containerMenu != player().inventoryMenu) {
			player().closeContainer();
			return Result.RUNNING;
		}
		int slot = next(bot);
		if (slot < 0) return Result.SUCCESS;
		if (!bot.look.at(player(), Vec3.atCenterOf(away).add(0, 1.4, 0)) || wait-- > 0) return Result.RUNNING;
		Compat.click(player().inventoryMenu.containerId, Inv.menuSlot(player().inventoryMenu, player(), slot), 1, Click.THROW, player());
		wait = 2;
		return Result.RUNNING;
	}

	@Override
	public Component status() {
		return text("junk");
	}
}
