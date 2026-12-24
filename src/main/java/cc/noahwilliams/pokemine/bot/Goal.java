package cc.noahwilliams.pokemine.bot;

import net.minecraft.core.BlockPos;

/** Where a path should end. */
public interface Goal {
	/** Whether standing here is good enough. */
	boolean reached(int x, int y, int z);

	/** A rough cost from here to the goal. */
	double distance(int x, int y, int z);

	private static double estimate(int dx, int dy, int dz) {
		return 9 * (Math.abs(dx) + Math.abs(dz)) + 13 * Math.abs(dy);
	}

	/** Exactly this place. */
	static Goal at(BlockPos pos) {
		return new Goal() {
			@Override
			public boolean reached(int x, int y, int z) {
				return x == pos.getX() && y == pos.getY() && z == pos.getZ();
			}

			@Override
			public double distance(int x, int y, int z) {
				return estimate(pos.getX() - x, pos.getY() - y, pos.getZ() - z);
			}
		};
	}

	/** Somewhere from which this block can be mined, but not on top of it. */
	static Goal nextTo(BlockPos pos) {
		return new Goal() {
			@Override
			public boolean reached(int x, int y, int z) {
				int side = Math.abs(pos.getX() - x) + Math.abs(pos.getZ() - z), up = pos.getY() - y;
				return side == 1 && up >= -1 && up <= 2 || side == 0 && up == 2;
			}

			@Override
			public double distance(int x, int y, int z) {
				int up = pos.getY() - y;
				return estimate(pos.getX() - x, up > 2 ? up - 2 : Math.min(up + 1, 0), pos.getZ() - z);
			}
		};
	}

	/** Close enough to pick up an item that lies here. */
	static Goal touching(BlockPos pos) {
		return new Goal() {
			@Override
			public boolean reached(int x, int y, int z) {
				int up = pos.getY() - y;
				return Math.abs(pos.getX() - x) + Math.abs(pos.getZ() - z) <= 1 && up >= 0 && up <= 1;
			}

			@Override
			public double distance(int x, int y, int z) {
				return estimate(pos.getX() - x, pos.getY() - y, pos.getZ() - z);
			}
		};
	}

	/** Anywhere with air to breathe. */
	static Goal air(Terrain terrain) {
		return new Goal() {
			@Override
			public boolean reached(int x, int y, int z) {
				return !terrain.water(new BlockPos(x, y + 1, z));
			}

			@Override
			public double distance(int x, int y, int z) {
				return 0;
			}
		};
	}

	/** Anywhere with a floor that does no harm. */
	static Goal safeFloor(Terrain terrain) {
		return new Goal() {
			@Override
			public boolean reached(int x, int y, int z) {
				return terrain.floor(new BlockPos(x, y - 1, z));
			}

			@Override
			public double distance(int x, int y, int z) {
				return 0;
			}
		};
	}

	/** Anywhere on this level. */
	static Goal level(int level) {
		return new Goal() {
			@Override
			public boolean reached(int x, int y, int z) {
				return y == level;
			}

			@Override
			public double distance(int x, int y, int z) {
				return 40 * Math.abs(level - y);
			}
		};
	}
}
