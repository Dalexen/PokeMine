package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Task;
import cc.noahwilliams.pokemine.compat.Compat;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Eats the most filling food in the inventory. */
public final class EatTask extends Task {
	private static final Set<String> NOT_FOOD = Set.of("rotten_flesh", "spider_eye", "poisonous_potato", "pufferfish", "chicken",
		"suspicious_stew", "chorus_fruit", "golden_apple", "enchanted_golden_apple", "ominous_bottle");

	private int ticks, before = -1;

	public EatTask(Bot bot) {
		super(bot);
	}

	/** The slot with the best food, or -1. */
	public static int food(Bot bot) {
		int best = -1, most = 0;
		for (int i = 0; i < cc.noahwilliams.pokemine.bot.Inv.SIZE; i++) {
			ItemStack stack = bot.inv.get(i);
			if (stack.isEmpty() || NOT_FOOD.contains(Compat.id(stack))) continue;
			int nutrition = Compat.nutrition(stack);
			if (nutrition > most) {
				best = i;
				most = nutrition;
			}
		}
		return best;
	}

	@Override
	public Result tick() {
		var player = player();
		int level = player.getFoodData().getFoodLevel();
		if (before < 0) before = level;
		if (level > before) return Result.SUCCESS;
		if (++ticks > 120) return Result.FAIL;
		if (player.isUsingItem()) {
			bot.controls.use = true;
			return Result.RUNNING;
		}
		int slot = food(bot);
		if (slot < 0) return Result.FAIL;
		if (!bot.inv.hold(slot) || ticks % 5 != 0) return Result.RUNNING;
		mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
		bot.controls.use = player.isUsingItem();
		return Result.RUNNING;
	}

	@Override
	public Component status() {
		return text("eating");
	}
}
