package cc.noahwilliams.pokemine.data;

import cc.noahwilliams.pokemine.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * A building block PokeMine can collect, and how to get it.
 *
 * @param id the finished block
 * @param where how PokeMine looks for it
 * @param sources the blocks that are mined for it
 * @param raw what the sources drop without Silk Touch
 * @param steps what turns the drop into the finished block
 * @param silkOnly whether the source drops nothing without Silk Touch
 */
public record BuildBlock(String id, Where where, List<String> sources, String raw, List<Step> steps, boolean silkOnly) {
	/** Where a block is found. */
	public enum Where {
		/** Makes up whole layers underground, so digging out a room is enough. */
		ROCK,
		/** Comes in patches underground, so PokeMine digs poke holes until it hits one. */
		PATCH,
		/** Lies on the surface, so PokeMine walks to it. */
		SURFACE
	}

	/** One furnace or 2x2 crafting step. Smelting is one to one; crafting turns four into {@code count}. */
	public record Step(boolean smelt, String in, String out, int count) {
		/** How many finished items come from one that goes in. */
		public double ratio() {
			return smelt ? 1 : count / 4.0;
		}
	}

	/** How Silk Touch changes what the sources drop. */
	public enum Silk {
		/** It makes no difference. */
		NEUTRAL,
		/** It saves steps. */
		HELPS,
		/** It gives a block that is no use for this. */
		HURTS,
		/** Nothing drops without it. */
		NEEDED
	}

	private static final List<BuildBlock> TABLE = new ArrayList<>();
	private static List<BuildBlock> available;

	static {
		// Stone
		add("cobblestone", Where.ROCK, "cobblestone", List.of("stone", "cobblestone"));
		add("stone", Where.ROCK, "cobblestone", List.of("stone", "cobblestone"), smelt("stone"));
		add("smooth_stone", Where.ROCK, "cobblestone", List.of("stone", "cobblestone"), smelt("stone"), smelt("smooth_stone"));
		add("stone_bricks", Where.ROCK, "cobblestone", List.of("stone", "cobblestone"), smelt("stone"), craft("stone_bricks", 4));
		// Deepslate
		add("cobbled_deepslate", Where.ROCK, "cobbled_deepslate", List.of("deepslate", "cobbled_deepslate"));
		add("deepslate", Where.ROCK, "cobbled_deepslate", List.of("deepslate", "cobbled_deepslate"), smelt("deepslate"));
		add("polished_deepslate", Where.ROCK, "cobbled_deepslate", List.of("deepslate", "cobbled_deepslate"), craft("polished_deepslate", 4));
		add("deepslate_bricks", Where.ROCK, "cobbled_deepslate", List.of("deepslate", "cobbled_deepslate"), craft("polished_deepslate", 4), craft("deepslate_bricks", 4));
		add("deepslate_tiles", Where.ROCK, "cobbled_deepslate", List.of("deepslate", "cobbled_deepslate"), craft("polished_deepslate", 4), craft("deepslate_bricks", 4), craft("deepslate_tiles", 4));
		// Patches in stone
		simple(Where.PATCH, "granite", "diorite", "andesite", "tuff", "calcite", "dripstone_block", "sulfur", "cinnabar");
		add("polished_granite", Where.PATCH, "granite", List.of("granite"), craft("polished_granite", 4));
		add("polished_diorite", Where.PATCH, "diorite", List.of("diorite"), craft("polished_diorite", 4));
		add("polished_andesite", Where.PATCH, "andesite", List.of("andesite"), craft("polished_andesite", 4));
		add("polished_tuff", Where.PATCH, "tuff", List.of("tuff"), craft("polished_tuff", 4));
		add("tuff_bricks", Where.PATCH, "tuff", List.of("tuff"), craft("polished_tuff", 4), craft("tuff_bricks", 4));
		add("polished_sulfur", Where.PATCH, "sulfur", List.of("sulfur"), craft("polished_sulfur", 4));
		add("polished_cinnabar", Where.PATCH, "cinnabar", List.of("cinnabar"), craft("polished_cinnabar", 4));
		simple(Where.PATCH, "smooth_basalt", "amethyst_block", "obsidian");
		// Sand and soil
		simple(Where.SURFACE, "sand", "red_sand");
		add("glass", Where.SURFACE, "sand", List.of("sand"), smelt("glass"));
		add("sandstone", Where.SURFACE, "sandstone", List.of("sandstone"));
		add("smooth_sandstone", Where.SURFACE, "sandstone", List.of("sandstone"), smelt("smooth_sandstone"));
		add("cut_sandstone", Where.SURFACE, "sandstone", List.of("sandstone"), craft("cut_sandstone", 4));
		add("red_sandstone", Where.SURFACE, "red_sandstone", List.of("red_sandstone"));
		add("smooth_red_sandstone", Where.SURFACE, "red_sandstone", List.of("red_sandstone"), smelt("smooth_red_sandstone"));
		add("gravel", Where.SURFACE, "gravel", List.of("gravel"));
		add("dirt", Where.SURFACE, "dirt", List.of("dirt", "grass_block"));
		simple(Where.SURFACE, "mud", "moss_block", "pale_moss_block");
		add("clay", Where.SURFACE, "clay_ball", List.of("clay"), craft("clay", 1));
		add("terracotta", Where.SURFACE, "clay_ball", List.of("clay"), craft("clay", 1), smelt("terracotta"));
		add("bricks", Where.SURFACE, "clay_ball", List.of("clay"), smelt("brick"), craft("bricks", 1));
		TABLE.add(new BuildBlock("packed_ice", Where.SURFACE, List.of("packed_ice"), "packed_ice", List.of(), true));
		TABLE.add(new BuildBlock("blue_ice", Where.SURFACE, List.of("blue_ice"), "blue_ice", List.of(), true));
		// Nether and End
		simple(Where.ROCK, "netherrack");
		add("nether_bricks", Where.ROCK, "netherrack", List.of("netherrack"), smelt("nether_brick"), craft("nether_bricks", 1));
		simple(Where.PATCH, "basalt", "blackstone", "magma_block");
		add("polished_blackstone", Where.PATCH, "blackstone", List.of("blackstone"), craft("polished_blackstone", 4));
		add("polished_blackstone_bricks", Where.PATCH, "blackstone", List.of("blackstone"), craft("polished_blackstone", 4), craft("polished_blackstone_bricks", 4));
		simple(Where.SURFACE, "soul_sand", "soul_soil");
		simple(Where.ROCK, "end_stone");
		add("end_stone_bricks", Where.ROCK, "end_stone", List.of("end_stone"), craft("end_stone_bricks", 4));
	}

	private static Step smelt(String out) {
		return new Step(true, null, out, 1);
	}

	private static Step craft(String out, int count) {
		return new Step(false, null, out, count);
	}

	private static void simple(Where where, String... ids) {
		for (String id : ids) add(id, where, id, List.of(id));
	}

	/** Each step takes what the one before it made. */
	private static void add(String id, Where where, String raw, List<String> sources, Step... steps) {
		List<Step> chain = new ArrayList<>();
		String in = raw;
		for (Step step : steps) {
			chain.add(new Step(step.smelt, in, step.out, step.count));
			in = step.out;
		}
		if (!in.equals(id)) throw new IllegalStateException(id + " ends as " + in);
		TABLE.add(new BuildBlock(id, where, sources, raw, List.copyOf(chain), false));
	}

	/** The building blocks that exist in this Minecraft version. */
	public static List<BuildBlock> all() {
		if (available == null) available = TABLE.stream().filter(b -> Compat.item(b.id) != null && Compat.item(b.raw) != null).toList();
		return available;
	}

	/** Whether this world has everything it takes. Blocks of the next version may need an experimental data pack. */
	public boolean enabled() {
		return chain().stream().allMatch(Compat::enabled);
	}

	public static BuildBlock byId(String id) {
		for (BuildBlock block : all()) if (block.id.equals(id)) return block;
		return null;
	}

	/** Every item on the way from the drop to the finished block. */
	public List<String> chain() {
		List<String> chain = new ArrayList<>(List.of(raw));
		for (Step step : steps) chain.add(step.out);
		return chain;
	}

	/** How many finished blocks one of these items makes, or 0 when it is not used. */
	public double worth(String item) {
		int from = chain().lastIndexOf(item);
		if (from < 0) return 0;
		double worth = 1;
		for (int i = from; i < steps.size(); i++) worth *= steps.get(i).ratio();
		return worth;
	}

	public Silk silk() {
		if (silkOnly) return Silk.NEEDED;
		String source = sources.get(0);
		if (source.equals(raw)) return Silk.NEUTRAL;
		return chain().contains(source) ? Silk.HELPS : Silk.HURTS;
	}

	public boolean needsFurnace(boolean silk) {
		int from = silk && silk() == Silk.HELPS ? chain().indexOf(sources.get(0)) : 0;
		return steps.subList(from, steps.size()).stream().anyMatch(Step::smelt);
	}

	public Component name() {
		return Component.translatable("block.minecraft." + id);
	}
}
