package cc.noahwilliams.pokemine;

import cc.noahwilliams.pokemine.data.BuildBlock;
import cc.noahwilliams.pokemine.data.Ore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/** All settings, saved as config/pokemine.json. */
public final class Config {
	/** What PokeMine is after. */
	public enum Mode { ORES, BLOCKS }

	/** Which level to dig the tunnel on: this one, the best one for the ores or the one the player has set. */
	public enum Level { HERE, BEST, CUSTOM }

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pokemine.json");

	/** Set once the player has ticked that they understand the notice about where PokeMine may be used. */
	public boolean noticeAccepted;
	/** Servers that allow automatic mining and where the player does not want to be asked again. */
	public Set<String> allowedServers = new LinkedHashSet<>();

	public Mode mode = Mode.ORES;
	public Set<String> ores = new LinkedHashSet<>(List.of("coal", "copper", "iron", "gold", "redstone", "lapis", "diamond", "emerald", "quartz", "nether_gold", "ancient_debris"));
	/** Stop after mining this many ore blocks. 0 means no limit. */
	public int oreGoal = 0;
	public String block = "stone";
	/** How many blocks to collect. 0 means until the time is up or the inventory is full. */
	public int blockAmount = 256;
	public boolean oresWhileCollecting = true;

	public Level level = Level.BEST;
	public int customY = -54;
	/** Tunnel blocks from one pair of holes to the next. */
	public int holeSpacing = 3;
	public int holeDepth = 4;
	/** Tunnel length before turning around next to it. 0 means straight on forever. */
	public int tunnelLength = 96;
	/** How far from the tunnel PokeMine goes for an ore. */
	public int detour = 12;
	public boolean bridge = true;

	public boolean torches = true;
	/** Place a torch when the block light is at this level or lower. */
	public int torchLight = 3;

	public boolean craftTools = true;
	public boolean craftTorches = true;
	/** Dig with the cheapest pickaxe that does the job, and make cheap ones, so that the good ones last. */
	public boolean savePickaxes = true;
	public boolean diamondTools = false;
	/** Uses left at which a tool is put away and replaced. */
	public int toolReserve = 10;
	public boolean smelt = true;
	public int furnaces = 2;
	public boolean preferFortune = true;
	public boolean dropJunk = true;
	public boolean useChests = true;

	public boolean fight = true;
	public boolean eat = true;
	public int eatAt = 14;
	/** Leave the world when health falls to this many half hearts. 0 turns it off. */
	public int leaveAtHealth = 6;
	public boolean avoidDeepDark = true;
	public boolean stopNearPlayers = false;
	public boolean pauseOnInput = true;
	public boolean runInBackground = true;

	/** Minutes until PokeMine stops by itself. 0 means no limit. */
	public int timeLimit = 60;
	/** Log off when the time is up. */
	public boolean logOffAfterTime = true;
	/** Log off when PokeMine stops for any other reason, such as a full inventory. */
	public boolean logOffWhenDone = false;
	public boolean sounds = true;
	public boolean hud = true;

	public static Config load() {
		Config config = null;
		try {
			if (Files.exists(FILE)) {
				JsonObject json = GSON.fromJson(Files.readString(FILE), JsonObject.class);
				config = GSON.fromJson(json, Config.class);
				// In version 1.0.0, staying on the same level was only what nobody had changed yet.
				if (config != null && !json.has("savePickaxes") && config.level == Level.HERE) config.level = Level.BEST;
			}
		} catch (IOException | RuntimeException e) {
			PokeMine.LOGGER.warn("Could not read {}, using the default settings", FILE, e);
		}
		if (config == null) config = new Config();
		config.fix();
		return config;
	}

	/** Brings values that were edited by hand back into range. */
	public void fix() {
		Config defaults = new Config();
		if (allowedServers == null) allowedServers = new LinkedHashSet<>();
		if (mode == null) mode = defaults.mode;
		if (ores == null) ores = defaults.ores;
		if (level == null) level = defaults.level;
		ores.removeIf(id -> Ore.byId(id) == null);
		if (BuildBlock.byId(block) == null) block = defaults.block;
		oreGoal = clamp(oreGoal, 0, 1024);
		blockAmount = clamp(blockAmount, 0, 1728);
		customY = clamp(customY, -64, 256);
		holeSpacing = clamp(holeSpacing, 2, 8);
		holeDepth = clamp(holeDepth, 1, 5);
		tunnelLength = clamp(tunnelLength, 0, 512);
		detour = clamp(detour, 4, 24);
		torchLight = clamp(torchLight, 0, 7);
		toolReserve = clamp(toolReserve, 1, 100);
		furnaces = clamp(furnaces, 1, 4);
		eatAt = clamp(eatAt, 6, 19);
		leaveAtHealth = clamp(leaveAtHealth, 0, 16);
		timeLimit = clamp(timeLimit, 0, 480);
	}

	public void save() {
		fix();
		try {
			Files.createDirectories(FILE.getParent());
			Path temp = FILE.resolveSibling("pokemine.json.tmp");
			Files.writeString(temp, GSON.toJson(this));
			Files.move(temp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			PokeMine.LOGGER.warn("Could not save {}", FILE, e);
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
