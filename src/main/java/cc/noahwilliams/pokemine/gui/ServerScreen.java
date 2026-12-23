package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Gfx;
import cc.noahwilliams.pokemine.compat.PokeScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Asks once for every server whether its rules allow automatic mining. */
public final class ServerScreen extends PokeScreen {
	private final Screen parent;
	private final String server;

	public ServerScreen(Screen parent, String server) {
		super(Component.translatable("pokemine.server.title"));
		this.parent = parent;
		this.server = server;
	}

	@Override
	protected void init() {
		int y = height / 2 + 40;
		addRenderableWidget(Compat.button(Component.translatable("pokemine.server.no"), width / 2 - 154, y, 150, 20, null, this::onClose));
		addRenderableWidget(Compat.button(Component.translatable("pokemine.server.yes"), width / 2 + 4, y, 150, 20, null, () -> {
			PokeMine.config().allowedServers.add(server);
			PokeMine.config().save();
			PokeMine.requestStart();
		}));
	}

	@Override
	protected void drawBehind(Gfx g) {
		g.fill(width / 2 - 160, height / 2 - 70, width / 2 + 160, height / 2 + 32, 0xD0101418);
		g.frame(width / 2 - 160, height / 2 - 70, width / 2 + 160, height / 2 + 32, 0xFFE0A030);
	}

	@Override
	protected void drawFront(Gfx g) {
		g.centered(title, width / 2, height / 2 - 60, 0xFFFFC850);
		g.centered(Component.literal(server), width / 2, height / 2 - 44, 0xFFFFFFFF);
		g.wrapped(Component.translatable("pokemine.server.text"), width / 2 - 150, height / 2 - 28, 300, 0xFFC8D0D8);
	}

	@Override
	public void onClose() {
		Compat.setScreen(parent);
	}
}
