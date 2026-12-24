package cc.noahwilliams.pokemine;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Hooks;
import cc.noahwilliams.pokemine.gui.NoticeScreen;
import cc.noahwilliams.pokemine.gui.PauseButton;
import cc.noahwilliams.pokemine.gui.ServerScreen;
import cc.noahwilliams.pokemine.gui.SettingsScreen;
import cc.noahwilliams.pokemine.gui.StatusHud;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Starts PokeMine and decides whether it may run where the player is. */
public final class PokeMine implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("PokeMine");

	private static Config config;
	private static Bot bot;
	private static boolean noticeShown;
	/** The connection to the server where the player has allowed PokeMine for this visit only. */
	private static Connection allowedOn;
	private KeyMapping toggleKey, menuKey;

	public static Config config() {
		return config;
	}

	public static Bot bot() {
		return bot;
	}

	@Override
	public void onInitializeClient() {
		config = Config.load();
		bot = new Bot();
		toggleKey = Hooks.key("toggle", InputConstants.KEY_K);
		menuKey = Hooks.key("menu", InputConstants.KEY_J);
		Hooks.hud(StatusHud::draw);
		Hooks.pauseScreen(PauseButton::add);
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void tick(Minecraft mc) {
		if (!config.noticeAccepted && !noticeShown && Compat.screen() instanceof TitleScreen title) {
			noticeShown = true;
			Compat.setScreen(new NoticeScreen(title, null));
		}
		while (menuKey.consumeClick()) if (Compat.screen() == null) openMenu();
		while (toggleKey.consumeClick()) toggle();
		bot.tick();
	}

	/** Opens the settings, or the notice first if it has not been accepted yet. */
	public static void openMenu() {
		var parent = Compat.screen();
		var settings = new SettingsScreen(parent);
		Compat.setScreen(config.noticeAccepted ? settings : new NoticeScreen(parent, () -> Compat.setScreen(settings)));
	}

	/** Starts, pauses or goes on, or cancels logging off. */
	public static void toggle() {
		if (bot.leavingIn() >= 0) bot.stop();
		else if (bot.state() == Bot.State.WORKING) bot.pause(Component.translatable("pokemine.chat.paused"));
		else if (bot.state() == Bot.State.PAUSED) bot.resume();
		else requestStart();
	}

	/** The player has confirmed that a server allows PokeMine, for good or until they leave it. */
	public static void allow(String server, boolean remember) {
		allowedOn = connection();
		if (!remember) return;
		config.allowedServers.add(server);
		config.save();
	}

	private static Connection connection() {
		var listener = Minecraft.getInstance().getConnection();
		return listener == null ? null : listener.getConnection();
	}

	/**
	 * Starts mining, but only after the player has accepted the notice and, on a server, has confirmed that its
	 * rules allow it.
	 */
	public static void requestStart() {
		String server = Compat.server();
		if (!config.noticeAccepted) {
			Compat.setScreen(new NoticeScreen(Compat.screen(), PokeMine::requestStart));
		} else if (server != null && !config.allowedServers.contains(server) && (allowedOn == null || allowedOn != connection())) {
			Compat.setScreen(new ServerScreen(Compat.screen(), server));
		} else {
			Component problem = bot.whyNot();
			if (problem != null) {
				var player = Minecraft.getInstance().player;
				if (player != null) Compat.actionBar(player, problem);
				return;
			}
			Compat.setScreen(null);
			bot.start();
		}
	}
}
