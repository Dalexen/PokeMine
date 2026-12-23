package cc.noahwilliams.pokemine.bot;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

/**
 * Finds wanted blocks that are really in the open. It spreads out from the player through air and water, and only
 * reports blocks that touch the space it has reached. Ores inside solid rock are never reported, so this is not X-ray.
 */
public final class Scanner {
	private static final int MAX_CELLS = 9000;

	private final Terrain terrain;

	Scanner(Terrain terrain) {
		this.terrain = terrain;
	}

	/**
	 * @param from where the player's head or feet are
	 * @param around the middle of the area to look in
	 * @param radius how far to look sideways from the middle
	 * @param down how far to look below the middle
	 * @param up how far to look above the middle
	 */
	public List<BlockPos> exposed(BlockPos from, BlockPos around, int radius, int down, int up, Set<Block> wanted) {
		List<BlockPos> found = new ArrayList<>();
		if (wanted.isEmpty()) return found;
		LongOpenHashSet seen = new LongOpenHashSet();
		LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
		for (BlockPos start : new BlockPos[] {from, from.above()}) {
			if (seen.add(start.asLong())) queue.enqueue(start.asLong());
		}
		BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
		int cells = 0;
		while (!queue.isEmpty() && cells++ < MAX_CELLS) {
			long cell = queue.dequeueLong();
			for (Direction d : Direction.values()) {
				next.set(BlockPos.getX(cell) + d.getStepX(), BlockPos.getY(cell) + d.getStepY(), BlockPos.getZ(cell) + d.getStepZ());
				if (Math.abs(next.getX() - around.getX()) > radius || Math.abs(next.getZ() - around.getZ()) > radius
					|| next.getY() < around.getY() - down || next.getY() > around.getY() + up) continue;
				if (!seen.add(next.asLong())) continue;
				var state = terrain.state(next);
				if (wanted.contains(state.getBlock())) found.add(next.immutable());
				else if (state.isAir() || state.getCollisionShape(terrain.level(), next).isEmpty()) queue.enqueue(next.asLong());
			}
		}
		return found;
	}
}
