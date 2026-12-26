package cc.noahwilliams.pokemine.e2e;

import static cc.noahwilliams.pokemine.e2e.Game.MC;
import static cc.noahwilliams.pokemine.e2e.Game.command;
import static cc.noahwilliams.pokemine.e2e.Game.get;
import static cc.noahwilliams.pokemine.e2e.Game.item;
import static cc.noahwilliams.pokemine.e2e.Game.run;
import static cc.noahwilliams.pokemine.e2e.Game.screenshot;
import static cc.noahwilliams.pokemine.e2e.Game.sleep;
import static cc.noahwilliams.pokemine.e2e.Game.until;

import cc.noahwilliams.pokemine.Config;
import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.data.Ore;
import cc.noahwilliams.pokemine.gui.NoticeScreen;
import cc.noahwilliams.pokemine.gui.SummaryScreen;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Plays through everything PokeMine does in a real world. Run it with {@code ./gradlew runE2e -Pmc=1.21.1}, or only
 * some scenarios with {@code -Pscenario=ores,sand}. Screenshots go to build/run/VERSION/shots.
 */
public final class EndToEnd implements ClientModInitializer {
	private interface Scenario {
		void run() throws Exception;
	}

	private static final int Y = 200;
	private final Map<String, Scenario> scenarios = new LinkedHashMap<>();
	private final List<String> failures = new ArrayList<>();
	private int area;
	private BlockPos base, spawn;

	@Override
	public void onInitializeClient() {
		String wanted = System.getProperty("pokemine.e2e");
		if (wanted == null) return;
		scenarios.put("ui", this::ui);
		scenarios.put("ores", this::ores);
		scenarios.put("tools", this::tools);
		scenarios.put("wood", this::wood);
		scenarios.put("spare", this::spare);
		scenarios.put("cheap", this::cheap);
		scenarios.put("levels", this::levels);
		scenarios.put("down", this::down);
		scenarios.put("stairs", this::stairs);
		scenarios.put("lava", this::lava);
		scenarios.put("magma", this::magma);
		scenarios.put("gravel", this::gravel);
		scenarios.put("water", this::water);
		scenarios.put("stone", this::stone);
		scenarios.put("silk", this::silk);
		scenarios.put("bricks", this::bricks);
		scenarios.put("recipes", this::recipes);
		scenarios.put("lag", this::lag);
		scenarios.put("sand", this::sand);
		scenarios.put("mobs", this::mobs);
		scenarios.put("calm", this::calm);
		scenarios.put("creepers", this::creepers);
		scenarios.put("cave", this::cave);
		scenarios.put("swarm", this::swarm);
		scenarios.put("edge", this::edge);
		scenarios.put("mud", this::mud);
		scenarios.put("food", this::food);
		scenarios.put("chest", this::chest);
		scenarios.put("takeover", this::takeover);
		scenarios.put("death", this::death);
		scenarios.put("nether", this::nether);
		scenarios.put("world", this::world);
		scenarios.put("health", this::health);
		scenarios.put("timer", this::timer);
		scenarios.put("photos", this::photos);
		scenarios.put("host", this::host);
		scenarios.put("join", this::join);
		scenarios.put("demo", this::demo);
		scenarios.put("look", this::look);
		Thread thread = new Thread(() -> {
			try {
				test(chosen(wanted));
			} catch (Throwable t) {
				PokeMine.LOGGER.error("E2E crashed", t);
				failures.add("crash");
			}
			PokeMine.LOGGER.info("E2E DONE {}", failures.isEmpty() ? "ALL PASSED" : "FAILED " + failures);
			sleep(500);
			Runtime.getRuntime().halt(failures.isEmpty() ? 0 : 1);
		}, "e2e");
		thread.setDaemon(true);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			Game.ticks++;
			Game.eachTick.run();
		});
		thread.start();
	}

	/** @param wanted names with commas between them, "all", or for example "2/3" for the second third of all */
	private Set<String> chosen(String wanted) {
		boolean part = wanted.matches("\\d+/\\d+");
		if (!part && !wanted.equals("all")) return Set.of(wanted.split(","));
		List<String> all = scenarios.keySet().stream().filter(name -> !Set.of("photos", "host", "join", "demo", "look").contains(name)).toList();
		if (!part) return Set.copyOf(all);
		int number = Integer.parseInt(wanted.split("/")[0]) - 1, parts = Integer.parseInt(wanted.split("/")[1]);
		return java.util.stream.IntStream.range(0, all.size()).filter(i -> i % parts == number).mapToObj(all::get).collect(java.util.stream.Collectors.toSet());
	}

	private void test(Set<String> wanted) {
		until(120, () -> Compat.screen() instanceof NoticeScreen || Compat.screen() instanceof TitleScreen);
		Game.hideWindow();
		sleep(1500);
		check("notice", "the notice opens on the title screen", until(20, () -> Compat.screen() instanceof NoticeScreen));
		screenshot("notice");
		check("notice", "nothing starts before it is accepted", !get(() -> PokeMine.config().noticeAccepted));
		check("notice", "Continue only works once \"I understand\" is ticked", !active("pokemine.notice.accept"));
		press("pokemine.notice.understand");
		check("notice", "ticking it turns Continue on", active("pokemine.notice.accept"));
		screenshot("notice-ticked");
		press("pokemine.notice.accept");
		check("notice", "it is not shown again after that", get(() -> PokeMine.config().noticeAccepted && Config.load().noticeAccepted));
		boolean world = false;
		for (var scenario : scenarios.entrySet()) {
			if (!wanted.contains(scenario.getKey())) continue;
			try {
				if (get(() -> MC.level == null) && !Set.of("join", "demo", "look").contains(scenario.getKey())) {
					Game.createWorld("e2e-" + System.currentTimeMillis());
					spawn = get(() -> MC.player.blockPosition());
					command("gamerule doDaylightCycle false", "gamerule advance_time false", "gamerule doMobSpawning false", "gamerule spawn_mobs false",
						"gamerule doWeatherCycle false", "gamerule advance_weather false", "gamerule announceAdvancements false", "gamerule show_advancement_messages false", "gamerule sendCommandFeedback false", "gamerule send_command_feedback false", "time set noon");
				}
				long start = System.nanoTime();
				PokeMine.LOGGER.info("E2E START {}", scenario.getKey());
				scenario.getValue().run();
				PokeMine.LOGGER.info("E2E END {} after {} s", scenario.getKey(), (System.nanoTime() - start) / 1_000_000_000L);
			} catch (Throwable t) {
				PokeMine.LOGGER.error("E2E scenario {} crashed", scenario.getKey(), t);
				failures.add(scenario.getKey());
			}
			Game.eachTick = () -> {};
			run(() -> PokeMine.bot().stop());
			if (get(() -> MC.level != null)) Game.speed(20);
		}
	}

	private void check(String scenario, String what, boolean ok) {
		PokeMine.LOGGER.info("E2E {} {}: {}", ok ? "PASS" : "FAIL", scenario, what);
		if (!ok) {
			failures.add(scenario + ": " + what);
			screenshot("fail-" + scenario + "-" + failures.size());
		}
	}

	// Helpers

	private static boolean active(String key) {
		String text = net.minecraft.network.chat.Component.translatable(key).getString();
		return get(() -> Compat.screen().children().stream().anyMatch(child -> child instanceof AbstractWidget widget && widget.active && widget.getMessage().getString().equals(text)));
	}

	private static void press(String key) {
		run(() -> {
			String text = net.minecraft.network.chat.Component.translatable(key).getString();
			for (var child : Compat.screen().children()) {
				if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(text)) {
					//#if MC >= 26.4
					((net.minecraft.client.gui.components.AbstractButton) widget).onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0, false));
					//#elseif MC >= 1.21.9
					//$$ ((net.minecraft.client.gui.components.AbstractButton) widget).onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0));
					//#else
					//$$ ((net.minecraft.client.gui.components.AbstractButton) widget).onPress();
					//#endif
					return;
				}
			}
			throw new IllegalStateException("No button " + text);
		});
		sleep(200);
	}

	/** Moves to a new area and fills a box of 29 x 15 x 75 ahead of the player with a block. */
	private void arena(String block) {
		area++;
		base = new BlockPos(area * 160, Y, 0);
		command("kill @e[type=!player]", "gamemode spectator @a", "tp @a " + base.getX() + " " + (Y + 30) + " 0 0 0", "clear @a", "effect give @a instant_health 1 10 true", "effect give @a saturation 1 10 true");
		sleep(2000);
		until(20, () -> MC.level.getChunkSource().hasChunk((base.getX() + 24) >> 4, 1) && MC.level.getChunkSource().hasChunk((base.getX() - 24) >> 4, -2));
		if (block == null) return;
		// It fails while a part of the area is not loaded yet.
		for (int i = 0; i < 20; i++) {
			fill(-14, -5, -20, 14, 9, 54, block);
			if (until(3, () -> !MC.level.getBlockState(base.offset(0, 0, -19)).isAir())) return;
		}
		throw new IllegalStateException("The arena was not built");
	}

	private String at(int x, int y, int z) {
		return (base.getX() + x) + " " + (base.getY() + y) + " " + (base.getZ() + z);
	}

	private void fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
		command("fill " + at(x1, y1, z1) + " " + at(x2, y2, z2) + " " + block);
	}

	private void set(int x, int y, int z, String block) {
		command("setblock " + at(x, y, z) + " " + block);
	}

	private void give(String... items) {
		for (String item : items) command("give @a " + item);
	}

	/** Puts the player into a one by two hole at the start of the arena, looking south. */
	private void enter(int x, int y, int z) {
		fill(x, y, z, x, y + 1, z, "air");
		command("effect clear @a", "gamemode survival @a", "tp @a " + (base.getX() + x) + ".5 " + (base.getY() + y) + " " + (base.getZ() + z) + ".5 0 0");
		sleep(600);
		// Right after building, the client may still think that the sky is above the player.
		for (int i = 0; i < 8 && !until(8, () -> MC.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, MC.player.blockPosition()) == 0); i++) {
			// A change above makes the game work out the light again.
			fill(-14, 10, -20, 14, 10, 54, i % 2 == 0 ? "stone" : "air");
		}
	}

	private static Config fresh() {
		Config defaults = new Config();
		Config config = PokeMine.config();
		run(() -> {
			for (var field : Config.class.getFields()) {
				try {
					if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) && !field.getName().equals("noticeAccepted")) field.set(config, field.get(defaults));
				} catch (IllegalAccessException e) {
					throw new RuntimeException(e);
				}
			}
			config.logOffAfterTime = false;
			config.timeLimit = 0;
			// Right after an arena is built, the client may still see the sky there and think it is on the surface.
			config.level = Config.Level.CUSTOM;
			config.customY = Y;
		});
		return config;
	}

	/** The blocks around the player, layer by layer, for finding out why it did not get anywhere. */
	private static void surroundings() {
		run(() -> {
			BlockPos feet = PokeMine.bot().feet();
			PokeMine.LOGGER.info("E2E INFO at {}, ground {}, water {}, {}", MC.player.position(), MC.player.onGround(), MC.player.isInWater(), feet);
			for (int y = 2; y >= -4; y--) {
				for (int z = -3; z <= 3; z++) {
					StringBuilder line = new StringBuilder();
					for (int x = -3; x <= 3; x++) line.append(Compat.id(MC.level.getBlockState(feet.offset(x, y, z)).getBlock())).append(' ');
					PokeMine.LOGGER.info("E2E INFO y {} z {}: {}", y, z, line);
				}
			}
		});
	}

	private static void begin() {
		run(PokeMine::requestStart);
		sleep(200);
		if (get(() -> PokeMine.bot().state()) != Bot.State.WORKING) {
			surroundings();
			screenshot("did-not-start");
		}
		if (get(() -> PokeMine.bot().state()) != Bot.State.WORKING) throw new IllegalStateException("Did not start: " + get(() -> String.valueOf(PokeMine.bot().whyNot())));
	}

	private static boolean finished(int seconds) {
		return until(seconds, () -> PokeMine.bot().state() == Bot.State.OFF);
	}

	private static int count(String item) {
		return get(() -> PokeMine.bot().inv.count(item));
	}

	/** How much all pickaxes of this kind in the inventory are worn together. */
	private static int wear(String item) {
		return get(() -> {
			int wear = 0;
			for (int i = 0; i < 36; i++) if (Compat.id(PokeMine.bot().inv.get(i)).equals(item)) wear += PokeMine.bot().inv.get(i).getDamageValue();
			return wear;
		});
	}

	private static String reason() {
		return get(() -> PokeMine.bot().session().reason() == null ? "none" : PokeMine.bot().session().reason().getString());
	}

	private static int ore(String id) {
		return get(() -> PokeMine.bot().session().ores().getOrDefault(id, 0));
	}

	private static boolean alive() {
		return get(() -> MC.player != null && !MC.player.isDeadOrDying());
	}

	private void log(String scenario) {
		PokeMine.LOGGER.info("E2E INFO {}: {} ores {} blocks {} mobs {} health {} status {} at {}", scenario, reason(), get(() -> PokeMine.bot().session().ores().toString()),
			get(() -> PokeMine.bot().session().blocksMined()), get(() -> PokeMine.bot().session().mobsFought()), get(() -> MC.player == null ? -1 : MC.player.getHealth()), get(() -> PokeMine.bot().status().getString()),
			get(() -> PokeMine.bot().feet().subtract(base == null ? BlockPos.ZERO : base).toShortString()));
		PokeMine.LOGGER.info("E2E INFO {}: {}", scenario, get(() -> MC.player == null) ? "" : inventory());
	}

	private static String inventory() {
		return get(() -> {
			Map<String, Integer> all = new java.util.TreeMap<>();
			for (int i = 0; i < 36; i++) {
				var stack = PokeMine.bot().inv.get(i);
				if (!stack.isEmpty()) all.merge(Compat.id(stack) + (stack.isDamaged() ? "~" + stack.getDamageValue() : ""), stack.getCount(), Integer::sum);
			}
			return all.toString();
		});
	}

	/** What the area looks like from above, for finding out what went wrong. */
	private void map(String scenario, int y, int z1, int z2) {
		get(() -> {
			for (int z = z1; z <= z2; z++) {
				StringBuilder line = new StringBuilder();
				for (int x = -8; x <= 8; x++) {
					String id = Compat.id(MC.level.getBlockState(base.offset(x, y, z)).getBlock());
					line.append(id.endsWith("air") ? '.' : id.equals("stone") ? '#' : id.charAt(0));
				}
				PokeMine.LOGGER.info("E2E INFO {}: {} z {}", scenario, line, z);
			}
			return true;
		});
	}

	// Scenarios

	private void ui() {
		check("ui", "digs down by itself, also with the settings of version 1.0.0", get(() -> {
			var file = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("pokemine.json");
			try {
				java.nio.file.Files.writeString(file, "{\"level\": \"HERE\", \"detour\": 9}");
				Config old = Config.load();
				java.nio.file.Files.writeString(file, "{\"level\": \"HERE\", \"savePickaxes\": false}");
				Config chosen = Config.load();
				PokeMine.config().save();
				return new Config().level == Config.Level.BEST && old.level == Config.Level.BEST && old.detour == 9 && old.savePickaxes && chosen.level == Config.Level.HERE && !chosen.savePickaxes;
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
		}));
		fresh();
		arena("stone");
		enter(0, 0, 0);
		give("iron_pickaxe", "bread 16", "oak_log 8", "torch 32", "coal 12");
		run(() -> MC.pauseGame(false));
		sleep(400);
		screenshot("pause");
		press("pokemine.pause.off");
		for (String page : new String[] {"home", "ores", "blocks", "tunnel", "tools", "safety", "timer"}) {
			if (!page.equals("home")) press("pokemine.page." + page);
			screenshot("page-" + page);
		}
		press("pokemine.page.home");
		press("pokemine.mode.ores");
		screenshot("page-home-blocks");
		press("pokemine.mode.blocks");
		press("pokemine.start");
		check("ui", "the start button starts it", until(5, () -> PokeMine.bot().state() == Bot.State.WORKING && Compat.screen() == null));
		sleep(1500);
		run(() -> MC.pauseGame(false));
		sleep(400);
		press("pokemine.pause.working");
		screenshot("page-home-running");
		press("pokemine.stop");
		check("ui", "the stop button stops it", get(() -> PokeMine.bot().state()) == Bot.State.OFF);
		run(() -> Compat.setScreen(null));
		run(() -> Compat.setScreen(new cc.noahwilliams.pokemine.gui.ServerScreen(null, "play.example.net")));
		screenshot("server");
		run(() -> Compat.setScreen(null));
	}

	/** Ores that only a poke hole can reach, a vein that leads away, one that is never uncovered, torches. */
	private void ores() {
		Config config = fresh();
		arena("stone");
		// Next to the end of a hole on the left, leading further away.
		fill(5, 1, -13, 8, 1, -13, "iron_ore");
		set(8, 2, -13, "iron_ore");
		// Beside a hole on the right.
		fill(-3, 1, -8, -3, 2, -7, "coal_ore");
		// In the tunnel floor and ceiling.
		set(0, -1, -9, "diamond_ore");
		set(0, 2, -4, "lapis_ore");
		// Never in the open, so it must stay.
		set(3, 5, -10, "emerald_ore");
		// Not wanted.
		set(0, 0, -5, "redstone_ore");
		enter(0, 0, -16);
		give("iron_pickaxe", "torch 16", "bread 8", "stone_sword", "cobblestone 32");
		run(() -> {
			config.ores.remove("redstone");
			config.tunnelLength = 0;
		});
		Game.speed(60);
		begin();
		until(30, () -> ore("iron") > 1);
		screenshot("ores");
		until(90, () -> PokeMine.bot().feet().getZ() - base.getZ() >= 3 || PokeMine.bot().state() == Bot.State.OFF);
		log("ores");
		map("ores", 1, -16, -5);
		check("ores", "digs every hole four blocks deep", get(() -> {
			for (int z = -16; z <= -1; z += 3) for (int x = -4; x <= 4; x++) if (!MC.level.getBlockState(base.offset(x, 1, z)).getCollisionShape(MC.level, base.offset(x, 1, z)).isEmpty()) return false;
			return true;
		}));
		check("ores", "follows the iron vein", ore("iron") == 5);
		check("ores", "mines the coal beside a hole", ore("coal") == 4);
		check("ores", "mines the diamond in the floor", ore("diamond") == 1);
		check("ores", "mines the lapis in the ceiling", ore("lapis") == 1);
		check("ores", "does not see ores in solid rock", ore("emerald") == 0);
		check("ores", "picks up what it mined", count("raw_iron") == 5 && count("coal") >= 4 && count("diamond") >= 1);
		check("ores", "comes back to the tunnel and goes on", get(() -> PokeMine.bot().feet().getZ() - base.getZ() >= 3 && Math.abs(PokeMine.bot().feet().getX() - base.getX()) <= 9));
		check("ores", "places torches", count("torch") < 16);
		Game.speed(20);
	}

	/** Starts with a pickaxe that is nearly gone, a log and nothing else. */
	private void tools() {
		Config config = fresh();
		arena("stone");
		enter(0, 0, -16);
		give(item("stone_pickaxe", 105), "oak_log 4", "bread 4", "coal 4", "raw_iron 6");
		run(() -> config.toolReserve = 5);
		Game.speed(60);
		begin();
		boolean made = until(90, () -> PokeMine.bot().tools.pickaxeUses(true, false) > 200 && PokeMine.bot().inv.count("crafting_table") == 1 && PokeMine.bot().inv.count("furnace") >= 1);
		log("tools");
		check("tools", "smelts iron and makes an iron pickaxe, then packs up", made);
		check("tools", "keeps the worn pickaxe", count("stone_pickaxe") >= 1);
		int before = get(() -> PokeMine.bot().session().blocksMined());
		check("tools", "goes on mining", until(20, () -> PokeMine.bot().session().blocksMined() > before + 5));
		run(() -> PokeMine.bot().stop());
		// Without wood it has to stop before the tool breaks.
		command("clear @a");
		give(item("stone_pickaxe", 118));
		begin();
		check("tools", "stops when no new tool can be made", finished(40));
		log("tools");
		check("tools", "does not break the last tool", count("stone_pickaxe") == 1);
		Game.speed(20);
	}

	/** Lava across the tunnel, an ore touching lava, a gravel pocket and a gap to bridge. */
	private void lava() {
		Config config = fresh();
		arena("stone");
		fill(-2, -1, -10, 2, 2, -9, "lava");
		fill(-1, 2, -14, 1, 5, -14, "gravel");
		fill(-6, -4, 0, 6, 3, 4, "air");
		fill(-6, -5, 0, 6, -5, 4, "lava");
		set(6, 1, -10, "diamond_ore");
		set(7, 1, -10, "lava");
		set(5, 1, -10, "air");
		enter(0, 0, -17);
		give("iron_pickaxe", "bread 8", "cobblestone 64");
		run(() -> config.tunnelLength = 0);
		Game.speed(60);
		begin();
		boolean across = until(120, () -> PokeMine.bot().feet().getZ() - base.getZ() >= 8 || PokeMine.bot().state() == Bot.State.OFF);
		log("lava");
		check("lava", "goes around the lava and bridges the gap", across && get(() -> PokeMine.bot().state() == Bot.State.WORKING));
		check("lava", "is not hurt", get(() -> MC.player.getHealth() >= 18));
		Game.speed(20);
	}

	/** Gravel in the way that holds back a lake of lava. It comes down when the lowest block of it is mined. */
	private void gravel() {
		Config config = fresh();
		arena("stone");
		fill(-3, 1, -12, 3, 3, -9, "gravel");
		fill(-3, 4, -12, 3, 5, -9, "lava");
		enter(0, 0, -17);
		give("iron_pickaxe", "bread 8", "cobblestone 64");
		run(() -> config.tunnelLength = 0);
		Game.speed(60);
		begin();
		boolean across = until(120, () -> PokeMine.bot().state() == Bot.State.OFF || PokeMine.bot().feet().getZ() - base.getZ() >= 0);
		log("gravel");
		check("gravel", "gets past the gravel below the lava", across && get(() -> PokeMine.bot().state() == Bot.State.WORKING));
		check("gravel", "is not hurt", alive() && get(() -> MC.player.getHealth() >= 18));
		check("gravel", "leaves the lava where it is", get(() -> !MC.level.getBlockState(base.offset(0, 1, -10)).getFluidState().is(net.minecraft.tags.FluidTags.LAVA)));
		Game.speed(20);
	}

	/** A flooded cave in the way, and then a start at the bottom of a lake. */
	private void water() {
		Config config = fresh();
		arena("stone");
		fill(-4, -3, -10, 4, 3, -6, "water");
		// An ore that holds the water back.
		fill(6, 0, -15, 8, 3, -13, "water");
		set(5, 1, -14, "iron_ore");
		enter(0, 0, -17);
		give("iron_pickaxe", "bread 8", "cobblestone 64");
		run(() -> config.tunnelLength = 0);
		Game.speed(60);
		begin();
		boolean past = until(75, () -> PokeMine.bot().feet().getZ() - base.getZ() >= 2 || PokeMine.bot().state() == Bot.State.OFF);
		log("water");
		check("water", "gets past a flooded cave", past && get(() -> PokeMine.bot().state() == Bot.State.WORKING && MC.player.getHealth() >= 18));
		check("water", "mines an ore in front of water and closes the hole", ore("iron") == 1 && get(() -> !PokeMine.bot().terrain.water(base.offset(5, 1, -14)) && !PokeMine.bot().terrain.water(base.offset(1, 1, -14))));
		fill(-5, -4, 10, 5, 4, 20, "water");
		run(() -> PokeMine.bot().pause(null));
		command("tp @a " + at(0, -4, 15));
		sleep(500);
		run(() -> {
			PokeMine.bot().stop();
			MC.player.setAirSupply(150);
		});
		check("water", "does not start under water", get(() -> PokeMine.bot().whyNot() != null));
		Game.speed(20);
	}

	/** Cobblestone has to be smelted, because the pickaxe has no Silk Touch. */
	private void stone() {
		Config config = fresh();
		arena("stone");
		enter(0, 0, -10);
		give("iron_pickaxe", "bread 8", "coal 16", "oak_log 6");
		int rate = Game.speed(100);
		int amount = rate > 20 ? 64 : 24;
		run(() -> {
			config.mode = Config.Mode.BLOCKS;
			config.block = "stone";
			config.blockAmount = amount;
		});
		begin();
		until(60, () -> PokeMine.bot().status().getString().startsWith("Smelting"));
		screenshot("smelting");
		boolean done = finished(150);
		log("stone");
		check("stone", "finishes by itself", done);
		check("stone", "has " + amount + " stone", count("stone") >= amount);
		check("stone", "takes the furnaces along", count("furnace") >= 1);
		Game.speed(20);
	}

	private void silk() {
		Config config = fresh();
		arena("stone");
		enter(0, 0, -10);
		give(item("iron_pickaxe", 0), item("diamond_pickaxe", 0, "silk_touch 1", "efficiency 3"), "bread 8");
		run(() -> {
			config.mode = Config.Mode.BLOCKS;
			config.block = "stone";
			config.blockAmount = 64;
		});
		Game.speed(60);
		begin();
		boolean done = finished(120);
		log("silk");
		check("silk", "mines stone directly with Silk Touch", done && count("stone") >= 64 && count("furnace") == 0);
		// The other way around: cobblestone must come from the pickaxe without it.
		run(() -> {
			config.block = "cobblestone";
			config.blockAmount = 32;
		});
		int before = count("cobblestone");
		begin();
		done = finished(120);
		log("silk");
		check("silk", "mines cobblestone with the other pickaxe", done && count("cobblestone") >= before + 32);
		Game.speed(20);
	}

	/** A patch that has to be found with poke holes, and two crafting steps. */
	private void bricks() {
		Config config = fresh();
		arena("stone");
		fill(3, 0, -8, 7, 3, -4, "tuff");
		enter(0, 0, -16);
		give("iron_pickaxe", "bread 8", "torch 16");
		boolean chain = get(() -> cc.noahwilliams.pokemine.data.BuildBlock.byId("tuff_bricks") != null && cc.noahwilliams.pokemine.data.BuildBlock.byId("tuff_bricks").enabled());
		run(() -> {
			config.mode = Config.Mode.BLOCKS;
			config.block = chain ? "tuff_bricks" : "tuff";
			config.blockAmount = 32;
		});
		Game.speed(60);
		begin();
		boolean done = finished(180);
		log("bricks");
		check("bricks", "finds tuff and makes " + config.block, done && count(config.block) >= 32);
		Game.speed(20);
	}

	/** Some servers only allow recipes that the player has unlocked. */
	private void recipes() {
		Config config = fresh();
		arena("andesite");
		enter(0, 0, -16);
		give("iron_pickaxe", "bread 8", "torch 16");
		command("advancement grant @a everything", "recipe take @a *", "gamerule doLimitedCrafting true", "gamerule limited_crafting true");
		run(() -> {
			config.mode = Config.Mode.BLOCKS;
			config.block = "polished_andesite";
			config.blockAmount = 8;
		});
		Game.speed(60);
		begin();
		boolean stopped = finished(60);
		log("recipes");
		check("recipes", "stops when crafting is not allowed", stopped && get(() -> PokeMine.bot().session().reason().getString().contains("crafting")));
		check("recipes", "keeps the raw blocks", count("andesite") >= 8);
		command("gamerule doLimitedCrafting false", "gamerule limited_crafting false", "recipe give @a *");
		Game.speed(20);
	}

	/** Nothing but wood: it has to make a wooden pickaxe, and a stone one from what that mines. */
	private void wood() {
		fresh();
		arena("stone");
		enter(0, 0, -16);
		give("oak_log 5", "bread 4");
		Game.speed(60);
		begin();
		check("wood", "makes a wooden pickaxe", until(30, () -> PokeMine.bot().inv.count("wooden_pickaxe") == 1));
		check("wood", "makes a stone pickaxe when that is worn", until(90, () -> PokeMine.bot().inv.count("stone_pickaxe") >= 1));
		log("wood");
		Game.speed(20);
	}

	/** One iron pickaxe and three of stone: the iron one is only for what needs it. */
	private void spare() {
		Config config = fresh();
		arena("stone");
		fill(5, 1, -13, 6, 1, -13, "iron_ore");
		fill(-3, 1, -8, -3, 2, -7, "coal_ore");
		set(0, -1, -9, "diamond_ore");
		set(0, 2, -4, "gold_ore");
		enter(0, 0, -16);
		give("iron_pickaxe", "stone_pickaxe", "stone_pickaxe", "stone_pickaxe", "bread 8", "torch 16", "cobblestone 32");
		run(() -> config.tunnelLength = 0);
		Game.speed(60);
		begin();
		until(120, () -> PokeMine.bot().feet().getZ() - base.getZ() >= 2 || PokeMine.bot().state() == Bot.State.OFF);
		log("spare");
		int blocks = get(() -> PokeMine.bot().session().blocksMined());
		check("spare", "mines the ores with the right pickaxe", ore("diamond") == 1 && ore("gold") == 1 && ore("iron") == 2 && ore("coal") == 4 && count("diamond") == 1 && count("raw_gold") == 1);
		check("spare", "uses the iron pickaxe only for diamond and gold", wear("iron_pickaxe") == 2);
		check("spare", "digs everything else with stone pickaxes", wear("stone_pickaxe") > 60 && wear("stone_pickaxe") >= blocks - 6);
		run(() -> config.savePickaxes = false);
		check("spare", "uses the fastest one when told to", until(30, () -> PokeMine.bot().inv.find("iron_pickaxe"::equals) >= 0 && PokeMine.bot().inv.get(PokeMine.bot().inv.find("iron_pickaxe"::equals)).getDamageValue() > 12));
		run(() -> PokeMine.bot().stop());
		command("clear @a");
		give("stone_pickaxe", item("iron_pickaxe", 0, "fortune 3"), "diamond_pickaxe");
		sleep(500);
		String fast = chosen();
		run(() -> config.savePickaxes = true);
		String saving = chosen();
		run(() -> config.preferFortune = false);
		String plain = chosen();
		PokeMine.LOGGER.info("E2E INFO spare: {}, {}, {}", fast, saving, plain);
		check("spare", "picks by speed, by Fortune and by what a pickaxe is worth", fast.equals("diamond iron iron diamond") && saving.equals("stone iron iron diamond") && plain.equals("stone stone diamond diamond"));
		Game.speed(20);
	}

	/** The pickaxes it would take for stone, coal, diamonds and obsidian. */
	private static String chosen() {
		return get(() -> java.util.stream.Stream.of("stone", "coal_ore", "diamond_ore", "obsidian").map(block -> {
			int slot = PokeMine.bot().tools.best(Compat.block(block).defaultBlockState(), cc.noahwilliams.pokemine.data.BuildBlock.Silk.NEUTRAL);
			return slot < 0 ? "none" : Compat.id(PokeMine.bot().inv.get(slot)).replace("_pickaxe", "");
		}).collect(java.util.stream.Collectors.joining(" ")));
	}

	/** Good pickaxes and some wood: it has to make cheaper ones before it wears those out. */
	private void cheap() {
		Config config = fresh();
		arena("stone");
		fill(-1, 2, 2, 1, 2, 2, "diamond_ore");
		enter(0, 0, -16);
		give("diamond_pickaxe", "oak_log 4", "coal 4", "raw_iron 3", "torch 16", "bread 4");
		run(() -> config.tunnelLength = 0);
		Game.speed(60);
		begin();
		boolean made = until(90, () -> PokeMine.bot().tools.hasCheapPickaxe() && PokeMine.bot().inv.count("iron_pickaxe") == 1 && PokeMine.bot().inv.count("crafting_table") == 1);
		log("cheap");
		check("cheap", "makes a cheap and an iron pickaxe", made);
		boolean mined = until(90, () -> PokeMine.bot().session().ores().getOrDefault("diamond", 0) == 3);
		log("cheap");
		check("cheap", "spares the diamond pickaxe", mined && wear("diamond_pickaxe") <= 1 && wear("iron_pickaxe") == 3);
		run(() -> PokeMine.bot().stop());
		// Now the last stone pickaxe is nearly worn out.
		command("clear @a");
		give("iron_pickaxe", item("stone_pickaxe", 110), "oak_log 2", "cobblestone 8", "torch 16", "bread 4");
		int before = get(() -> PokeMine.bot().session().blocksMined());
		begin();
		boolean again = until(60, () -> PokeMine.bot().inv.count("stone_pickaxe") >= 2);
		sleep(3000);
		log("cheap");
		check("cheap", "makes a new stone pickaxe when the last one is worn", again && wear("iron_pickaxe") == 0);
		// Crafting that never works must not keep it from mining with what it has.
		run(() -> PokeMine.bot().stop());
		command("clear @a", "advancement grant @a everything", "recipe take @a *", "gamerule doLimitedCrafting true", "gamerule limited_crafting true");
		give("iron_pickaxe", "stick 8", "crafting_table", "cobblestone 32", "torch 16", "bread 4");
		begin();
		boolean going = until(60, () -> PokeMine.bot().session().blocksMined() >= 40 || PokeMine.bot().state() == Bot.State.OFF);
		log("cheap");
		check("cheap", "goes on with the iron pickaxe when crafting is not allowed", going && get(() -> PokeMine.bot().state() == Bot.State.WORKING) && count("stone_pickaxe") == 0);
		command("gamerule doLimitedCrafting false", "gamerule limited_crafting false", "recipe give @a *");
		Game.speed(20);
	}

	/** Ores in a layer that it has to dig through on the way down. */
	/** Where the automatic level is, with and without diamonds, in new and in old worlds. */
	private void levels() {
		Set<String> all = new Config().ores, noDiamonds = new java.util.LinkedHashSet<>(all);
		noDiamonds.remove("diamond");
		check("levels", "goes for diamonds at Y -58, and at Y 12 in a world that ends at Y 0", Ore.bestLevel(all, -64) == -58 && Ore.bestLevel(all, 0) == 12);
		check("levels", "goes for gold without diamonds", Ore.bestLevel(noDiamonds, -64) == -17 && Ore.bestLevel(noDiamonds, 0) == 20);
		check("levels", "stays where it is for ores of the Nether", Ore.bestLevel(Set.of("quartz", "ancient_debris"), -64) == null);
		for (boolean diamonds : new boolean[] {true, false}) {
			Config config = fresh();
			arena("stone");
			enter(0, 0, -16);
			give("iron_pickaxe", "bread 8", "cobblestone 32", "torch 16");
			run(() -> {
				config.level = Config.Level.BEST;
				if (!diamonds) config.ores.remove("diamond");
			});
			begin();
			String level = diamonds ? "Y -58" : "Y -17";
			check("levels", (diamonds ? "with" : "without") + " diamonds ticked it sets off for " + level, until(20, () -> PokeMine.bot().status().getString().contains(level)));
			run(() -> PokeMine.bot().stop());
		}
	}

	private void down() {
		Config config = fresh();
		arena("stone");
		// Between walls that cannot be broken, so that the stairs have to meet the ores.
		fill(-2, -1, -18, 2, 9, -4, "bedrock");
		fill(-1, -1, -17, 1, 9, -5, "stone");
		fill(-1, 2, -17, 1, 2, -5, "coal_ore");
		fill(-1, -1, -17, 1, -1, -5, "diamond_ore");
		enter(0, 6, -16);
		give("iron_pickaxe", "bread 8", "oak_log 8", "cobblestone 32");
		run(() -> {
			config.customY = Y - 3;
			config.tunnelLength = 0;
		});
		Game.speed(60);
		begin();
		boolean seen = until(60, () -> PokeMine.bot().session().ores().getOrDefault("coal", 0) >= 20);
		screenshot("down");
		boolean there = until(200, () -> PokeMine.bot().feet().getY() == Y - 3 && PokeMine.bot().session().ores().getOrDefault("diamond", 0) >= 20 || PokeMine.bot().state() == Bot.State.OFF);
		log("down");
		check("down", "mines the ores that it meets on the way down", seen && ore("coal") >= 20 && ore("diamond") >= 20);
		check("down", "makes torches from the coal and lights the stairs", until(60, () -> BlockPos.betweenClosedStream(base.offset(-2, -3, -18), base.offset(2, 8, 6)).anyMatch(pos -> Compat.id(MC.level.getBlockState(pos).getBlock()).equals("torch"))));
		check("down", "gets to the level and goes on", there && get(() -> PokeMine.bot().state() == Bot.State.WORKING) && alive());
		Game.speed(20);
	}

	/** Far enough down for several turns, with nothing on the way. */
	private void stairs() {
		Config config = fresh();
		arena("stone");
		fill(-2, -4, -20, 2, 9, -14, "bedrock");
		fill(-1, -4, -19, 1, 9, -15, "stone");
		enter(0, 7, -17);
		give("iron_pickaxe", "bread 8", "torch 16");
		run(() -> config.customY = Y - 3);
		Game.speed(60);
		begin();
		boolean there = until(60, () -> PokeMine.bot().feet().getY() == Y - 3);
		int torches = 16 - count("torch");
		log("stairs");
		check("stairs", "leaves stairs that lead back up", there && get(() -> leadsUp(PokeMine.bot().feet(), Y + 7)));
		check("stairs", "does not waste torches (" + torches + ")", torches <= 3);
		Game.speed(20);
	}

	/** Whether a player can walk from here to this height, only by going up one step at a time. */
	private static boolean leadsUp(BlockPos from, int height) {
		var terrain = PokeMine.bot().terrain;
		java.util.Deque<BlockPos> queue = new java.util.ArrayDeque<>(List.of(from));
		Set<BlockPos> seen = new java.util.HashSet<>(queue);
		while (!queue.isEmpty()) {
			BlockPos cell = queue.poll();
			if (cell.getY() >= height) return true;
			for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				for (int up = -1; up <= 1; up++) {
					BlockPos next = cell.relative(d).above(up);
					BlockPos low = up > 0 ? cell : next;
					if (!terrain.floor(next.below()) || !terrain.open(next) || !terrain.open(next.above()) || up != 0 && !terrain.open(low.above(2))) continue;
					if (seen.add(next)) queue.add(next);
				}
			}
		}
		return false;
	}

	/** Starts in the middle of a magma floor, with a tool to make first. */
	private void magma() {
		fresh();
		arena("stone");
		fill(-2, -1, -18, 2, -1, -14, "magma_block");
		enter(0, 0, -16);
		give("diamond_pickaxe", "oak_log 4", "bread 8", "cobblestone 16");
		command("effect give @a instant_health 1 10 true");
		Game.speed(40);
		sleep(500);
		begin();
		boolean made = until(60, () -> PokeMine.bot().tools.hasCheapPickaxe());
		check("magma", "steps off the magma and makes a tool", made && get(() -> !PokeMine.bot().terrain.hot(PokeMine.bot().feet().below())));
		int before = get(() -> PokeMine.bot().session().blocksMined());
		check("magma", "goes on mining", until(60, () -> PokeMine.bot().session().blocksMined() > before + 20) && alive());
		log("magma");
		check("magma", "is hardly hurt", get(() -> MC.player.getHealth()) >= 16);
		Game.speed(20);
	}

	/** Down to the level of ancient debris, through real terrain. */
	private void nether() {
		Config config = fresh();
		command("clear @a", "gamemode spectator @a", "execute in minecraft:the_nether run tp @a 0 90 0");
		until(60, () -> MC.level.dimension() == net.minecraft.world.level.Level.NETHER);
		sleep(6000);
		command("execute in minecraft:the_nether run spreadplayers 0 0 1 60 under 100 false @a", "gamemode survival @a", "effect give @a instant_health 1 10 true", "effect give @a saturation 1 10 true");
		sleep(4000);
		give("iron_pickaxe", "bread 16", "cobblestone 64", "oak_log 8", "torch 32");
		run(() -> config.level = Config.Level.BEST);
		int start = get(() -> PokeMine.bot().feet().getY());
		Game.speed(60);
		begin();
		sleep(3000);
		check("nether", "stays on its level without a pickaxe for ancient debris", get(() -> !PokeMine.bot().status().getString().contains("Y 14")));
		run(() -> PokeMine.bot().stop());
		sleep(1500);
		give("diamond_pickaxe");
		until(20, () -> count("diamond_pickaxe") == 1);
		begin();
		// A sea of lava may be in the way. Then it has to go on where it is.
		until(200, () -> PokeMine.bot().state() == Bot.State.OFF || PokeMine.bot().feet().getY() == 14);
		int end = get(() -> PokeMine.bot().feet().getY());
		// It only knows that it is there in the next tick.
		until(10, () -> !PokeMine.bot().status().getString().contains("Y 14"));
		log("nether");
		check("nether", "digs down from Y " + start + " to Y 14 or as far as it can (Y " + end + ")", get(() -> PokeMine.bot().state() == Bot.State.WORKING && !PokeMine.bot().status().getString().contains("Y 14")));
		int before = get(() -> PokeMine.bot().session().blocksMined());
		// Across a big cave it builds a bridge, and there is next to nothing to mine. It may also turn around there.
		Set<BlockPos> visited = java.util.concurrent.ConcurrentHashMap.newKeySet();
		Game.eachTick = () -> {
			if (MC.player != null) visited.add(PokeMine.bot().feet().immutable());
		};
		check("nether", "keeps mining there", until(60, () -> PokeMine.bot().session().blocksMined() > before + 80 || visited.size() > 40)
			&& alive() && get(() -> PokeMine.bot().state() == Bot.State.WORKING));
		Game.eachTick = () -> {};
		screenshot("nether");
		log("nether");
		run(() -> PokeMine.bot().stop());
		command("gamemode spectator @a", "execute in minecraft:overworld run tp @a " + spawn.getX() + " " + (spawn.getY() + 20) + " " + spawn.getZ());
		until(60, () -> MC.level.dimension() == net.minecraft.world.level.Level.OVERWORLD);
		sleep(3000);
		Game.speed(20);
	}

	/** Everything that depends on answers from the server, with a server that takes more than half a second for them. */
	private void lag() {
		Config config = fresh();
		arena("stone");
		fill(5, 1, -13, 8, 1, -13, "iron_ore");
		enter(0, 0, -16);
		give(item("stone_pickaxe", 105), "oak_log 6", "bread 4", "coal 4", "raw_iron 3", "torch 16");
		Game.speed(40);
		Game.lag(350);
		sleep(1000);
		run(() -> config.toolReserve = 5);
		begin();
		check("lag", "makes an iron pickaxe", until(120, () -> PokeMine.bot().tools.pickaxeUses(true, false) > 200 && PokeMine.bot().inv.count("crafting_table") == 1));
		check("lag", "follows the iron vein", until(60, () -> ore("iron") == 4));
		log("lag");
		run(() -> PokeMine.bot().stop());
		arena("andesite");
		enter(0, 0, -16);
		give("iron_pickaxe", "bread 4", "torch 16");
		run(() -> {
			config.mode = Config.Mode.BLOCKS;
			config.block = "polished_andesite";
			config.blockAmount = 24;
		});
		begin();
		boolean done = finished(120);
		log("lag");
		check("lag", "mines and crafts blocks", done && count("polished_andesite") >= 24);
		Game.lag(0);
		sleep(1000);
		Game.speed(20);
	}

	private void sand() {
		Config config = fresh();
		arena(null);
		fill(-20, -3, -20, 20, -1, 20, "stone");
		fill(8, 0, 6, 14, 1, 13, "sand");
		fill(9, 2, 8, 12, 2, 11, "sand");
		fill(-20, 0, 3, 5, 1, 3, "stone");
		command("effect clear @a", "gamemode survival @a", "tp @a " + base.getX() + ".5 " + Y + " 0.5 0 0");
		sleep(500);
		give("iron_shovel", "bread 8");
		run(() -> {
			config.mode = Config.Mode.BLOCKS;
			config.block = "sand";
			config.blockAmount = 64;
		});
		Game.speed(60);
		begin();
		sleep(3000);
		screenshot("sand");
		boolean done = finished(120);
		log("sand");
		check("sand", "walks to the sand and collects it", done && count("sand") >= 64);
		run(() -> config.block = "packed_ice");
		check("sand", "says what it cannot collect", get(() -> PokeMine.bot().whyNot() != null));
		Game.speed(20);
	}

	private void mobs() {
		Config config = fresh();
		arena("stone");
		fill(-4, 0, -14, 4, 2, 0, "air");
		enter(0, 0, -16);
		give("iron_pickaxe", "iron_sword", "bread 8", "cobblestone 16");
		run(() -> config.torches = false);
		begin();
		sleep(500);
		command("summon zombie " + at(0, 0, -6), "summon skeleton " + at(3, 0, -4), "summon enderman " + at(-3, 0, -2));
		sleep(1500);
		screenshot("mobs");
		// It leaves when it is hurt too much, so there may be no player any more.
		boolean won = until(30, () -> MC.player == null || PokeMine.bot().session().mobsFought() >= 2);
		if (!won) {
			// One got away, and PokeMine does not chase them. The next one stands in the tunnel, where it cannot.
			BlockPos feet = get(() -> PokeMine.bot().feet());
			command("summon skeleton " + feet.getX() + " " + feet.getY() + " " + (feet.getZ() - 4));
			won = until(40, () -> MC.player == null || PokeMine.bot().session().mobsFought() >= 2);
		}
		if (get(() -> MC.player != null)) log("mobs");
		check("mobs", "beats a zombie and a skeleton", won && alive() && get(() -> PokeMine.bot().session().mobsFought()) >= 2);
		if (!alive()) return;
		command("kill @e[type=enderman]");
	}

	/** Endermen next to a zombie and right behind it. Neither a sweeping hit nor a stare may make them angry. */
	private void calm() {
		Config config = fresh();
		arena("stone");
		fill(-4, 0, -14, 4, 2, 0, "air");
		fill(0, -1, -6, 0, -1, -6, "air");
		enter(0, 0, -16);
		give("iron_pickaxe", "iron_sword", "bread 8", "cobblestone 16");
		run(() -> config.torches = false);
		// They do not move or get angry, so what the player does is counted here.
		command("summon zombie " + at(0, 0, -10) + " {NoAI:1b}", "summon enderman " + at(1, 0, -11) + " {NoAI:1b}", "summon enderman " + at(0, -1, -6) + " {NoAI:1b}");
		sleep(500);
		int[] stares = {0, 0};
		Game.eachTick = () -> {
			if (MC.player == null || MC.level == null) return;
			boolean staring = false;
			for (var mob : endermen()) {
				Vec3 way = mob.getEyePosition().subtract(MC.player.getEyePosition());
				if (MC.player.getViewVector(1).dot(way.normalize()) > 1 - 0.025 / way.length() && MC.player.hasLineOfSight(mob)) staring = true;
			}
			stares[0] = staring ? stares[0] + 1 : 0;
			stares[1] = Math.max(stares[1], stares[0]);
		};
		begin();
		boolean won = until(60, () -> PokeMine.bot().session().mobsFought() >= 1);
		sleep(500);
		log("calm");
		var health = get(() -> endermen().stream().map(net.minecraft.world.entity.LivingEntity::getHealth).toList());
		PokeMine.LOGGER.info("E2E INFO calm: endermen {}, stared at for {} ticks", health, stares[1]);
		check("calm", "beats the zombie", won && alive());
		check("calm", "does not hit the endermen next to it", health.equals(List.of(40f, 40f)));
		check("calm", "does not stare at endermen", stares[1] < 5);
		run(() -> PokeMine.bot().stop());
		command("kill @e[type=enderman]");
	}

	private static List<net.minecraft.world.entity.LivingEntity> endermen() {
		return MC.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, MC.player.getBoundingBox().inflate(40), e -> Compat.id(e).equals("enderman"));
	}

	private void creepers() {
		Config config = fresh();
		run(() -> {
			config.torches = false;
			config.leaveAtHealth = 0;
		});
		int beaten = 0, safe = 0;
		// About one in five blows up out of reach or loses sight of the player, so it gets more chances if need be.
		for (int i = 0; i < 4 || beaten == 0 && i < 7; i++) {
			run(() -> PokeMine.bot().stop());
			arena("stone");
			// A cave ahead, and behind the player a tunnel to back away into. The fourth time there is no tunnel.
			boolean cornered = i == 3;
			fill(-3, 0, 0, 3, 2, 20, "air");
			if (!cornered) fill(0, 0, -16, 0, 1, -2, "air");
			enter(0, 0, -2);
			give("iron_pickaxe", "iron_sword", "bread 8", "cobblestone 16");
			begin();
			command("summon creeper " + at(0, 0, 4));
			boolean won = until(30, () -> PokeMine.bot().session().mobsFought() > 0);
			float health = get(() -> MC.player.getHealth());
			if (won && !cornered) beaten++;
			if (health > 14) safe++;
			PokeMine.LOGGER.info("E2E INFO creepers: beaten {}, health {}, cornered {}", won, health, cornered);
		}
		log("creepers");
		check("creepers", "beats creepers", beaten >= 1);
		check("creepers", "is not hurt much by most of them", safe >= 3);
	}

	/** At the edge of a deep cave with mobs that shoot up. The way down has to lead around it. */
	private void cave() {
		Config config = fresh();
		arena("stone");
		fill(-4, 1, -15, 4, 7, -2, "air");
		// It can see this, but should not go there for it.
		fill(3, 1, -6, 4, 1, -5, "diamond_ore");
		enter(0, 5, -16);
		give("iron_pickaxe", "iron_sword", "bread 16", "cobblestone 32", "torch 16");
		run(() -> {
			config.leaveAtHealth = 0;
			config.customY = Y - 3;
		});
		command("summon skeleton " + at(1, 1, -8), "summon creeper " + at(-1, 1, -12));
		sleep(500);
		begin();
		boolean there = until(90, () -> PokeMine.bot().state() == Bot.State.OFF || PokeMine.bot().feet().getY() == Y - 3);
		log("cave");
		check("cave", "gets past mobs that it cannot reach", there && alive());
		check("cave", "gets out of the line of fire", get(() -> MC.player.getHealth()) >= 8);
		command("kill @e[type=!player]");
	}
	/** The same cave, but one skeleton after the other shows up in it. It must not stop for each of them. */
	private void swarm() {
		Config config = fresh();
		arena("stone");
		fill(-4, 1, -15, 4, 7, -2, "air");
		enter(0, 5, -16);
		give("iron_pickaxe", "iron_sword", "bread 16", "cobblestone 32", "torch 16");
		for (String part : new String[] {"head iron_helmet", "chest iron_chestplate", "legs iron_leggings", "feet iron_boots"}) command("item replace entity @a armor." + part.replace(" ", " with "));
		run(() -> {
			config.leaveAtHealth = 0;
			config.customY = Y - 3;
		});
		command("summon skeleton " + at(1, 1, -8));
		sleep(500);
		begin();
		boolean there = false;
		for (int i = 0; i < 9 && !there; i++) {
			there = until(3, () -> MC.player.isDeadOrDying() || PokeMine.bot().feet().getY() == Y - 3);
			if (!there) command("summon skeleton " + at(i % 3 * 3 - 3, 1, -10 + i % 4 * 2));
		}
		there = there || until(60, () -> MC.player.isDeadOrDying() || PokeMine.bot().feet().getY() == Y - 3);
		log("swarm");
		check("swarm", "gets away from a cave where more and more skeletons show up", there && alive());
		check("swarm", "is not shot much on the way", get(() -> MC.player.getHealth()) >= 10);
		command("kill @e[type=!player]");
	}


	/** A gap next to a floor that is lower than a full block. Whoever stands on that is in the way of a bridge. */
	private void mud() {
		Config config = fresh();
		arena("stone");
		fill(-2, -5, -16, 2, 6, 6, "bedrock");
		fill(-1, -4, -16, 1, 5, 6, "air");
		fill(-1, -1, -16, 1, -1, -11, "soul_sand");
		fill(-1, -2, -16, 1, -2, -11, "stone");
		fill(-1, -1, -5, 1, -1, 6, "stone");
		enter(0, 0, -15);
		give("iron_pickaxe", "bread 8", "cobblestone 64", "torch 16");
		run(() -> {
			config.customY = Y;
			config.tunnelLength = 0;
		});
		Game.speed(40);
		begin();
		boolean over = until(90, () -> PokeMine.bot().feet().getZ() >= base.getZ() - 4);
		log("mud");
		check("mud", "gets over a gap from soul sand", over && alive());
		Game.speed(20);
	}

	private void food() {
		fresh();
		arena("stone");
		enter(0, 0, -16);
		give("iron_pickaxe", "bread 8", "rotten_flesh 8");
		command("effect give @a hunger 12 120 true");
		until(30, () -> MC.player.getFoodData().getFoodLevel() < 12);
		command("effect clear @a");
		begin();
		boolean ate = until(30, () -> MC.player.getFoodData().getFoodLevel() >= 15);
		log("food");
		check("food", "eats bread and leaves the rotten flesh", ate && count("bread") < 8 && count("rotten_flesh") == 8);
	}

	/** A full inventory: junk goes out first, then loot goes into the chest. */
	private void chest() {
		Config config = fresh();
		arena("stone");
		fill(1, 0, -14, 4, 2, -13, "iron_ore");
		fill(1, 0, -12, 3, 0, -12, "diamond_ore");
		fill(1, 1, -12, 3, 1, -12, "lapis_ore");
		fill(1, 0, -11, 3, 1, -11, "redstone_ore");
		fill(1, 0, -10, 3, 1, -10, "coal_ore");
		enter(0, 0, -16);
		give("iron_pickaxe", "bread 8", "chest", "andesite 192", "raw_iron 832", "raw_copper 640", "raw_gold 256", item("stone_pickaxe", 125), "cobblestone 64", "torch 64");
		run(() -> config.detour = 8);
		Game.speed(60);
		begin();
		// It may walk over the andesite again once there is room for it, so what counts is that it was gone.
		boolean worn = until(60, () -> PokeMine.bot().inv.count("stone_pickaxe") == 0);
		boolean thrown = until(60, () -> PokeMine.bot().inv.count("andesite") < 192);
		boolean stored = until(120, () -> !PokeMine.bot().session().chests().isEmpty() || PokeMine.bot().state() == Bot.State.OFF) && get(() -> !PokeMine.bot().session().chests().isEmpty());
		log("chest");
		check("chest", "throws out andesite and a worn stone pickaxe", thrown && worn);
		check("chest", "fills a chest and remembers where it is", stored && count("raw_iron") + count("raw_copper") < 832 + 640);
		Game.speed(20);
	}

	private void takeover() {
		fresh();
		arena("stone");
		enter(0, 0, -16);
		give("iron_pickaxe");
		begin();
		sleep(1000);
		run(() -> MC.options.keyLeft.setDown(true));
		check("takeover", "pauses when the player moves", until(3, () -> PokeMine.bot().state() == Bot.State.PAUSED));
		run(() -> MC.options.keyLeft.setDown(false));
		run(PokeMine::toggle);
		check("takeover", "goes on after that", until(3, () -> PokeMine.bot().state() == Bot.State.WORKING));
		sleep(500);
		run(() -> MC.pauseGame(false));
		sleep(500);
		check("takeover", "waits while the pause screen is open", get(() -> PokeMine.bot().state() == Bot.State.WORKING && !PokeMine.bot().isWorking()));
		run(() -> Compat.setScreen(null));
		sleep(500);
		check("takeover", "goes on when it closes", get(() -> PokeMine.bot().isWorking()));
	}

	/** Real terrain with caves: down from the surface to the diamond level and some minutes of mining. */
	private void world() {
		Config config = fresh();
		String spot = System.getenv("E2E_SPOT");
		base = spot == null ? spawn : new BlockPos(Integer.parseInt(spot.split(",")[0]), Integer.parseInt(spot.split(",")[1]), Integer.parseInt(spot.split(",")[2]));
		command("gamemode survival @a", "tp @a " + base.getX() + " " + base.getY() + " " + base.getZ(), "clear @a", "gamerule doMobSpawning true", "gamerule spawn_mobs true");
		sleep(4000);
		until(60, () -> MC.player.onGround());
		command( "effect clear @a", "effect give @a saturation 1 10 true", "effect give @a instant_health 1 10 true");
		sleep(1500);
		give("iron_pickaxe", "iron_pickaxe", "iron_sword", "bread 32", "oak_log 16", "torch 64", "cobblestone 64");
		for (String part : new String[] {"head iron_helmet", "chest iron_chestplate", "legs iron_leggings", "feet iron_boots"}) command("item replace entity @a armor." + part.replace(" ", " with "));
		run(() -> {
			config.level = Config.Level.BEST;
			config.tunnelLength = 32;
			// There is so much of these on the way that it would take a long time.
			config.ores.removeAll(Set.of("coal", "copper"));
		});
		Game.speed(80);
		begin();
		boolean down = until(240, () -> PokeMine.bot().state() == Bot.State.OFF || PokeMine.bot().feet().getY() == -58);
		log("world");
		int before = get(() -> PokeMine.bot().session().blocksMined());
		check("world", "digs down to Y -58", down && get(() -> PokeMine.bot().state() == Bot.State.WORKING));
		sleep(20000);
		screenshot("world");
		boolean stopped = finished(100);
		log("world");
		check("world", "keeps mining in real terrain", !stopped && alive() && get(() -> PokeMine.bot().session().blocksMined() > before + 100));
		check("world", "finds ores", get(() -> PokeMine.bot().session().oreCount() > 0));
		command("gamerule doMobSpawning false", "gamerule spawn_mobs false");
		Game.speed(20);
	}

	private void death() {
		fresh();
		arena("stone");
		enter(0, 0, -16);
		give("iron_pickaxe");
		begin();
		sleep(500);
		command("kill @a");
		check("death", "stops when the player dies", until(5, () -> PokeMine.bot().state() == Bot.State.OFF && PokeMine.bot().session().reason().getString().contains("died")));
		run(() -> {
			MC.player.respawn();
			Compat.setScreen(null);
		});
		until(10, () -> MC.player != null && MC.player.isAlive());
	}

	private void health() {
		fresh();
		arena("stone");
		enter(0, 0, -16);
		give("iron_pickaxe");
		begin();
		sleep(500);
		// With a screen open, because that must not keep it from watching out.
		run(() -> Compat.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(MC.player)));
		sleep(500);
		command("damage @p 15");
		check("health", "leaves the world when health is low, even behind a screen", until(20, () -> MC.level == null && Compat.screen() instanceof SummaryScreen));
		screenshot("summary-health");
		run(() -> Compat.setScreen(new TitleScreen()));
		sleep(1000);
	}

	/** Opens a world to a second game, which runs {@link #join}, and gives it a place to mine. */
	private void host() {
		fresh();
		arena("stone");
		fill(0, 0, -16, 0, 1, -16, "air");
		run(Game::openToLan);
		boolean joined = until(600, () -> MC.getConnection().getOnlinePlayers().size() == 2);
		check("host", "the other player joins", joined);
		sleep(3000);
		command("tp @a[gamemode=survival] " + base.getX() + ".5 " + Y + " " + (base.getZ() - 16) + ".5 0 0", "give @a[gamemode=survival] bread 8", "give @a[gamemode=survival] iron_pickaxe");
		for (int visit = 1; visit <= 3; visit++) {
			check("host", "the other player leaves after visit " + visit, until(300, () -> MC.getConnection().getOnlinePlayers().size() == 1));
			if (visit < 3) check("host", "the other player comes back", until(200, () -> MC.getConnection().getOnlinePlayers().size() == 2));
		}
	}

	/** Stops in different ways while the player sneaks at the edge of a bridge, high above the ground. */
	private void edge() {
		for (String how : new String[] {"stop", "pause", "menu", "time"}) {
			Config config = fresh();
			arena("stone");
			fill(-14, -5, -12, 14, 9, 54, "air");
			enter(0, 0, -16);
			give("iron_pickaxe", "bread 8", "cobblestone 64");
			run(() -> config.torches = false);
			begin();
			// Far out over the edge, and still on the way out.
			boolean out = until(60, () -> {
				boolean now = MC.player.onGround() && MC.player.isShiftKeyDown() && over() > 0.6;
				if (now) {
					// The furthest it gets, and still moving. Without sneaking, the player would slip off now.
					MC.player.setPos(MC.player.getX(), MC.player.getY(), PokeMine.bot().feet().getZ() + 0.27);
					MC.player.setDeltaMovement(0, -0.08, 0.04);
				}
				if (now) switch (how) {
					case "stop" -> PokeMine.bot().stop();
					case "pause" -> PokeMine.toggle();
					case "menu" -> Compat.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(MC.player));
					default -> PokeMine.bot().finish(Bot.Ending.TIME, "time");
				}
				return now;
			});
			sleep(3000);
			check("edge", "does not fall off a bridge after \"" + how + "\"", out && get(() -> MC.player.getY() > Y - 0.5));
			if (how.equals("menu")) {
				run(() -> MC.player.closeContainer());
				check("edge", "goes on after the menu", until(30, () -> PokeMine.bot().feet().getZ() - base.getZ() > -8) && get(() -> MC.player.getY() > Y - 0.5));
			}
			run(() -> PokeMine.bot().stop());
		}
	}

	/** How far the player is from the middle of the block that holds them, along the way to the south, or 0. */
	private double over() {
		BlockPos feet = PokeMine.bot().feet();
		if (!MC.level.getBlockState(feet.below()).isAir()) return 0;
		return MC.player.getZ() - feet.getZ() + 0.5;
	}

	private static final String DEMO = "PokeMine test";
	private static final List<String> KIT = List.of("iron_pickaxe", "iron_sword", "bread", "oak_log", "torch");

	/** Everything in the inventory that is not part of what the player started with. */
	private static Map<String, Integer> gained() {
		return get(() -> {
			Map<String, Integer> all = new java.util.TreeMap<>();
			for (int i = 0; i < 36; i++) {
				var stack = PokeMine.bot().inv.get(i);
				if (!stack.isEmpty() && !KIT.contains(Compat.id(stack))) all.merge(Compat.id(stack), stack.getCount(), Integer::sum);
			}
			return all;
		});
	}

	private static Map<String, Integer> contents(BlockPos... chests) {
		var server = MC.getSingleplayerServer();
		return server.submit(() -> {
			Map<String, Integer> all = new java.util.TreeMap<>();
			for (BlockPos pos : chests) {
				if (!(server.overworld().getBlockEntity(pos) instanceof net.minecraft.world.Container chest)) continue;
				for (int i = 0; i < chest.getContainerSize(); i++) if (!chest.getItem(i).isEmpty()) all.merge(Compat.id(chest.getItem(i)), chest.getItem(i).getCount(), Integer::sum);
			}
			return all;
		}).join();
	}

	private static BlockPos ground(BlockPos at) {
		return MC.level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
	}

	private static boolean fitsChest(BlockPos pos) {
		return MC.level.getFluidState(pos).isEmpty() && MC.level.getBlockState(pos).canBeReplaced() && MC.level.getBlockState(pos.above()).getCollisionShape(MC.level, pos.above()).isEmpty()
			&& MC.level.getBlockState(pos.below()).isFaceSturdy(MC.level, pos.below(), net.minecraft.core.Direction.UP);
	}

	/** The western half of the nearest place for a large chest with room in front of it. */
	private static BlockPos chestSpot(BlockPos spawn) {
		BlockPos best = null;
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				BlockPos west = ground(spawn.offset(x, 0, z)), east = ground(west.east()), front = ground(west.south());
				if (west.getY() != east.getY() || west.getY() != front.getY() || !fitsChest(west) || !fitsChest(east) || !fitsChest(front)) continue;
				if (best == null || west.distSqr(spawn) < best.distSqr(spawn)) best = west;
			}
		}
		return best;
	}

	/**
	 * Mines down from the spawn of a new world with a random seed, then puts everything it got into a chest there.
	 * The world stays in the saves folder of the run.
	 */
	private void demo() {
		Config config = fresh();
		Game.createWorld(DEMO, net.minecraft.world.level.levelgen.WorldOptions.randomSeed());
		sleep(5000);
		base = get(Game::worldSpawn);
		String top = "execute positioned " + base.getX() + ".5 0 " + base.getZ() + ".5 positioned over motion_blocking_no_leaves run tp @a ~ ~ ~ 0 0";
		command(top);
		sleep(3000);
		until(60, () -> MC.player.onGround());
		BlockPos start = get(() -> MC.player.blockPosition());
		PokeMine.LOGGER.info("E2E INFO demo: world spawn {}, start {}, seed {}", base.toShortString(), start.toShortString(), MC.getSingleplayerServer().overworld().getSeed());
		give("iron_pickaxe", "iron_pickaxe", "iron_sword", "bread 32", "oak_log 16", "torch 64");
		for (String part : new String[] {"head iron_helmet", "chest iron_chestplate", "legs iron_leggings", "feet iron_boots"}) command("item replace entity @a armor." + part.replace(" ", " with "));
		screenshot("demo-start");
		run(() -> {
			config.level = Config.Level.BEST;
			config.timeLimit = 7;
			// Everything it finds goes into the chest at the end, so nothing is thrown out or left below.
			config.dropJunk = false;
			config.useChests = false;
		});
		Game.speed(60);
		begin();
		int lowest = start.getY();
		for (int i = 0; i < 90 && get(() -> PokeMine.bot().state()) == Bot.State.WORKING; i++) {
			sleep(5000);
			lowest = Math.min(lowest, get(() -> MC.player == null ? 999 : MC.player.blockPosition().getY()));
			if (i % 10 == 5) screenshot("demo-" + i);
		}
		Game.speed(20);
		log("demo");
		check("demo", "is alive when the time is up", get(() -> PokeMine.bot().state() == Bot.State.OFF && MC.player != null) && alive());
		check("demo", "went down to Y " + lowest, lowest < -50);
		check("demo", "found ores", get(() -> PokeMine.bot().session().oreCount() > 0));

		command(top);
		sleep(6000);
		BlockPos west = get(() -> chestSpot(start));
		BlockPos east = west.east();
		command("setblock " + west.getX() + " " + west.getY() + " " + west.getZ() + " chest[facing=south,type=right]", "setblock " + east.getX() + " " + east.getY() + " " + east.getZ() + " chest[facing=south,type=left]",
			"tp @a " + west.getX() + ".5 " + west.getY() + " " + (west.getZ() + 1) + ".6 180 45");
		sleep(1500);
		Map<String, Integer> gained = gained();
		run(() -> MC.gameMode.useItemOn(MC.player, net.minecraft.world.InteractionHand.MAIN_HAND,
			new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(west), net.minecraft.core.Direction.UP, west, false)));
		check("demo", "opens the chest", until(10, () -> MC.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu));
		for (int i = 0; i < 36; i++) {
			int slot = i;
			run(() -> {
				var stack = PokeMine.bot().inv.get(slot);
				var menu = MC.player.containerMenu;
				if (!stack.isEmpty() && !KIT.contains(Compat.id(stack))) Compat.click(menu.containerId, cc.noahwilliams.pokemine.bot.Inv.menuSlot(menu, MC.player, slot), 0, Compat.Click.QUICK_MOVE, MC.player);
			});
			sleep(100);
		}
		sleep(1000);
		screenshot("demo-chest-open");
		Map<String, Integer> inside = contents(west, east);
		PokeMine.LOGGER.info("E2E INFO demo: chest at {} holds {}", west.toShortString(), inside);
		check("demo", "everything it got is in the chest", inside.equals(gained) && gained().isEmpty() && !inside.isEmpty());
		run(() -> MC.player.closeContainer());
		sleep(2000);
		screenshot("demo-chest");
		check("demo", "stands safely in front of the chest", get(() -> MC.player.onGround() && !MC.player.isInWall()));
		leave();
		check("demo", "saves the world and leaves it", get(() -> MC.level == null && MC.getSingleplayerServer() == null));
	}

	/** Opens the world of "demo" again, for example a copy given with -Pworld=PATH, and shows what is in it. */
	private void look() {
		fresh();
		Game.openWorld(DEMO);
		sleep(6000);
		PokeMine.LOGGER.info("E2E INFO look: {} at {}, {} with {}", get(() -> MC.player.getName().getString()), get(() -> MC.player.blockPosition().toShortString()), get(() -> MC.gameMode.getPlayerMode().getName()), inventory());
		BlockPos spawn = get(Game::worldSpawn);
		BlockPos[] chests = get(() -> BlockPos.betweenClosedStream(spawn.offset(-10, -10, -10), spawn.offset(10, 10, 10)).map(BlockPos::immutable)
			.filter(pos -> Compat.id(MC.level.getBlockState(pos).getBlock()).equals("chest")).toArray(BlockPos[]::new));
		PokeMine.LOGGER.info("E2E INFO look: world spawn {}, chests at {} hold {}", spawn.toShortString(), java.util.Arrays.toString(chests), contents(chests));
		check("look", "the chest at the world spawn is full of loot", chests.length == 2 && !contents(chests).isEmpty());
		screenshot("look");
		leave();
	}

	/** Joins the world of the "host" game. */
	private void visit() {
		for (int i = 0; i < 20 && get(() -> MC.player == null); i++) {
			run(Game::joinLan);
			until(20, () -> MC.player != null);
		}
		until(120, () -> PokeMine.bot().inv.count("iron_pickaxe") > 0 && MC.player.onGround());
		sleep(3000);
	}

	private static boolean asks() {
		return get(() -> Compat.screen() instanceof cc.noahwilliams.pokemine.gui.ServerScreen && PokeMine.bot().state() == Bot.State.OFF);
	}

	private static boolean works() {
		return get(() -> !(Compat.screen() instanceof cc.noahwilliams.pokemine.gui.ServerScreen) && PokeMine.bot().state() == Bot.State.WORKING);
	}

	private void leave() {
		run(() -> {
			PokeMine.bot().stop();
			Compat.leaveWorld(net.minecraft.network.chat.Component.literal("e2e"), new TitleScreen());
		});
		until(20, () -> MC.level == null && MC.getConnection() == null);
		sleep(5000);
	}

	/** Plays on the world of {@link #host}, as on any server. */
	private void join() {
		Config config = fresh();
		run(() -> config.allowedServers.clear());
		visit();
		run(PokeMine::requestStart);
		check("join", "asks whether the server allows it", asks());
		press("pokemine.server.yes");
		check("join", "starts after a yes, and does not remember it without the tick", works() && get(() -> Config.load().allowedServers.isEmpty()));
		run(() -> {
			PokeMine.bot().stop();
			PokeMine.requestStart();
		});
		check("join", "does not ask twice in one visit", works());
		leave();
		visit();
		run(() -> {
			config.timeLimit = 1;
			config.logOffAfterTime = true;
			PokeMine.requestStart();
		});
		check("join", "asks again on the next visit", asks());
		press("pokemine.server.remember");
		screenshot("server");
		press("pokemine.server.yes");
		check("join", "remembers the server with the tick", works() && get(() -> Config.load().allowedServers.size() == 1));
		long start = System.nanoTime();
		check("join", "stops when the time is up", until(90, () -> PokeMine.bot().state() == Bot.State.OFF));
		long seconds = (System.nanoTime() - start) / 1_000_000_000L;
		check("join", "after one minute, not sooner or later (" + seconds + " s)", seconds >= 58 && seconds <= 64);
		check("join", "disconnects and shows the summary", until(20, () -> MC.level == null && MC.getConnection() == null && Compat.screen() instanceof SummaryScreen));
		check("join", "has mined on the server", get(() -> PokeMine.bot().session().blocksMined() > 25));
		PokeMine.LOGGER.info("E2E INFO join: {} blocks", get(() -> PokeMine.bot().session().blocksMined()));
		screenshot("summary-server");
		visit();
		run(PokeMine::requestStart);
		check("join", "does not ask on a server it remembers", works());
		leave();
	}

	/** Pictures for the readme and the website. */
	private void photos() {
		Config config = fresh();
		arena("deepslate");
		fill(0, 0, -19, 0, 1, -8, "air");
		for (int z = -18; z <= -8; z += 3) fill(-4, 1, z, 4, 1, z, "air");
		for (int z = -14; z <= -9; z += 5) set(0, 0, z, "torch");
		fill(-1, 0, -12, -1, 1, -12, "deepslate_redstone_ore");
		set(1, 0, -13, "deepslate_iron_ore");
		fill(0, 1, -7, 1, 2, -6, "deepslate_diamond_ore");
		set(-1, 0, -8, "deepslate_gold_ore");
		set(1, 0, -10, "deepslate_lapis_ore");
		command("tp @a " + base.getX() + ".5 " + base.getY() + " " + (base.getZ() - 16) + ".5 0 0", "gamemode survival @a", "effect clear @a");
		give(item("diamond_pickaxe", 300, "efficiency 4", "fortune 3", "unbreaking 3"), "iron_sword", "torch 48", "cooked_beef 24", "oak_log 16", "coal 18", "cobbled_deepslate 40", "raw_iron 7");
		run(() -> {
			config.timeLimit = 60;
			config.logOffAfterTime = true;
			MC.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
		});
		sleep(2000);
		run(() -> MC.pauseGame(false));
		sleep(400);
		screenshot("photo-pause");
		press("pokemine.pause.off");
		screenshot("photo-home");
		for (String page : new String[] {"ores", "blocks", "timer", "tools"}) {
			press("pokemine.page." + page);
			screenshot("photo-" + page);
		}
		run(() -> Compat.setScreen(null));
		begin();
		for (int i = 0; i < 40; i++) {
			screenshot("photo-work-" + (i < 10 ? "0" : "") + i);
			sleep(200);
		}
	}

	private void timer() {
		Config config = fresh();
		arena("stone");
		fill(-3, 1, -8, -3, 2, -7, "coal_ore");
		enter(0, 0, -16);
		give("iron_pickaxe", "bread 8", "torch 16");
		run(() -> {
			config.timeLimit = 1;
			config.logOffAfterTime = true;
		});
		begin();
		boolean off = finished(75);
		check("timer", "stops when the time is up", off && get(() -> PokeMine.bot().leavingIn()) >= 0);
		screenshot("leaving");
		int seconds = get(() -> PokeMine.bot().session().seconds());
		check("timer", "after one minute, not sooner or later (" + seconds + " s)", seconds >= 60 && seconds <= 62);
		check("timer", "logs off and shows the summary", until(20, () -> MC.level == null && Compat.screen() instanceof SummaryScreen));
		screenshot("summary");
	}
}
