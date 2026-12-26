package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.compat.Compat;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Answers questions about blocks: what can be walked through, stood on or broken safely. */
public final class Terrain {
	/** Blocks without a collision shape that still must not be walked into. */
	private static final Set<String> NO_ENTRY = Set.of("cobweb", "fire", "soul_fire", "sweet_berry_bush", "wither_rose",
		"nether_portal", "end_portal", "end_gateway", "powder_snow", "tripwire", "tripwire_hook", "bubble_column", "sulfur_spike");
	/** Blocks that are never broken: silverfish, things worth keeping, and things that call a warden. */
	private static final Set<String> NEVER_BREAK = Set.of("spawner", "trial_spawner", "vault", "budding_amethyst",
		"sculk", "sculk_catalyst", "sculk_sensor", "sculk_shrieker", "calibrated_sculk_sensor", "reinforced_deepslate", "fire", "soul_fire",
		"nether_portal", "end_portal", "end_portal_frame", "turtle_egg", "sniffer_egg", "tnt", "respawn_anchor", "crafting_table",
		"potent_sulfur");
	/** Blocks that hurt or stick when stood on. */
	private static final Set<String> BAD_FLOOR = Set.of("magma_block", "cactus", "campfire", "soul_campfire", "pointed_dripstone",
		"honey_block", "slime_block", "farmland", "turtle_egg", "tnt", "sulfur_spike");

	private final Map<Block, Byte> traits = new IdentityHashMap<>();

	private static final int ENTRY = 1, BREAK = 2, FLOOR = 4;

	/** Blocks that could not be broken when PokeMine tried, for example in a protected area. */
	private final it.unimi.dsi.fastutil.longs.LongOpenHashSet stubborn = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

	/** Remembers not to try to break this block again. */
	public void avoid(BlockPos pos) {
		stubborn.add(pos.asLong());
	}

	void forget() {
		stubborn.clear();
	}

	private int traits(Block block) {
		Byte known = traits.get(block);
		if (known == null) {
			String id = Compat.id(block);
			int value = 0;
			if (!NO_ENTRY.contains(id)) value |= ENTRY;
			if (!NEVER_BREAK.contains(id) && !id.startsWith("infested_") && !id.endsWith("_bed") && !id.endsWith("_door")) value |= BREAK;
			if (!BAD_FLOOR.contains(id)) value |= FLOOR;
			traits.put(block, known = (byte) value);
		}
		return known;
	}

	public ClientLevel level() {
		return Minecraft.getInstance().level;
	}

	public BlockState state(BlockPos pos) {
		return level().getBlockState(pos);
	}

	public boolean loaded(BlockPos pos) {
		return level().getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
	}

	/** Whether no light gets here at all, so that mobs may appear. */
	public boolean dark(BlockPos pos) {
		return level().getBrightness(LightLayer.BLOCK, pos) == 0 && level().getBrightness(LightLayer.SKY, pos) == 0;
	}

	/** Whether standing on this block burns. */
	public boolean hot(BlockPos pos) {
		return state(pos).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
	}

	public boolean lava(BlockPos pos) {
		return state(pos).getFluidState().is(FluidTags.LAVA);
	}

	public boolean water(BlockPos pos) {
		return state(pos).getFluidState().is(FluidTags.WATER);
	}

	/** Whether the player's body fits here without touching anything harmful. Water does not count as open. */
	public boolean open(BlockPos pos) {
		BlockState state = state(pos);
		if (state.isAir()) return true;
		return state.getFluidState().isEmpty() && passable(state, pos);
	}

	/** Like {@link #open}, but water is fine too. */
	public boolean openOrWater(BlockPos pos) {
		BlockState state = state(pos);
		return state.isAir() || !state.getFluidState().is(FluidTags.LAVA) && passable(state, pos);
	}

	private boolean passable(BlockState state, BlockPos pos) {
		return (traits(state.getBlock()) & ENTRY) != 0 && state.getCollisionShape(level(), pos).isEmpty();
	}

	/** Whether the player can stand on this block. */
	public boolean floor(BlockPos pos) {
		BlockState state = state(pos);
		return (traits(state.getBlock()) & FLOOR) != 0 && (state.isFaceSturdy(level(), pos, Direction.UP) || state.is(BlockTags.LEAVES));
	}

	/** Whether this block is lower than others, like soul sand. Whoever stands on it is in the way of a block placed next to it. */
	public boolean low(BlockPos pos) {
		return floor(pos) && state(pos).getCollisionShape(level(), pos).max(Direction.Axis.Y) < 1;
	}

	/** Whether something can be put on top of this block. Unlike the player, a torch does not stay on leaves. */
	public boolean supports(BlockPos pos) {
		return floor(pos) && !state(pos).is(BlockTags.LEAVES);
	}

	/** Whether this is a part of a tree. */
	boolean tree(BlockPos pos) {
		BlockState state = state(pos);
		return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES);
	}

	/** Whether breaking this block would let lava out, also by bringing down sand or gravel that holds it back. */
	public boolean touchesLava(BlockPos pos) {
		if (nextToLava(pos) || columnHoldsLava(pos.relative(Direction.UP))) return true;
		// Sand and gravel can hang in the air until something changes beside them.
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos side = pos.relative(d);
			if (falls(side) && open(side.relative(Direction.DOWN)) && columnHoldsLava(side)) return true;
		}
		return false;
	}

	private boolean nextToLava(BlockPos pos) {
		for (Direction d : Direction.values()) if (lava(pos.relative(d))) return true;
		return false;
	}

	/** Whether there is lava next to the sand or gravel that starts here and goes up from here. */
	private boolean columnHoldsLava(BlockPos pos) {
		for (int i = 0; i < 64 && falls(pos); i++) {
			if (nextToLava(pos)) return true;
			pos = pos.relative(Direction.UP);
		}
		return false;
	}

	public boolean touchesWater(BlockPos pos) {
		for (Direction d : Direction.values()) if (d != Direction.DOWN && water(pos.relative(d))) return true;
		return false;
	}

	/** Whether PokeMine may break this block: it can be broken, is nobody's chest and holds back no lava. */
	public boolean breakable(BlockPos pos) {
		BlockState state = state(pos);
		return !state.isAir() && state.getFluidState().isEmpty() && (traits(state.getBlock()) & BREAK) != 0
			&& state.getDestroySpeed(level(), pos) >= 0 && !state.hasBlockEntity() && loaded(pos) && !stubborn.contains(pos.asLong()) && !touchesLava(pos);
	}

	public boolean falls(BlockPos pos) {
		return state(pos).getBlock() instanceof FallingBlock;
	}

	/** Whether sand or gravel is falling into this block right now. */
	public boolean fallingInto(BlockPos pos) {
		return !level().getEntitiesOfClass(FallingBlockEntity.class, new AABB(pos).expandTowards(0, 4, 0)).isEmpty();
	}
}
