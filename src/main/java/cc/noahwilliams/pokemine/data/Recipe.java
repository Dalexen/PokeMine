package cc.noahwilliams.pokemine.data;

import cc.noahwilliams.pokemine.bot.Inv;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * A crafting recipe that PokeMine lays out by hand, so it works without the recipe book and in every version.
 *
 * @param result the item that comes out
 * @param count how many come out at once
 * @param table whether it needs a crafting table
 * @param cells the ingredient for every slot of the grid, row by row, with null for empty slots
 */
public record Recipe(String result, int count, boolean table, List<Predicate<String>> cells) {
	private static final Predicate<String> STICK = "stick"::equals;

	/** Each character stands for one slot: M for the material, S for a stick and a dot for nothing. */
	private static Recipe of(String result, int count, String pattern, Predicate<String> material) {
		List<Predicate<String>> cells = new ArrayList<>();
		for (char c : pattern.toCharArray()) cells.add(c == 'M' ? material : c == 'S' ? STICK : null);
		return new Recipe(result, count, pattern.length() > 4, cells);
	}

	/** Planks from one kind of log. */
	public static Recipe planks(String log) {
		String wood = log.replace("stripped_", "").replaceAll("_(log|wood|stem|hyphae|block)$", "");
		return of(wood + "_planks", log.contains("bamboo") ? 2 : 4, "M...", log::equals);
	}

	public static Recipe sticks() {
		return of("stick", 4, "M.M.", Inv::isPlanks);
	}

	public static Recipe craftingTable() {
		return of("crafting_table", 1, "MMMM", Inv::isPlanks);
	}

	public static Recipe torches() {
		return of("torch", 4, "M.S.", Inv::isCoal);
	}

	public static Recipe furnace() {
		return of("furnace", 1, "MMMM.MMMM", Inv::isCobble);
	}

	public static Recipe pickaxe(String tier, Predicate<String> material) {
		return of(tier + "_pickaxe", 1, "MMM.S..S.", material);
	}

	public static Recipe sword(String tier, Predicate<String> material) {
		return of(tier + "_sword", 1, ".M..M..S.", material);
	}

	public static Recipe shovel(String tier, Predicate<String> material) {
		return of(tier + "_shovel", 1, ".M..S..S.", material);
	}

	/** Four of the same item in a square. */
	public static Recipe square(String in, String out, int count) {
		return of(out, count, "MMMM", in::equals);
	}
}
