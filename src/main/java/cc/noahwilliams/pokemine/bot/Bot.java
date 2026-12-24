package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.Config;
import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.task.BreatheTask;
import cc.noahwilliams.pokemine.bot.task.DigTask;
import cc.noahwilliams.pokemine.bot.task.EatTask;
import cc.noahwilliams.pokemine.bot.task.SmeltTask;
import cc.noahwilliams.pokemine.bot.task.StationTask;
import cc.noahwilliams.pokemine.bot.task.SurfaceTask;
import cc.noahwilliams.pokemine.bot.task.TunnelTask;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.data.BuildBlock;
import cc.noahwilliams.pokemine.data.Ore;
import cc.noahwilliams.pokemine.gui.SummaryScreen;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Runs the tasks, one tick at a time, and looks after everything that is more urgent than mining. */
public final class Bot {
	public enum State { OFF, WORKING, PAUSED }

	/** Why PokeMine stopped. */
	public enum Ending { USER, TIME, GOAL, FULL, TOOLS, STUCK, DANGER, LOST }

	/** Ticks between saying that PokeMine logs off and doing it, so that the player can still cancel it. */
	private static final int LEAVE_DELAY = 100;

	public final Terrain terrain = new Terrain();
	public final Inv inv = new Inv();
	public final Tools tools = new Tools(inv);
	public final Scanner scanner = new Scanner(terrain);
	public final Controls controls = new Controls();
	public final Look look = new Look();
	public final Supplies supplies = new Supplies(this);
	public Chores chores = new Chores(this);
	public final Combat combat = new Combat(this);
	private final Minecraft mc = Minecraft.getInstance();

	private State state = State.OFF;
	private Session session = new Session();
	private final Deque<Task> stack = new ArrayDeque<>();
	private final List<BlockPos> loot = new ArrayList<>();
	private final List<BlockPos> stations = new ArrayList<>();
	private final LongOpenHashSet skipped = new LongOpenHashSet();
	private final Set<Block> wanted = Collections.newSetFromMap(new IdentityHashMap<>());
	private BuildBlock building;
	private int startCount;
	private Level startLevel;
	private Vec3 lastPosition;
	private int ticks, menuTicks, leaveTicks = -1, foodPause, warnedTool;
	/** For noticing that nothing happens any more: since when, where and after how many blocks, and how often already. */
	private int minedAt, movedAt, minedBefore, hangs, lastAnswer;
	private Vec3 stoodAt;
	private long lastNanos;
	private float lastHealth;
	private Component leaveReason;
	private boolean oldPauseOnLostFocus, fighting, suspended;
	/** Where to step back to after stopping at the edge of a deep drop, or null, and for how many more ticks to try. */
	private BlockPos retreat;
	private int retreatTicks;

	public State state() {
		return state;
	}

	/** Whether PokeMine is moving the player right now. */
	public boolean isWorking() {
		return state == State.WORKING && !suspended;
	}

	public Session session() {
		return session;
	}

	/** How many ticks PokeMine has worked since it was started. */
	int ticks() {
		return ticks;
	}

	/** Seconds until the time limit, or -1 without one. */
	public int secondsLeft() {
		int limit = PokeMine.config().timeLimit * 60;
		return limit == 0 ? -1 : Math.max(0, limit - session.seconds());
	}

	/** Seconds until PokeMine leaves the world, or -1 if it is not about to. */
	public int leavingIn() {
		return leaveTicks < 0 ? -1 : leaveTicks / 20 + 1;
	}

	/** What PokeMine is doing at the moment. */
	public Component status() {
		if (state == State.OFF) return Component.translatable("pokemine.status.off");
		if (state == State.PAUSED || suspended) return Component.translatable("pokemine.status.paused");
		if (fighting) return Component.translatable("pokemine.status.fighting");
		for (Task task : stack) {
			Component status = task.status();
			if (status != null) return status;
		}
		return Component.translatable("pokemine.status.tunnel");
	}

	private static final boolean DEBUG = Boolean.getBoolean("pokemine.debug");

	/** For finding out why PokeMine did something. Shown when the game runs with {@code -Dpokemine.debug=true}. */
	public void debug(String message, Object... args) {
		if (DEBUG) PokeMine.LOGGER.info(message, args);
	}

	// Starting and stopping

	/** Why PokeMine cannot start right now, or null when it can. */
	public Component whyNot() {
		if (mc.player == null || mc.gameMode == null) return Component.translatable("pokemine.cannot.world");
		if (mc.gameMode.getPlayerMode() != GameType.SURVIVAL) return Component.translatable("pokemine.cannot.survival");
		if (mc.player.isUnderWater() || terrain.water(mc.player.blockPosition()) && !mc.player.onGround()) return Component.translatable("pokemine.cannot.water");
		Config config = PokeMine.config();
		if (config.mode == Config.Mode.ORES && config.ores.isEmpty()) return Component.translatable("pokemine.cannot.ores");
		if (config.mode == Config.Mode.BLOCKS) {
			BuildBlock block = BuildBlock.byId(config.block);
			if (!block.enabled()) return Component.translatable("pokemine.cannot.block", block.name());
			if (block.silk() == BuildBlock.Silk.NEEDED && !tools.hasSilkTouch()) return Component.translatable("pokemine.cannot.silk", block.name());
		}
		return null;
	}

	/** Starts from scratch where the player stands. The caller has made sure that PokeMine may be used here. */
	public void start() {
		if (whyNot() != null) return;
		stopTasks();
		Config config = PokeMine.config();
		session = new Session();
		chores = new Chores(this);
		building = config.mode == Config.Mode.BLOCKS ? BuildBlock.byId(config.block) : null;
		startCount = building == null ? 0 : inv.count(building.id());
		startLevel = mc.level;
		lastPosition = null;
		loot.clear();
		stations.clear();
		skipped.clear();
		terrain.forget();
		combat.reset();
		ticks = lastAnswer = warnedTool = minedAt = movedAt = minedBefore = hangs = 0;
		stoodAt = null;
		leaveTicks = -1;
		updateWanted();
		stack.push(building != null && building.where() == BuildBlock.Where.SURFACE ? new SurfaceTask(this) : new TunnelTask(this, levelToDigOn()));
		work();
		say(Component.translatable("pokemine.chat.started"));
	}

	private void work() {
		state = State.WORKING;
		retreat = null;
		suspended = false;
		lastNanos = System.nanoTime();
		oldPauseOnLostFocus = mc.options.pauseOnLostFocus;
		if (PokeMine.config().runInBackground) mc.options.pauseOnLostFocus = false;
	}

	/** Stops moving but remembers where it was. */
	public void pause(Component why) {
		if (state != State.WORKING) return;
		state = State.PAUSED;
		letGo();
		if (why != null) say(why);
	}

	public void resume() {
		if (state != State.PAUSED || mc.player == null) return;
		if (mc.level != startLevel) {
			finish(Ending.LOST, "moved");
			return;
		}
		lastPosition = null;
		work();
	}

	/** Turns PokeMine off without logging off. */
	public void stop() {
		leaveTicks = -1;
		if (state != State.OFF) finish(Ending.USER, "user");
	}

	/** Lets go of all keys, as soon as that is safe, and gives the player back their settings. */
	private void letGo() {
		holdStill();
		mc.options.pauseOnLostFocus = oldPauseOnLostFocus;
		if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
	}

	/**
	 * Lets go of all keys. A player who is sneaking at the edge of a block, for example to build a bridge, would slip
	 * off without the sneak key. They go back to the middle of the block first.
	 */
	private void holdStill() {
		if (retreat == null) {
			retreat = mc.player == null ? null : ledge(mc.player);
			retreatTicks = 40;
		}
		if (retreat == null) controls.releaseAll();
		else stepBack(mc.player);
	}

	private void stepBack(LocalPlayer player) {
		controls.reset();
		if (retreatTicks-- <= 0 || controls.center(player, retreat, 0.25)) {
			retreat = null;
			controls.releaseAll();
			return;
		}
		controls.sneak = true;
		controls.apply();
	}

	/** The block that holds the player when there is a deep drop or lava below the middle of the player, or null. */
	private BlockPos ledge(LocalPlayer player) {
		if (!player.onGround()) return null;
		BlockPos feet = feet();
		for (int down = 1; down <= 4; down++) {
			BlockPos below = feet.below(down);
			if (terrain.floor(below) || terrain.water(below)) return null;
			if (terrain.lava(below)) break;
		}
		BlockPos best = null;
		for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 0, 1))) {
			if (terrain.floor(pos.below()) && (best == null || pos.distToCenterSqr(player.position()) < best.distToCenterSqr(player.position()))) best = pos.immutable();
		}
		return best;
	}

	private void stopTasks() {
		while (!stack.isEmpty()) stack.pop().end();
	}

	/**
	 * Turns PokeMine off, and leaves the world if the settings say so.
	 *
	 * @param why the end of a "pokemine.end" translation key
	 */
	public void finish(Ending ending, String why) {
		if (state == State.OFF) return;
		if (state == State.WORKING) letGo();
		state = State.OFF;
		stopTasks();
		Config config = PokeMine.config();
		session.collected = collectedNow();
		session.reason = Component.translatable("pokemine.end." + why);
		if (mc.player == null) return;
		boolean leave = switch (ending) {
			case USER -> false;
			case TIME -> config.logOffAfterTime;
			case DANGER -> true;
			default -> config.logOffWhenDone;
		};
		say(Component.translatable("pokemine.chat.stopped", session.reason));
		if (config.sounds) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 0.6f);
		if (leave) {
			leaveReason = session.reason;
			leaveTicks = ending == Ending.DANGER ? 0 : LEAVE_DELAY;
		}
	}

	public void say(Component message) {
		if (mc.player != null) Compat.chat(mc.player, Component.translatable("pokemine.chat.prefix", message));
	}

	// Every tick

	/** Called at the end of every client tick. */
	public void tick() {
		if (mc.player == null || mc.level == null) {
			if (state != State.OFF) {
				if (state == State.WORKING) letGo();
				state = State.OFF;
				stopTasks();
				session.reason = Component.translatable("pokemine.end.left");
			}
			if (retreat != null) controls.releaseAll();
			retreat = null;
			leaveTicks = -1;
			return;
		}
		if (leaveTicks >= 0 && leaveTicks-- == 0) {
			Compat.leaveWorld(Component.translatable("pokemine.chat.left", leaveReason), new SummaryScreen(session));
			return;
		}
		if (state != State.WORKING) {
			if (retreat != null) stepBack(mc.player);
			return;
		}

		LocalPlayer player = mc.player;
		long now = System.nanoTime();
		suspended = isInTheWay(Compat.screen());
		boolean paused = mc.isPaused();
		if (!paused) {
			session.time(Math.min(now - lastNanos, 1_000_000_000L));
			ticks++;
		}
		lastNanos = now;
		if (suspended || paused) {
			holdStill();
			// The game goes on behind the screen, and so do its dangers and the time limit.
			if (!paused) watch(player);
			return;
		}
		if (PokeMine.config().pauseOnInput && Compat.screen() == null && controls.playerTookOver()) {
			pause(Component.translatable("pokemine.chat.takeover"));
			return;
		}
		retreat = null;
		controls.reset();
		if (watch(player) && surroundingsLoaded()) act(player);
		if (state != State.WORKING) return;
		// Fighting or eating may come up in the middle of a bridge.
		if (!controls.sneak && ledge(player) != null) controls.sneak = true;
		// Magma does not burn those who sneak, but tables and furnaces do not open for them.
		if (terrain.hot(feet().below()) && !isDoing(StationTask.class)) controls.sneak = true;
		controls.apply();
	}

	/** Whether a screen is open that PokeMine did not open itself. Chat is fine. */
	private boolean isInTheWay(Screen screen) {
		if (menuTicks > 0) menuTicks--;
		if (screen == null || screen instanceof ChatScreen) return false;
		if (screen instanceof AbstractContainerScreen<?> && menuTicks > 0) {
			menuTicks = 40;
			return false;
		}
		return true;
	}

	/** Tells the bot that a task is about to open a menu. */
	public void expectMenu() {
		menuTicks = 40;
	}

	/** Right after joining or teleporting, the world around the player may still be on its way. */
	private boolean surroundingsLoaded() {
		BlockPos feet = feet();
		for (Direction d : Direction.Plane.HORIZONTAL) if (!terrain.loaded(feet.relative(d, 12))) return false;
		return true;
	}

	/** Checks everything that can end the session. Returns whether to go on. */
	private boolean watch(LocalPlayer player) {
		Config config = PokeMine.config();
		if (player.isDeadOrDying()) {
			finish(Ending.LOST, "died");
			return false;
		}
		if (mc.level != startLevel || lastPosition != null && lastPosition.distanceToSqr(player.position()) > 24 * 24) {
			finish(Ending.LOST, "moved");
			return false;
		}
		lastPosition = player.position();
		if (player.getHealth() < lastHealth) {
			var source = player.getLastDamageSource();
			debug("Health {} at {}, water {}, hurt by {} {}", player.getHealth(), player.position(), player.isInWater(), source == null ? "?" : source.getMsgId(),
				source == null || source.getEntity() == null ? "" : Compat.id(source.getEntity()));
		}
		lastHealth = player.getHealth();
		if (config.leaveAtHealth > 0 && (player.getHealth() <= config.leaveAtHealth || player.isInLava())) {
			finish(Ending.DANGER, player.isInLava() ? "lava" : "health");
			return false;
		}
		if (config.timeLimit > 0 && secondsLeft() == 0) {
			finish(Ending.TIME, "time");
			return false;
		}
		if (config.sounds && ticks % 20 == 0 && secondsLeft() == 60) Compat.actionBar(player, Component.translatable("pokemine.chat.minute"));
		if (ticks % 20 == 0) {
			updateWanted();
			if (combat.nightmare(player) != null) {
				finish(config.leaveAtHealth > 0 ? Ending.DANGER : Ending.STUCK, "nightmare");
				return false;
			}
			if (config.stopNearPlayers) {
				for (Player other : mc.level.players()) {
					if (other != player && !other.isSpectator() && other.distanceToSqr(player) < 32 * 32) {
						finish(Ending.STUCK, "player");
						return false;
					}
				}
			}
			if (config.avoidDeepDark && ticks % 40 == 0 && deepDark(player.blockPosition())) {
				finish(Ending.STUCK, "deep_dark");
				return false;
			}
		}
		return true;
	}

	private boolean deepDark(BlockPos around) {
		for (BlockPos pos : BlockPos.betweenClosed(around.offset(-9, -5, -9), around.offset(9, 5, 9))) {
			if (Compat.id(terrain.state(pos).getBlock()).equals("sculk_shrieker")) return true;
		}
		return false;
	}

	private void act(LocalPlayer player) {
		Config config = PokeMine.config();
		if (player.isInLava()) controls.jump = true;
		if (player.isUnderWater() && player.getAirSupply() < 180 && !isDoing(BreatheTask.class)) interrupt(new BreatheTask(this));
		// Buried in sand or gravel: dig out first.
		BlockPos head = BlockPos.containing(player.getEyePosition());
		if (terrain.falls(head) && !(stack.peek() instanceof DigTask)) interrupt(new DigTask(this, head, false));

		fighting = config.fight && combat.tick(player);
		if (fighting) return;
		if (foodPause > 0) foodPause--;
		if (config.eat && foodPause == 0 && !(stack.peek() instanceof EatTask) && player.containerMenu == player.inventoryMenu) {
			int food = player.getFoodData().getFoodLevel();
			if ((food <= config.eatAt || food < 18 && player.getHealth() < 14) && EatTask.food(this) >= 0) {
				foodPause = 100;
				interrupt(new EatTask(this));
			}
		}
		if (hangs(player)) return;
		runTasks();
	}

	/**
	 * Drops what it is doing when nothing at all happened for a minute, or no block was mined for five. That should
	 * never be needed, but nobody may be watching. The third time in a row it turns itself off.
	 */
	private boolean hangs(LocalPlayer player) {
		boolean smelting = isDoing(SmeltTask.class), mined = session.blocksMined != minedBefore;
		if (mined || smelting) minedAt = ticks;
		if (mined || smelting || stoodAt == null || player.position().distanceToSqr(stoodAt) > 4) {
			movedAt = ticks;
			stoodAt = player.position();
		}
		if (mined) hangs = 0;
		minedBefore = session.blocksMined;
		if (ticks - movedAt < 1200 && ticks - minedAt < 6000) return false;
		debug("Nothing happens any more while doing {}", stack.stream().map(task -> task.getClass().getSimpleName()).toList());
		movedAt = minedAt = ticks;
		if (++hangs >= 3) {
			finish(Ending.STUCK, "stuck");
			return true;
		}
		while (stack.size() > 1) stack.pop().end();
		stack.peek().childResult = Task.Result.FAIL;
		return false;
	}

	/** How many ticks the server takes to answer, at most two seconds. */
	public int lag() {
		var info = mc.player == null || mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return Math.min(40, Math.max(lastAnswer, info == null ? 0 : info.getLatency() / 50));
	}

	/** Remembers how long an answer took. The list of players only knows an average over minutes. */
	public void answered(int ticks) {
		lastAnswer = ticks;
	}

	private void runTasks() {
		// A finished task hands over in the same tick, so that short tasks do not cost time.
		for (int i = 0; i < 6 && !stack.isEmpty() && state == State.WORKING; i++) {
			Task task = stack.peek();
			Task.Result result = task.tick();
			if (state != State.WORKING) return;
			if (result == Task.Result.RUNNING) {
				if (stack.peek() == task) return;
				continue;
			}
			stack.remove(task);
			task.end();
			if (stack.isEmpty()) {
				finish(Ending.STUCK, "stuck");
				return;
			}
			if (!task.interrupts) stack.peek().childResult = result;
		}
	}

	public boolean isDoing(Class<? extends Task> kind) {
		return stack.stream().anyMatch(kind::isInstance);
	}

	void push(Task task) {
		if (stack.size() < 3) debug("{} {}: {}", ticks, "  ".repeat(stack.size()), task.getClass().getSimpleName());
		stack.push(task);
	}

	/** Runs a task before the current one, which must not mistake it for one of its own. */
	private void interrupt(Task task) {
		task.interrupts = true;
		stack.push(task);
	}

	// What tasks ask for

	/** The block the player's feet are in. On soul sand and paths that is the block above them. */
	public BlockPos feet() {
		return BlockPos.containing(mc.player.getX(), mc.player.getY() + 0.13, mc.player.getZ());
	}

	/** The building block to collect, or null when mining ores. */
	public BuildBlock building() {
		return building;
	}

	public Set<Block> wantedBlocks() {
		return wanted;
	}

	public boolean isWanted(Block block) {
		return wanted.contains(block);
	}

	private void updateWanted() {
		wanted.clear();
		Config config = PokeMine.config();
		boolean ores = building == null || config.oresWhileCollecting;
		if (ores) for (String id : config.ores) want(Ore.byId(id).blocks());
		if (needsCoal()) want(Ore.byId("coal").blocks());
		if (building != null && !needsFuel()) want(building.sources());
	}

	private void want(List<String> blocks) {
		for (String id : blocks) {
			Block block = Compat.block(id);
			if (block != null) wanted.add(block);
		}
	}

	private boolean needsCoal() {
		Config config = PokeMine.config();
		int coal = inv.count(Inv::isCoal);
		if (building != null && config.smelt && building.needsFurnace(tools.hasSilkTouch()) && coal < Math.max(8, config.blockAmount / 8 + 2)) return true;
		return config.torches && config.craftTorches && coal < 8;
	}

	/** Whether there is enough to smelt, but no fuel. Then PokeMine goes looking for coal. */
	public boolean needsFuel() {
		if (building == null || !PokeMine.config().smelt || !enoughRaw() || inv.count(Inv::isCoal) > 0) return false;
		return building.steps().stream().anyMatch(step -> step.smelt() && inv.count(step.in()) > 0) && collectedNow() < PokeMine.config().blockAmount;
	}

	/** Finished building blocks collected so far. */
	private int collectedNow() {
		return building == null ? 0 : Math.max(0, inv.count(building.id()) - startCount) + session.storedCount(building.id());
	}

	/** How many finished blocks the collected material makes, including the finished ones. */
	private int collectedWorth() {
		double worth = collectedNow();
		for (String item : building.chain()) if (!item.equals(building.id())) worth += inv.count(item) * building.worth(item);
		// The furnaces take their share of the cobblestone first.
		if (building.chain().contains("cobblestone") && PokeMine.config().smelt && building.needsFurnace(tools.hasSilkTouch())) {
			int furnaces = Math.min(PokeMine.config().furnaces, (PokeMine.config().blockAmount + 31) / 32) - inv.count("furnace");
			if (inv.count("furnace") == 0 && worth < PokeMine.config().blockAmount + furnaces * 8) worth = Math.max(collectedNow(), worth - furnaces * 8);
		}
		return (int) (worth + 1e-6);
	}

	/** How many finished blocks are still missing, not counting what only has to be smelted or crafted. */
	public int missing() {
		int amount = PokeMine.config().blockAmount;
		return building == null || amount == 0 ? Integer.MAX_VALUE : Math.max(0, amount - collectedWorth());
	}

	/** Whether nothing more has to be mined for the building block. */
	public boolean enoughRaw() {
		int amount = PokeMine.config().blockAmount;
		return building != null && amount > 0 && collectedWorth() >= amount;
	}

	public boolean goalReached() {
		Config config = PokeMine.config();
		if (building == null) return config.oreGoal > 0 && session.oreCount() >= config.oreGoal;
		session.collected = collectedNow();
		if (config.blockAmount == 0) return false;
		return session.collected >= config.blockAmount || !config.smelt && enoughRaw() && building.steps().stream().anyMatch(BuildBlock.Step::smelt);
	}

	/** What Silk Touch does for this block. */
	public BuildBlock.Silk silkFor(BlockState state) {
		if (building != null && building.sources().contains(Compat.id(state.getBlock()))) return building.silk();
		return BuildBlock.Silk.NEUTRAL;
	}

	/** Whether an item is something PokeMine was sent out for. */
	public boolean isLoot(String item) {
		if (building != null && building.chain().contains(item)) return true;
		Config config = PokeMine.config();
		if (Inv.isCoal(item)) return config.ores.contains("coal") || needsCoal();
		if (building != null && !config.oresWhileCollecting) return false;
		for (String id : config.ores) if (Ore.byId(id).drops().contains(item)) return true;
		return false;
	}

	/** Whether any of the chosen ores needs an iron pickaxe. */
	public boolean wantsIronPickaxe() {
		if (building != null) return PokeMine.config().oresWhileCollecting && wantsIronOres();
		return wantsIronOres();
	}

	private static boolean wantsIronOres() {
		Set<String> ores = PokeMine.config().ores;
		return ores.contains("diamond") || ores.contains("gold") || ores.contains("redstone") || ores.contains("emerald");
	}

	/** Called for every block that PokeMine has broken. */
	public void onMined(BlockPos pos, Block block) {
		session.blocksMined++;
		String id = Compat.id(block);
		Ore ore = Ore.ofBlock(id);
		if (ore != null) session.ore(ore.id());
		if (isWanted(block) && loot.size() < 64) loot.add(pos);
	}

	/** Places where something wanted was mined and may still lie. */
	public List<BlockPos> loot() {
		return loot;
	}

	public List<BlockPos> takeLoot() {
		List<BlockPos> spots = List.copyOf(loot);
		loot.clear();
		return spots;
	}

	/** Crafting tables, furnaces and chests that PokeMine has put down. */
	public List<BlockPos> stations() {
		return stations;
	}

	public void addStation(BlockPos pos) {
		stations.add(pos);
	}

	/** Leaves a block alone for the rest of the session. */
	public void skip(BlockPos pos) {
		debug("Skipping {} at {}", Compat.id(terrain.state(pos).getBlock()), pos);
		skipped.add(pos.asLong());
	}

	public boolean isSkipped(BlockPos pos) {
		return skipped.contains(pos.asLong());
	}

	public void skipForLava(BlockPos pos) {
		skip(pos);
		session.lava(pos);
	}

	/** Tells the player, at most once a minute, that an ore needs a better pickaxe than there is. */
	public void needsBetterTool(BlockState state) {
		if (warnedTool > 0 && ticks - warnedTool < 1200) return;
		warnedTool = ticks;
		say(Component.translatable("pokemine.chat.better_tool", state.getBlock().getName()));
	}

	/** A slot with nothing in it that could wear out, for things that need no tool. */
	public int emptyHandSlot() {
		for (int i = 0; i < 9; i++) if (inv.get(i).getMaxDamage() == 0) return i;
		return Compat.selectedSlot(mc.player);
	}

	/** The feet level for the tunnel, or null to stay on this one. */
	private Integer levelToDigOn() {
		Config config = PokeMine.config();
		int feet = feet().getY(), lowest = Compat.minY(mc.level) + 6;
		boolean overworld = mc.level.dimension() == Level.OVERWORLD, outside = outside();
		if (overworld && building != null && building.id().contains("deepslate") && feet > -8) return -20;
		Integer level = null;
		if (config.level == Config.Level.CUSTOM) level = config.customY;
		if (config.level == Config.Level.BEST) {
			if (mc.level.dimension() == Level.NETHER) level = config.ores.contains("ancient_debris") && canMine("ancient_debris") ? 14 : null;
			else if (overworld && building == null) level = bestLevel(config);
			else if (overworld && building.sources().contains("tuff") && feet > -8) level = -20;
			// Some ores are most common in high mountains. Below lower ground, the best place is not far under the surface.
			if (overworld && level != null) level = Math.min(level, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet().getX(), feet().getZ()) - 14);
		}
		// On the surface a tunnel would only lead through the open.
		if (level == null && outside) level = feet - 14;
		if (level == null) return null;
		level = Math.max(lowest, level);
		return level == feet || level > feet && outside && config.level != Config.Level.CUSTOM ? null : level;
	}

	/** Whether the sky is not far away. */
	public boolean outside() {
		return mc.level.dimension() == Level.OVERWORLD && mc.level.getBrightness(LightLayer.SKY, feet()) > 7;
	}

	private boolean canMine(String block) {
		return tools.best(Compat.block(block).defaultBlockState(), BuildBlock.Silk.NEUTRAL) >= 0;
	}

	private static Integer bestLevel(Config config) {
		for (Ore ore : Ore.ALL) {
			// Emeralds are only found inside mountains, so they do not decide unless they are all that is wanted.
			if (!config.ores.contains(ore.id()) || ore.bestY() == null || ore.id().equals("emerald") && config.ores.size() > 1) continue;
			return ore.bestY();
		}
		return null;
	}
}
