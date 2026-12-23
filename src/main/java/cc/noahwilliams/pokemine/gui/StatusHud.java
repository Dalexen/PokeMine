package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Session;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Gfx;
import cc.noahwilliams.pokemine.data.Ore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Shows in a corner of the game what PokeMine is doing, how long it still runs and what it has found. */
public final class StatusHud {
	private static final int ACCENT = 0xFF4FD1C5;

	private StatusHud() {}

	public static void draw(Gfx g) {
		Bot bot = PokeMine.bot();
		var font = Minecraft.getInstance().font;
		if (bot.leavingIn() >= 0) {
			Component text = Component.translatable("pokemine.hud.leaving", bot.leavingIn());
			int half = font.width(text) / 2 + 8, y = g.height() / 4;
			g.fill(g.width() / 2 - half, y - 6, g.width() / 2 + half, y + 14, 0xC0101418);
			g.centered(text, g.width() / 2, y, 0xFFFFC850);
		}
		if (bot.state() == Bot.State.OFF || !PokeMine.config().hud) return;

		Session session = bot.session();
		Component status = bot.status();
		Component time = bot.secondsLeft() < 0 ? Component.literal(Session.clock(session.seconds()))
			: Component.translatable("pokemine.hud.time", Session.clock(session.seconds()), Session.clock(bot.secondsLeft()));
		int icons = session.ores().size() + (bot.building() == null ? 0 : 1);
		int width = Math.max(110, Math.max(font.width(status), font.width(time)) + 14);
		int rows = (icons + 2) / 3, height = 30 + rows * 18;
		int x = 6, y = 6;
		g.fill(x, y, x + width, y + height, 0xA0101418);
		g.fill(x, y, x + 2, y + height, bot.isWorking() ? ACCENT : 0xFFE0A030);
		g.text(status, x + 7, y + 5, 0xFFFFFFFF);
		g.text(time, x + 7, y + 17, 0xFFA8B4C0);
		int i = 0;
		if (bot.building() != null) {
			int amount = PokeMine.config().blockAmount;
			count(g, bot.building().id(), session.collected() + (amount > 0 ? "/" + amount : ""), x + 6, y + 29);
			// The number can be long, so it gets a row of its own.
			i = 3;
			if (session.ores().size() > 0) g.fill(x, y + height, x + width, y + 30 + 18 * ((session.ores().size() + 5) / 3), 0xA0101418);
		}
		for (var entry : session.ores().entrySet()) {
			count(g, Ore.byId(entry.getKey()).icon(), String.valueOf(entry.getValue()), x + 6 + i % 3 * 36, y + 29 + i / 3 * 18);
			i++;
		}
	}

	private static void count(Gfx g, String item, String count, int x, int y) {
		var icon = Compat.item(item);
		if (icon != null) g.item(new ItemStack(icon), x, y);
		g.text(Component.literal(count), x + 18, y + 5, 0xFFFFFFFF);
	}
}
