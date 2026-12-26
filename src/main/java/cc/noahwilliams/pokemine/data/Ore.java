package cc.noahwilliams.pokemine.data;

import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;

/**
 * An ore the player can choose.
 *
 * @param icon the item shown for it
 * @param blocks the blocks that count as this ore
 * @param drops the items it can drop, with and without Silk Touch
 * @param bestY the feet level with the most of it in a normal world, or null when it does not generate in one
 * @param oldBestY the same for a world that ends at Y 0, like all of them before Minecraft 1.18. Lava lakes fill the caves up to Y 10 there
 */
public record Ore(String id, String icon, List<String> blocks, List<String> drops, Integer bestY, Integer oldBestY) {
	/** Every ore, the most valuable first. The order also decides which one the "best level" option goes for. */
	public static final List<Ore> ALL = List.of(
		new Ore("ancient_debris", "ancient_debris", List.of("ancient_debris"), List.of("ancient_debris"), null, null),
		ore("diamond", "diamond", -58, 12),
		ore("emerald", "emerald", 232, 20),
		ore("gold", "raw_gold", -17, 20, "raw_gold_block"),
		ore("lapis", "lapis_lazuli", -1, 16),
		ore("redstone", "redstone", -58, 12),
		ore("iron", "raw_iron", 15, 40, "raw_iron_block"),
		ore("copper", "raw_copper", 47, 47, "raw_copper_block"),
		ore("coal", "coal", 95, 50),
		new Ore("quartz", "quartz", List.of("nether_quartz_ore"), List.of("quartz", "nether_quartz_ore"), null, null),
		new Ore("nether_gold", "gold_nugget", List.of("nether_gold_ore", "gilded_blackstone"), List.of("gold_nugget", "nether_gold_ore", "gilded_blackstone"), null, null)
	);

	private static Ore ore(String id, String drop, int bestY, int oldBestY) {
		return new Ore(id, drop, List.of(id + "_ore", "deepslate_" + id + "_ore"), List.of(drop, id + "_ore", "deepslate_" + id + "_ore"), bestY, oldBestY);
	}

	private static Ore ore(String id, String drop, int bestY, int oldBestY, String rawBlock) {
		return new Ore(id, drop, List.of(id + "_ore", "deepslate_" + id + "_ore", rawBlock), List.of(drop, id + "_ore", "deepslate_" + id + "_ore", rawBlock), bestY, oldBestY);
	}

	public static Ore byId(String id) {
		for (Ore ore : ALL) if (ore.id.equals(id)) return ore;
		return null;
	}

	/**
	 * The feet level for the most valuable of these ores, or null when none of them is found in the Overworld.
	 *
	 * @param bottom the lowest level of the world
	 */
	public static Integer bestLevel(Set<String> wanted, int bottom) {
		for (Ore ore : ALL) {
			// Emeralds are only found inside mountains, so they do not decide unless they are all that is wanted.
			if (!wanted.contains(ore.id) || ore.bestY == null || ore.id.equals("emerald") && wanted.size() > 1) continue;
			return bottom < 0 ? ore.bestY : ore.oldBestY;
		}
		return null;
	}

	/** The ore this block belongs to, or null. */
	public static Ore ofBlock(String block) {
		for (Ore ore : ALL) if (ore.blocks.contains(block)) return ore;
		return null;
	}

	public Component name() {
		return Component.translatable("pokemine.ore." + id);
	}
}
