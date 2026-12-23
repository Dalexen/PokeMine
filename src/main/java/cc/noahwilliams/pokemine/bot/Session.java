package cc.noahwilliams.pokemine.bot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** What happened since PokeMine was started. */
public final class Session {
	private final Map<String, Integer> ores = new LinkedHashMap<>();
	private final Map<String, Integer> stored = new LinkedHashMap<>();
	private final List<BlockPos> chests = new ArrayList<>();
	private final List<BlockPos> leftForLava = new ArrayList<>();
	private long nanos;
	int blocksMined, mobsFought;
	/** Finished building blocks. */
	int collected;
	/** Why it ended. Null while it is still going. */
	Component reason;

	void time(long nanos) {
		this.nanos += nanos;
	}

	void ore(String id) {
		ores.merge(id, 1, Integer::sum);
	}

	public void stored(String item, int count) {
		stored.merge(item, count, Integer::sum);
	}

	public void chest(BlockPos pos) {
		chests.add(pos);
	}

	void lava(BlockPos pos) {
		if (!leftForLava.contains(pos)) leftForLava.add(pos);
	}

	/** Seconds of work, without pauses. */
	public int seconds() {
		return (int) (nanos / 1_000_000_000L);
	}

	/** Ore blocks mined, by ore id. */
	public Map<String, Integer> ores() {
		return ores;
	}

	public int oreCount() {
		return ores.values().stream().mapToInt(Integer::intValue).sum();
	}

	public int storedCount(String item) {
		return stored.getOrDefault(item, 0);
	}

	public List<BlockPos> chests() {
		return chests;
	}

	public List<BlockPos> leftForLava() {
		return leftForLava;
	}

	public int blocksMined() {
		return blocksMined;
	}

	public int mobsFought() {
		return mobsFought;
	}

	public int collected() {
		return collected;
	}

	public Component reason() {
		return reason;
	}

	/** Time as h:mm:ss or m:ss. */
	public static String clock(int seconds) {
		return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format("%d:%02d", seconds / 60, seconds % 60);
	}
}
