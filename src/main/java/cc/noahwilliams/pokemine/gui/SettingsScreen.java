package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.Config;
import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Inv;
import cc.noahwilliams.pokemine.bot.Session;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Gfx;
import cc.noahwilliams.pokemine.compat.PokeScreen;
import cc.noahwilliams.pokemine.data.BuildBlock;
import cc.noahwilliams.pokemine.data.Ore;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Everything about PokeMine in one screen: start, pause and stop, and all settings on seven pages. */
public final class SettingsScreen extends PokeScreen {
	private enum Page { HOME, ORES, BLOCKS, TUNNEL, TOOLS, SAFETY, TIMER }

	private record Icon(String item, int x, int y, BooleanSupplier selected) {}

	private static final int ROW = 24, TOP = 50;
	/** The page that was open last. */
	private static Page page = Page.HOME;

	private final Screen parent;
	private final Config config = PokeMine.config();
	private final Bot bot = PokeMine.bot();
	private final List<Icon> icons = new ArrayList<>();
	private int left, column, cell;

	public SettingsScreen(Screen parent) {
		super(Component.translatable("pokemine.title"));
		this.parent = parent;
	}

	// Building the pages

	@Override
	protected void init() {
		int content = Math.min(width - 16, 408);
		left = (width - content) / 2;
		column = (content - 8) / 2;
		cell = 0;
		icons.clear();

		Page[] pages = Page.values();
		for (int i = 0; i < pages.length; i++) {
			Page target = pages[i];
			int x = left + content * i / pages.length;
			Button tab = add(Compat.button(Component.translatable("pokemine.page." + name(target)), x, 22, left + content * (i + 1) / pages.length - x - 2, 20, null, () -> {
				page = target;
				rebuildWidgets();
			}));
			tab.active = target != page;
		}
		int bottom = height - 24;
		if (page == Page.ORES) {
			add(Compat.button(Component.translatable("pokemine.ores.all"), left, bottom, 80, 20, null, () -> {
				Ore.ALL.forEach(ore -> config.ores.add(ore.id()));
				rebuildWidgets();
			}));
			add(Compat.button(Component.translatable("pokemine.ores.none"), left + 84, bottom, 80, 20, null, () -> {
				config.ores.clear();
				rebuildWidgets();
			}));
			add(Compat.button(Component.translatable("gui.done"), left + 168, bottom, content - 168, 20, null, this::onClose));
		} else {
			add(Compat.button(Component.translatable("gui.done"), width / 2 - 100, bottom, 200, 20, null, this::onClose));
		}
		switch (page) {
			case HOME -> home();
			case ORES -> ores();
			case BLOCKS -> blocks(content);
			case TUNNEL -> tunnel();
			case TOOLS -> tools();
			case SAFETY -> safety();
			case TIMER -> timer();
		}
	}

	private Button add(Button button) {
		return addRenderableWidget(button);
	}

	private static String name(Enum<?> value) {
		return value.name().toLowerCase(java.util.Locale.ROOT);
	}

	private int nextX() {
		return left + (cell % 2) * (column + 8);
	}

	private int nextY() {
		return TOP + cell / 2 * ROW;
	}

	/** A button that switches a setting on and off. */
	private void toggle(String key, boolean value, Consumer<Boolean> set) {
		toggle(Component.translatable("pokemine.option." + key), Component.translatable("pokemine.option." + key + ".tip"), value, set);
	}

	private Button toggle(Component name, Component tip, boolean value, Consumer<Boolean> set) {
		boolean[] on = {value};
		Button[] button = new Button[1];
		button[0] = add(Compat.button(state(name, value), nextX(), nextY(), column, 20, tip, () -> {
			on[0] = !on[0];
			set.accept(on[0]);
			button[0].setMessage(state(name, on[0]));
		}));
		cell++;
		return button[0];
	}

	private static Component state(Component name, boolean on) {
		return Component.translatable(on ? "pokemine.on" : "pokemine.off", name);
	}

	/** A slider. Zero is shown with its own text if there is one, such as "no limit". */
	private void number(String key, int min, int max, int step, int value, IntConsumer set) {
		String name = "pokemine.option." + key;
		IntFunction<Component> label = n -> n == 0 && min == 0 ? Component.translatable(name + ".zero") : Component.translatable(name, n);
		addRenderableWidget(new IntSlider(nextX(), nextY(), column, min, max, step, value, Component.translatable(name + ".tip"), label, set));
		cell++;
	}

	private void home() {
		add(Compat.button(Component.translatable("pokemine.mode." + name(config.mode)), left, TOP, column, 20, Component.translatable("pokemine.mode.tip"), () -> {
			config.mode = config.mode == Config.Mode.ORES ? Config.Mode.BLOCKS : Config.Mode.ORES;
			rebuildWidgets();
		})).active = bot.state() == Bot.State.OFF;
		Bot.State state = bot.state();
		int y = TOP + ROW + 30;
		if (state == Bot.State.OFF) {
			Component problem = bot.whyNot();
			Button start = add(Compat.button(Component.translatable("pokemine.start"), left, y, column, 20, problem, () -> {
				config.save();
				PokeMine.requestStart();
			}));
			start.active = problem == null;
		} else {
			boolean paused = state == Bot.State.PAUSED;
			add(Compat.button(Component.translatable("pokemine.continue"), left, y, column, 20, null, () -> {
				config.save();
				Compat.setScreen(null);
				if (paused) bot.resume();
			}));
			add(Compat.button(Component.translatable("pokemine.pause"), left, y + ROW, column / 2 - 2, 20, null, () -> {
				bot.pause(null);
				rebuildWidgets();
			})).active = !paused;
			add(Compat.button(Component.translatable("pokemine.stop"), left + column / 2 + 2, y + ROW, column - column / 2 - 2, 20, null, () -> {
				bot.stop();
				rebuildWidgets();
			}));
		}
	}

	private void ores() {
		for (Ore ore : Ore.ALL) {
			icons.add(new Icon(ore.icon(), nextX() + 3, nextY() + 2, null));
			toggle(ore.name(), null, config.ores.contains(ore.id()), on -> {
				if (on) config.ores.add(ore.id());
				else config.ores.remove(ore.id());
			});
		}
		number("ore_goal", 0, 1024, 16, config.oreGoal, n -> config.oreGoal = n);
	}

	private void blocks(int content) {
		int perRow = content / 22, i = 0;
		for (BuildBlock block : BuildBlock.all()) {
			if (!block.enabled()) continue;
			int x = left + i % perRow * 22 + (content - perRow * 22) / 2, y = TOP + i / perRow * 22;
			icons.add(new Icon(block.id(), x + 2, y + 2, () -> config.block.equals(block.id())));
			add(Compat.button(Component.empty(), x, y, 20, 20, block.name(), () -> {
				config.block = block.id();
				if (bot.state() == Bot.State.OFF) config.mode = Config.Mode.BLOCKS;
			}));
			i++;
		}
		int y = height - 50;
		addRenderableWidget(new IntSlider(left, y, column, 0, 1728, 64, config.blockAmount, Component.translatable("pokemine.option.block_amount.tip"),
			n -> n == 0 ? Component.translatable("pokemine.option.block_amount.zero") : Component.translatable("pokemine.option.block_amount", n), n -> config.blockAmount = n));
		// The other column of the same row.
		cell = 1;
		Button ores = toggle(Component.translatable("pokemine.option.ores_too"), Component.translatable("pokemine.option.ores_too.tip"), config.oresWhileCollecting, on -> config.oresWhileCollecting = on);
		ores.setY(y);
	}

	private void tunnel() {
		add(Compat.button(Component.translatable("pokemine.level." + name(config.level)), nextX(), nextY(), column, 20, Component.translatable("pokemine.level.tip"), () -> {
			config.level = Config.Level.values()[(config.level.ordinal() + 1) % Config.Level.values().length];
			rebuildWidgets();
		}));
		cell++;
		if (config.level == Config.Level.CUSTOM) number("custom_y", -58, 256, 1, config.customY, n -> config.customY = n);
		number("hole_spacing", 2, 8, 1, config.holeSpacing, n -> config.holeSpacing = n);
		number("hole_depth", 1, 5, 1, config.holeDepth, n -> config.holeDepth = n);
		number("tunnel_length", 0, 512, 16, config.tunnelLength, n -> config.tunnelLength = n);
		number("detour", 4, 24, 1, config.detour, n -> config.detour = n);
		toggle("torches", config.torches, on -> config.torches = on);
		number("torch_light", 0, 7, 1, config.torchLight, n -> config.torchLight = n);
		toggle("bridge", config.bridge, on -> config.bridge = on);
	}

	private void tools() {
		toggle("craft_tools", config.craftTools, on -> config.craftTools = on);
		number("tool_reserve", 1, 100, 1, config.toolReserve, n -> config.toolReserve = n);
		toggle("save_pickaxes", config.savePickaxes, on -> config.savePickaxes = on);
		toggle("diamond_tools", config.diamondTools, on -> config.diamondTools = on);
		toggle("fortune", config.preferFortune, on -> config.preferFortune = on);
		toggle("smelt", config.smelt, on -> config.smelt = on);
		number("furnaces", 1, 4, 1, config.furnaces, n -> config.furnaces = n);
		toggle("craft_torches", config.craftTorches, on -> config.craftTorches = on);
		toggle("junk", config.dropJunk, on -> config.dropJunk = on);
		toggle("chests", config.useChests, on -> config.useChests = on);
	}

	private void safety() {
		toggle("fight", config.fight, on -> config.fight = on);
		number("leave_health", 0, 16, 1, config.leaveAtHealth, n -> config.leaveAtHealth = n);
		toggle("eat", config.eat, on -> config.eat = on);
		number("eat_at", 6, 19, 1, config.eatAt, n -> config.eatAt = n);
		toggle("deep_dark", config.avoidDeepDark, on -> config.avoidDeepDark = on);
		toggle("players", config.stopNearPlayers, on -> config.stopNearPlayers = on);
		toggle("takeover", config.pauseOnInput, on -> config.pauseOnInput = on);
		toggle("background", config.runInBackground, on -> config.runInBackground = on);
	}

	private void timer() {
		number("time_limit", 0, 480, 5, config.timeLimit, n -> config.timeLimit = n);
		toggle("log_off_time", config.logOffAfterTime, on -> config.logOffAfterTime = on);
		toggle("log_off_done", config.logOffWhenDone, on -> config.logOffWhenDone = on);
		toggle("hud", config.hud, on -> config.hud = on);
		toggle("sounds", config.sounds, on -> config.sounds = on);
	}

	// Drawing

	@Override
	protected void drawFront(Gfx g) {
		g.centered(title, width / 2, 8, 0xFFFFFFFF);
		for (Icon icon : icons) {
			var item = Compat.item(icon.item);
			if (item != null) g.item(new ItemStack(item), icon.x, icon.y);
			if (icon.selected != null && icon.selected.getAsBoolean()) g.frame(icon.x - 3, icon.y - 3, icon.x + 19, icon.y + 19, 0xFFFFC850);
		}
		if (page == Page.HOME) drawHome(g);
		if (page == Page.BLOCKS) {
			BuildBlock block = BuildBlock.byId(config.block);
			g.wrapped(how(block), left, height - 50 - 26, 2 * column + 8, 0xFFC8D0D8);
		}
	}

	/** How a building block is made, in a sentence. */
	private Component how(BuildBlock block) {
		Component name = block.name();
		if (block.silk() == BuildBlock.Silk.NEEDED) return Component.translatable("pokemine.how.silk_only", name);
		if (block.steps().isEmpty()) return Component.translatable(block.silk() == BuildBlock.Silk.HURTS ? "pokemine.how.no_silk" : "pokemine.how.mined", name);
		boolean smelt = block.steps().stream().anyMatch(BuildBlock.Step::smelt), craft = block.steps().stream().anyMatch(s -> !s.smelt());
		Component raw = new ItemStack(Compat.item(block.raw())).getHoverName();
		Component made = Component.translatable("pokemine.how." + (smelt && craft ? "smelt_craft" : smelt ? "smelt" : "craft"), name, raw);
		return block.silk() == BuildBlock.Silk.HELPS ? Component.translatable("pokemine.how.silk_helps", made) : made;
	}

	private void drawHome(Gfx g) {
		// What is being collected, below the mode button.
		if (config.mode == Config.Mode.BLOCKS) {
			g.item(new ItemStack(Compat.item(config.block)), left + 2, TOP + ROW + 4);
			Component name = BuildBlock.byId(config.block).name();
			g.text(config.blockAmount == 0 ? name : Component.translatable("pokemine.home.amount", config.blockAmount, name), left + 24, TOP + ROW + 8, 0xFFFFFFFF);
		} else {
			int x = left;
			for (Ore ore : Ore.ALL) {
				if (!config.ores.contains(ore.id())) continue;
				g.item(new ItemStack(Compat.item(ore.icon())), x, TOP + ROW + 4);
				x += Math.min(18, (column - 16) / 10);
			}
			if (x == left) g.text(Component.translatable("pokemine.home.no_ores"), left, TOP + ROW + 8, 0xFFFF7060);
		}

		int x = left + column + 8, right = x + column, y = TOP;
		g.fill(x, y, right, y + 126, 0xB0101418);
		g.fill(x, y, x + 2, y + 126, bot.state() == Bot.State.OFF ? 0xFF66707A : bot.state() == Bot.State.PAUSED ? 0xFFE0A030 : 0xFF4FD1C5);
		if (minecraftPlayerMissing()) {
			g.wrapped(Component.translatable("pokemine.cannot.world"), x + 8, y + 7, column - 14, 0xFFC8D0D8);
			return;
		}
		if (bot.state() != Bot.State.OFF) {
			Session session = bot.session();
			y = g.wrapped(bot.status(), x + 8, y + 7, column - 14, 0xFFFFFFFF);
			Component time = bot.secondsLeft() < 0 ? Component.literal(Session.clock(session.seconds()))
				: Component.translatable("pokemine.hud.time", Session.clock(session.seconds()), Session.clock(bot.secondsLeft()));
			g.text(time, x + 8, y + 2, 0xFFC8D0D8);
			y += 16;
		} else {
			g.text(Component.translatable("pokemine.home.ready"), x + 8, y + 7, 0xFFFFFFFF);
			y += 22;
		}
		int uses = bot.tools.pickaxeUses(false, false), handles = bot.supplies.spareHandles();
		y = line(g, "iron_pickaxe", Component.translatable("pokemine.home.pickaxe", uses), uses > 0 || handles > 0, x, y);
		y = line(g, "stick", Component.translatable("pokemine.home.wood", handles), handles > 0 || !config.craftTools, x, y);
		int food = bot.inv.count(id -> Compat.item(id) != null && Compat.nutrition(new ItemStack(Compat.item(id))) > 0);
		y = line(g, "bread", Component.translatable("pokemine.home.food", food), food > 0 || !config.eat, x, y);
		int torches = bot.inv.count("torch");
		y = line(g, "torch", Component.translatable("pokemine.home.torches", torches), torches > 0 || !config.torches, x, y);
		if (config.mode == Config.Mode.BLOCKS && config.smelt && BuildBlock.byId(config.block).needsFurnace(bot.tools.hasSilkTouch())) {
			int coal = bot.inv.count(Inv::isCoal);
			line(g, "coal", Component.translatable("pokemine.home.coal", coal, coal * 8), coal > 0, x, y);
		}
	}

	private boolean minecraftPlayerMissing() {
		return net.minecraft.client.Minecraft.getInstance().player == null;
	}

	private static int line(Gfx g, String item, Component text, boolean good, int x, int y) {
		g.item(new ItemStack(Compat.item(item)), x + 7, y - 1);
		g.text(text, x + 28, y + 4, good ? 0xFFB8E8C0 : 0xFFFFB060);
		return y + 18;
	}

	@Override
	public void onClose() {
		Compat.setScreen(parent);
	}

	@Override
	public void removed() {
		config.save();
	}
}
