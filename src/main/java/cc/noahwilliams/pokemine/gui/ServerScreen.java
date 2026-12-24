package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Gfx;
import cc.noahwilliams.pokemine.compat.PokeScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Asks whether the rules of a server allow automatic mining, on every visit or only once. Never shown in singleplayer. */
public final class ServerScreen extends PokeScreen {
	private final Screen parent;
	private final String server;
	private boolean remember;

	public ServerScreen(Screen parent, String server) {
		super(Component.translatable("pokemine.server.title"));
		this.parent = parent;
		this.server = server;
	}

	@Override
	protected void init() {
		int y = height / 2 + 52;
		addRenderableWidget(Compat.checkbox(Component.translatable("pokemine.server.remember"), width / 2, y - 32, remember,
			Component.translatable("pokemine.server.remember.tip"), ticked -> remember = ticked));
		addRenderableWidget(Compat.button(Component.translatable("pokemine.server.no"), width / 2 - 154, y, 150, 20, null, this::onClose));
		addRenderableWidget(Compat.button(Component.translatable("pokemine.server.yes"), width / 2 + 4, y, 150, 20, null, () -> {
			PokeMine.allow(server, remember);
			PokeMine.requestStart();
		}));
	}

	@Override
	protected void drawBehind(Gfx g) {
		g.fill(width / 2 - 160, height / 2 - 70, width / 2 + 160, height / 2 + 46, 0xD0101418);
		g.frame(width / 2 - 160, height / 2 - 70, width / 2 + 160, height / 2 + 46, 0xFFE0A030);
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
