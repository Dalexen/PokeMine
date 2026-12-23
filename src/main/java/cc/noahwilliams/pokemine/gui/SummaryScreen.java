package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Session;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Gfx;
import cc.noahwilliams.pokemine.compat.PokeScreen;
import cc.noahwilliams.pokemine.data.Ore;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Shown after PokeMine has logged off: why, and what it got done. */
public final class SummaryScreen extends PokeScreen {
	private final Session session;

	public SummaryScreen(Session session) {
		super(Component.translatable("pokemine.summary.title"));
		this.session = session;
	}

	@Override
	protected void init() {
		addRenderableWidget(Compat.button(Component.translatable("gui.toTitle"), width / 2 - 100, height - 30, 200, 20, null, this::onClose));
	}

	@Override
	protected void drawBehind(Gfx g) {
		g.fill(width / 2 - 160, 20, width / 2 + 160, height - 38, 0xD0101418);
		g.frame(width / 2 - 160, 20, width / 2 + 160, height - 38, 0xFF4FD1C5);
	}

	@Override
	protected void drawFront(Gfx g) {
		int x = width / 2 - 150, y = 30;
		g.centered(title, width / 2, y, 0xFFFFFFFF);
		if (session.reason() != null) y = g.wrapped(Component.translatable("pokemine.chat.stopped", session.reason()), x, y + 18, 300, 0xFFFFC850);
		y = g.wrapped(Component.translatable("pokemine.summary.totals", Session.clock(session.seconds()), session.blocksMined(), session.mobsFought()), x, y + 6, 300, 0xFFC8D0D8);
		int i = 0;
		y += 6;
		if (PokeMine.config().mode == cc.noahwilliams.pokemine.Config.Mode.BLOCKS && session.collected() > 0) {
			icon(g, PokeMine.config().block, session.collected(), x, y);
			i++;
		}
		for (var entry : session.ores().entrySet()) {
			icon(g, Ore.byId(entry.getKey()).icon(), entry.getValue(), x + i % 6 * 50, y + i / 6 * 20);
			i++;
		}
		y += (i + 5) / 6 * 20 + 4;
		if (!session.chests().isEmpty()) y = g.wrapped(Component.translatable("pokemine.summary.chests", places(session.chests())), x, y, 300, 0xFFC8D0D8) + 4;
		if (!session.leftForLava().isEmpty()) g.wrapped(Component.translatable("pokemine.summary.lava", places(session.leftForLava())), x, y, 300, 0xFFC8D0D8);
	}

	private static void icon(Gfx g, String item, int count, int x, int y) {
		var icon = Compat.item(item);
		if (icon != null) g.item(new ItemStack(icon), x, y);
		g.text(Component.literal(String.valueOf(count)), x + 19, y + 5, 0xFFFFFFFF);
	}

	private static String places(List<BlockPos> places) {
		String text = places.stream().limit(4).map(p -> p.getX() + " " + p.getY() + " " + p.getZ()).collect(Collectors.joining(", "));
		return places.size() > 4 ? text + ", …" : text;
	}

	@Override
	public void onClose() {
		Compat.setScreen(new TitleScreen());
	}
}
