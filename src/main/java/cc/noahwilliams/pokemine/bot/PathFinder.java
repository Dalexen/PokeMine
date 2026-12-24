package cc.noahwilliams.pokemine.bot;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An A* search over the places where the player can stand. It may dig, climb one block at a time, drop up to three
 * blocks and bridge gaps. It never lets lava or water in by breaking a block, and keeps its head above water. Costs
 * are roughly in ticks.
 */
public final class PathFinder {
	private static final double WALK = 4.6;
	/** The extra cost of cutting off a way that is already there. */
	private static final double CUT = 40;
	/** The extra cost of a dark cave when digging would be safer, and of coming into view of mobs that cannot be fought. */
	private static final double DARK = 100, LAIR = 150;
	/** The extra cost of a place where it got stuck before. */
	private static final double TROUBLE = 400;
	private static final int LAIR_SIZE = 10;
	private static final double NEVER = Double.POSITIVE_INFINITY;
	private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	/**
	 * A way through the world.
	 *
	 * @param cells where the player's feet go, starting with where they are now
	 * @param complete whether it reaches the goal or only gets closer to it
	 */
	public record Path(List<BlockPos> cells, boolean complete) {}

	private static final class Node {
		final int x, y, z;
		double cost = NEVER, total;
		Node from;
		boolean done;
		/** Blocks used for bridging on the way here. */
		int bridged;

		Node(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	private final Terrain terrain;
	private final Tools tools;
	private final Map<BlockState, Double> digTimes = new IdentityHashMap<>();
	private final Long2DoubleOpenHashMap clearCosts = new Long2DoubleOpenHashMap();
	private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
	private final PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> Double.compare(a.total, b.total));
	private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
	private final int filler;
	private Set<BlockPos> lairs = Set.of(), trouble = Set.of();
	private boolean shy;
	private BlockPos start;
	private Goal goal;
	/** Whether the player's head is in water already. Otherwise it never goes there. */
	private boolean diving;
	/** Whether the player stands in water. Otherwise it never lets water in. */
	private boolean wet;

	/** @param filler how many blocks may be used for bridging */
	public PathFinder(Terrain terrain, Tools tools, int filler) {
		this.terrain = terrain;
		this.tools = tools;
		this.filler = filler;
		clearCosts.defaultReturnValue(-1);
	}

	/**
	 * Makes it take detours.
	 *
	 * @param lairs places to stay away from
	 * @param shy whether to stay out of water and dark caves as well, because mobs live there
	 */
	public PathFinder avoiding(Set<BlockPos> lairs, boolean shy) {
		this.lairs = lairs;
		this.shy = shy;
		return this;
	}

	/** @param trouble places that it could not get to on an earlier try */
	public PathFinder without(Set<BlockPos> trouble) {
		this.trouble = trouble;
		return this;
	}

	/**
	 * Looks for the cheapest way to the goal.
	 *
	 * @param maxNodes how many places to try before settling for the closest one
	 * @param maxCost gives up on ways that are more expensive than this
	 * @return the way, or null when there is none
	 */
	public Path find(BlockPos start, Goal goal, int maxNodes, double maxCost) {
		this.goal = goal;
		this.start = start;
		diving = terrain.water(start.above());
		wet = diving || terrain.water(start);
		Node first = node(start.getX(), start.getY(), start.getZ());
		first.cost = 0;
		first.total = goal.distance(first.x, first.y, first.z);
		queue.add(first);
		Node closest = first;
		double closestDistance = first.total;
		int tried = 0;
		while (!queue.isEmpty() && tried++ < maxNodes) {
			Node node = queue.poll();
			if (node.done) continue;
			node.done = true;
			if (goal.reached(node.x, node.y, node.z)) return new Path(trace(node), true);
			double distance = goal.distance(node.x, node.y, node.z);
			if (distance < closestDistance) {
				closest = node;
				closestDistance = distance;
			}
			if (node.cost > maxCost) continue;
			for (Direction d : SIDES) expand(node, d);
			climbDown(node);
		}
		return closest == first ? null : new Path(trace(closest), false);
	}

	private Node node(int x, int y, int z) {
		long key = BlockPos.asLong(x, y, z);
		Node node = nodes.get(key);
		if (node == null) nodes.put(key, node = new Node(x, y, z));
		return node;
	}

	private void offer(Node from, int x, int y, int z, double cost, int bridged) {
		if (cost == NEVER) return;
		if (terrain.water(at.set(x, y + 1, z))) {
			if (!diving) return;
			cost += 40;
		}
		if (!trouble.isEmpty() && trouble.contains(at.set(x, y, z))) cost += TROUBLE;
		Node node = node(x, y, z);
		double total = from.cost + cost;
		if (node.done || total >= node.cost - 1e-6) return;
		node.cost = total;
		node.total = total + goal.distance(x, y, z);
		node.from = from;
		node.bridged = bridged;
		// The old entry stays in the queue and is skipped through "done".
		queue.add(node);
	}

	private void expand(Node n, Direction d) {
		int x = n.x + d.getStepX(), z = n.z + d.getStepZ(), y = n.y;
		at.set(x, y, z);
		if (!terrain.loaded(at)) return;
		double head = clear(x, y + 1, z), feet = clear(x, y, z);

		// Straight ahead, or down if there is nothing to stand on.
		if (head + feet < NEVER) {
			if (floor(x, y - 1, z)) {
				offer(n, x, y, z, WALK + head + feet + danger(x, y, z) + (head + feet > 0 && undermines(n, x, y, y + 1, z) ? CUT : 0), n.bridged);
				// Down a step by digging away the floor in front.
				double below = clear(x, y - 1, z);
				if (below < NEVER && floor(x, y - 2, z)) offer(n, x, y - 1, z, WALK + 2 + head + feet + below + danger(x, y - 1, z) + (undermines(n, x, y - 1, y + 1, z) ? CUT : 0), n.bridged);
			} else {
				for (int drop = 1; drop <= 3; drop++) {
					if (!terrain.openOrWater(at.set(x, y - drop, z))) break;
					if (floor(x, y - drop - 1, z)) {
						offer(n, x, y - drop, z, WALK + head + feet + drop * (3 + danger(x, y - drop, z)), n.bridged);
						break;
					}
				}
				if (n.bridged < filler && terrain.state(at.set(x, y - 1, z)).canBeReplaced() && !terrain.low(at.set(n.x, y - 1, n.z))) {
					offer(n, x, y, z, WALK + 14 + head + feet + danger(x, y, z), n.bridged + 1);
				}
			}
		}
		// Up a step.
		if (floor(x, y, z)) {
			double cost = clear(n.x, y + 2, n.z) + clear(x, y + 1, z) + clear(x, y + 2, z);
			if (cost < NEVER) offer(n, x, y + 1, z, WALK + 4 + cost + danger(x, y + 1, z), n.bridged);
		}
	}

	/**
	 * Whether digging out these blocks takes away the floor of a place to stand, either one on the way here or one that
	 * is in the world already. Without this, stairs that turn back become a shaft that nobody can climb.
	 */
	private boolean undermines(Node n, int x, int low, int high, int z) {
		Node step = n.from;
		for (int i = 0; i < 12 && step != null; i++, step = step.from) {
			if (step.x == x && step.z == z && step.y > low && step.y <= high + 1) return true;
		}
		for (int y = low; y <= high; y++) {
			if (floor(x, y, z) && terrain.open(at.set(x, y + 1, z)) && terrain.open(at.set(x, y + 2, z))) return true;
		}
		return false;
	}

	/** Straight down, but only out of a tree or off a pillar. Anywhere else, stairs are better because they also lead up. */
	private void climbDown(Node n) {
		if (!floor(n.x, n.y - 2, n.z) || !terrain.tree(at.set(n.x, n.y - 1, n.z)) && !pillar(n)) return;
		double below = clear(n.x, n.y - 1, n.z);
		if (below < NEVER) offer(n, n.x, n.y - 1, n.z, 8 + below + danger(n.x, n.y - 1, n.z), n.bridged);
	}

	private boolean pillar(Node n) {
		for (Direction d : SIDES) {
			for (int down = 1; down <= 4; down++) if (floor(n.x + d.getStepX(), n.y - down, n.z + d.getStepZ())) return false;
		}
		return true;
	}

	private boolean floor(int x, int y, int z) {
		return terrain.floor(at.set(x, y, z));
	}

	/** The time it takes to make a block passable. */
	private double clear(int x, int y, int z) {
		long key = BlockPos.asLong(x, y, z);
		double known = clearCosts.get(key);
		if (known >= 0) return known;
		at.set(x, y, z);
		double cost;
		if (terrain.open(at)) cost = 0;
		else if (terrain.openOrWater(at)) cost = 12;
		else if (!terrain.breakable(at)) cost = NEVER;
		else {
			cost = digTime(terrain.state(at));
			// It would flood the way.
			if (terrain.touchesWater(at)) cost = wet ? cost + 60 : NEVER;
			// Sand and gravel bring more of themselves down.
			if (terrain.falls(at.set(x, y + 1, z))) cost += 20;
		}
		clearCosts.put(key, cost);
		return cost;
	}

	private double digTime(BlockState state) {
		return digTimes.computeIfAbsent(state, s -> {
			double hardness = s.getDestroySpeed(terrain.level(), at);
			double speed = tools.speed(s);
			if (speed <= 0) return s.requiresCorrectToolForDrops() ? hardness * 100 + 40 : hardness * 30 + 6;
			return hardness * 30 / speed + 6;
		});
	}

	/** Extra cost for standing right next to lava or where mobs are. */
	private double danger(int x, int y, int z) {
		double cost = 0;
		for (BlockPos lair : lairs) {
			int dx = lair.getX() - x, dy = lair.getY() - y, dz = lair.getZ() - z;
			if (dx * dx + dy * dy + dz * dz < LAIR_SIZE * LAIR_SIZE && exposed(x, y, z)) {
				cost = LAIR;
				break;
			}
		}
		if (shy && (terrain.water(at.set(x, y, z)) || terrain.open(at) && terrain.dark(at))) cost += DARK;
		for (Direction d : Direction.values()) {
			if (terrain.lava(at.set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ()))) return cost + (d == Direction.DOWN ? 60 : 30);
		}
		return cost;
	}

	/** Whether this place is in the open already, or will be when it is dug out. */
	private boolean exposed(int x, int y, int z) {
		for (int up = 0; up <= 1; up++) {
			if (terrain.open(at.set(x, y + up, z))) return true;
			for (Direction d : SIDES) {
				at.set(x + d.getStepX(), y + up, z + d.getStepZ());
				if (terrain.open(at) && !at.equals(start) && !at.equals(start.above())) return true;
			}
		}
		return false;
	}

	private static List<BlockPos> trace(Node node) {
		List<BlockPos> cells = new ArrayList<>();
		for (Node n = node; n != null; n = n.from) cells.add(new BlockPos(n.x, n.y, n.z));
		Collections.reverse(cells);
		return cells;
	}
}
