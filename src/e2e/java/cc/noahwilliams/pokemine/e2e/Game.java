package cc.noahwilliams.pokemine.e2e;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.compat.Compat;
import java.io.File;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Drives the real game from a test thread. */
final class Game {
	static final Minecraft MC = Minecraft.getInstance();

	/** Counts client ticks. */
	static volatile int ticks;
	private static int wanted = 20;
	/** Done in every tick while a scenario needs it. */
	static volatile Runnable eachTick = () -> {};

	private Game() {}

	/** Runs something on the client thread and waits for it. */
	static <T> T get(Supplier<T> what) {
		if (MC.isSameThread()) return what.get();
		try {
			var future = MC.submit(what);
			try {
				return future.get(40, TimeUnit.SECONDS);
			} catch (java.util.concurrent.TimeoutException e) {
				for (int i = 0; i < 3; i++) {
					for (var entry : Thread.getAllStackTraces().entrySet()) {
						if (!entry.getKey().getName().equals("Render thread")) continue;
						StringBuilder trace = new StringBuilder();
						for (var line : entry.getValue()) trace.append("\n    ").append(line);
						PokeMine.LOGGER.warn("E2E SLOW client thread {}", trace);
					}
					sleep(500);
				}
				return future.get(90, TimeUnit.SECONDS);
			}
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	static void run(Runnable what) {
		get(() -> {
			what.run();
			return true;
		});
	}

	static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Waits until something is true on the client thread. Returns whether it was in time. The time is counted in game
	 * ticks at the speed that was asked for, because old versions and slow computers do not get that fast.
	 */
	static boolean until(int seconds, BooleanSupplier what) {
		int last = ticks + seconds * wanted;
		long end = System.nanoTime() + seconds * 8_000_000_000L;
		while (ticks < last && System.nanoTime() < end) {
			// Tasks can get lost when the world closes.
			try {
				if (MC.submit(what::getAsBoolean).get(5, TimeUnit.SECONDS)) return true;
			} catch (java.util.concurrent.TimeoutException e) {
				PokeMine.LOGGER.warn("The client thread did not answer");
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			sleep(100);
		}
		return false;
	}

	/** Out of the way of whoever is using the computer. The game keeps drawing, so screenshots still work. */
	static void hideWindow() {
		run(() -> {
			//#if MC >= 1.21.9
			long handle = MC.getWindow().handle();
			//#else
			//$$ long handle = MC.getWindow().getWindow();
			//#endif
			//#if MC >= 26.3
			org.lwjgl.sdl.SDLVideo.SDL_HideWindow(handle);
			//#else
			//$$ org.lwjgl.glfw.GLFW.glfwHideWindow(handle);
			//#endif
		});
	}

	/** Runs a command as the server and gives it time to reach the client. */
	static void command(String... commands) {
		var server = MC.getSingleplayerServer();
		for (String command : commands) {
			try {
				server.submit(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command)).get(30, TimeUnit.SECONDS);
			} catch (Exception e) {
				throw new RuntimeException(command, e);
			}
		}
		sleep(150);
	}

	static void createWorld(String name) {
		createWorld(name, 20261223L);
	}

	static void createWorld(String name, long seed) {
		run(() -> {
			//#if MC >= 26.1
			var settings = new LevelSettings(name, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
			//#elseif MC >= 1.21.11
			//$$ var settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.NORMAL, true, new net.minecraft.world.level.gamerules.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
			//#elseif MC >= 1.21.2
			//$$ var settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
			//#else
			//$$ var settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(), WorldDataConfiguration.DEFAULT);
			//#endif
			var options = new WorldOptions(seed, true, false);
			//#if MC >= 1.20.3
			MC.createWorldOpenFlows().createFreshLevel(name, settings, options, WorldPresets::createNormalWorldDimensions, new TitleScreen());
			//#else
			//$$ MC.createWorldOpenFlows().createFreshLevel(name, settings, options, WorldPresets::createNormalWorldDimensions);
			//#endif
		});
		if (!until(180, () -> MC.player != null && MC.level != null && Compat.screen() == null)) throw new IllegalStateException("The world did not open");
	}

	/** Opens a world that is already in the saves folder. */
	static void openWorld(String name) {
		//#if MC >= 1.20.5
		run(() -> MC.createWorldOpenFlows().openWorld(name, () -> {}));
		//#else
		//$$ if (true) throw new UnsupportedOperationException();
		//#endif
		if (!until(180, () -> MC.player != null && MC.level != null && Compat.screen() == null)) throw new IllegalStateException("The world did not open");
	}

	static net.minecraft.core.BlockPos worldSpawn() {
		//#if MC >= 1.21.9
		return MC.getSingleplayerServer().overworld().getRespawnData().pos();
		//#else
		//$$ return MC.getSingleplayerServer().overworld().getSharedSpawnPos();
		//#endif
	}

	private static volatile long lag;

	/** Holds back everything the server sends, like a server that is far away or overloaded. */
	static void lag(int millis) {
		lag = TimeUnit.MILLISECONDS.toNanos(millis);
		run(() -> {
			var connection = MC.getConnection().getConnection();
			io.netty.channel.Channel channel = null;
			for (var field : net.minecraft.network.Connection.class.getDeclaredFields()) {
				if (field.getType() != io.netty.channel.Channel.class) continue;
				try {
					field.setAccessible(true);
					channel = (io.netty.channel.Channel) field.get(connection);
				} catch (IllegalAccessException e) {
					throw new RuntimeException(e);
				}
			}
			if (channel.pipeline().get("e2e_lag") != null) return;
			channel.pipeline().addBefore(channel.pipeline().context(connection).name(), "e2e_lag", new io.netty.channel.ChannelInboundHandlerAdapter() {
				private long last;

				@Override
				public void channelRead(io.netty.channel.ChannelHandlerContext context, Object message) {
					// Never before what came earlier, also when the lag gets shorter.
					last = Math.max(last + 1, System.nanoTime() + lag);
					context.executor().schedule(() -> context.fireChannelRead(message), last - System.nanoTime(), TimeUnit.NANOSECONDS);
				}
			});
		});
	}

	private static final int PORT = 25599;

	static void openToLan() {
		var server = MC.getSingleplayerServer();
		server.setUsesAuthentication(false);
		//#if MC >= 26.3
		server.publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, PORT);
		//#elseif MC >= 26.2
		//$$ server.publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, GameType.SURVIVAL, true, PORT);
		//#else
		//$$ server.publishServer(GameType.SURVIVAL, true, PORT);
		//#endif
	}

	static void joinLan() {
		String ip = "localhost:" + PORT;
		var address = net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(ip);
		//#if MC >= 1.20.5
		net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new TitleScreen(), MC, address, new net.minecraft.client.multiplayer.ServerData("e2e", ip, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null);
		//#elseif MC >= 1.20.2
		//$$ net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new TitleScreen(), MC, address, new net.minecraft.client.multiplayer.ServerData("e2e", ip, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
		//#else
		//$$ net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new TitleScreen(), MC, address, new net.minecraft.client.multiplayer.ServerData("e2e", ip, false), false);
		//#endif
	}

	static void screenshot(String name) {
		run(() -> {
			//#if MC >= 26.2
			MC.gui.toastManager().clear();
			//#elseif MC >= 1.21.2
			//$$ MC.getToastManager().clear();
			//#else
			//$$ MC.getToasts().clear();
			//#endif
		});
		sleep(350);
		File dir = new File(MC.gameDirectory, "shots");
		dir.mkdirs();
		run(() -> {
			//#if MC >= 26.2
			var target = MC.gameRenderer.mainRenderTarget();
			//#else
			//$$ var target = MC.getMainRenderTarget();
			//#endif
			//#if MC >= 1.21.5
			Screenshot.takeScreenshot(target, image -> {
				try (image) {
					image.writeToFile(new File(dir, name + ".png"));
				} catch (java.io.IOException e) {
					PokeMine.LOGGER.error("screenshot", e);
				}
			});
			//#else
			//$$ try (var image = Screenshot.takeScreenshot(target)) {
				//$$ image.writeToFile(new File(dir, name + ".png"));
			//$$ } catch (java.io.IOException e) {
				//$$ PokeMine.LOGGER.error("screenshot", e);
			//$$ }
			//#endif
		});
		sleep(250);
	}

	/** An item for /give, with damage and enchantments in the syntax of this version. */
	static String item(String id, int damage, String... enchantments) {
		StringBuilder levels = new StringBuilder();
		//#if MC >= 1.20.5
		for (String e : enchantments) levels.append(levels.isEmpty() ? "" : ",").append('"').append("minecraft:").append(e.split(" ")[0]).append("\":").append(e.split(" ")[1]);
		//#if MC >= 1.21.5
		String all = "{" + levels + "}";
		//#else
		//$$ String all = "{levels:{" + levels + "}}";
		//#endif
		return id + "[damage=" + damage + ",enchantments=" + all + "]";
		//#else
		//$$ for (String e : enchantments) levels.append(levels.isEmpty() ? "" : ",").append("{id:\"minecraft:").append(e.split(" ")[0]).append("\",lvl:").append(e.split(" ")[1]).append("s}");
		//$$ return id + "{Damage:" + damage + ",Enchantments:[" + levels + "]}";
		//#endif
	}

	/** Makes the game run faster where Minecraft can. */
	static int speed(int rate) {
		wanted = rate;
		//#if MC >= 1.20.3
		command("tick rate " + rate);
		Speed.rate = rate;
		return rate;
		//#else
		//$$ return 20;
		//#endif
	}
}
