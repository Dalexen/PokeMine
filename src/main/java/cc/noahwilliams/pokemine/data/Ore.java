package cc.noahwilliams.pokemine.data;

import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * An ore the player can choose.
 *
 * @param icon the item shown for it
 * @param blocks the blocks that count as this ore
 * @param drops the items it can drop, with and without Silk Touch
 * @param bestY the feet level with the most of it in a normal world, or null when it does not generate in one
 */
public record Ore(String id, String icon, List<String> blocks, List<String> drops, Integer bestY) {
	/** Every ore, the most valuable first. The order also decides which one the "best level" option goes for. */
	public static final List<Ore> ALL = List.of(
		new Ore("ancient_debris", "ancient_debris", List.of("ancient_debris"), List.of("ancient_debris"), null),
		ore("diamond", "diamond", -58),
		ore("emerald", "emerald", 232),
		ore("gold", "raw_gold", -17, "raw_gold_block"),
		ore("lapis", "lapis_lazuli", -1),
		ore("redstone", "redstone", -58),
		ore("iron", "raw_iron", 15, "raw_iron_block"),
		ore("copper", "raw_copper", 47, "raw_copper_block"),
		ore("coal", "coal", 95),
		new Ore("quartz", "quartz", List.of("nether_quartz_ore"), List.of("quartz", "nether_quartz_ore"), null),
		new Ore("nether_gold", "gold_nugget", List.of("nether_gold_ore", "gilded_blackstone"), List.of("gold_nugget", "nether_gold_ore", "gilded_blackstone"), null)
	);

	private static Ore ore(String id, String drop, int bestY) {
		return new Ore(id, drop, List.of(id + "_ore", "deepslate_" + id + "_ore"), List.of(drop, id + "_ore", "deepslate_" + id + "_ore"), bestY);
	}

	private static Ore ore(String id, String drop, int bestY, String rawBlock) {
		return new Ore(id, drop, List.of(id + "_ore", "deepslate_" + id + "_ore", rawBlock), List.of(drop, id + "_ore", "deepslate_" + id + "_ore", rawBlock), bestY);
	}

	public static Ore byId(String id) {
		for (Ore ore : ALL) if (ore.id.equals(id)) return ore;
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
