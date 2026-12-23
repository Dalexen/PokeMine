package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Gfx;
import cc.noahwilliams.pokemine.compat.PokeScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shown when PokeMine is installed. It does nothing until the player has agreed to this. */
public final class NoticeScreen extends PokeScreen {
	private final Screen parent;
	private final Runnable accepted;

	/** @param accepted what to do afterward, or null to go back to the parent */
	public NoticeScreen(Screen parent, Runnable accepted) {
		super(Component.translatable("pokemine.notice.title"));
		this.parent = parent;
		this.accepted = accepted;
	}

	@Override
	protected void init() {
		int y = Math.min(height - 28, top() + 160);
		addRenderableWidget(Compat.button(Component.translatable("pokemine.notice.accept"), width / 2 - 154, y, 200, 20, null, () -> {
			PokeMine.config().noticeAccepted = true;
			PokeMine.config().save();
			if (accepted == null) Compat.setScreen(parent);
			else accepted.run();
		}));
		addRenderableWidget(Compat.button(Component.translatable("pokemine.notice.later"), width / 2 + 50, y, 104, 20,
			Component.translatable("pokemine.notice.later.tip"), this::onClose));
	}

	private int top() {
		return Math.max(8, height / 2 - 100);
	}

	@Override
	protected void drawBehind(Gfx g) {
		int left = width / 2 - 160, right = width / 2 + 160, y = top();
		g.fill(left, y, right, Math.min(height - 34, y + 154), 0xD0101418);
		g.frame(left, y, right, Math.min(height - 34, y + 154), 0xFFE0A030);
	}

	@Override
	protected void drawFront(Gfx g) {
		int x = width / 2 - 150, y = top() + 10;
		g.centered(title, width / 2, y, 0xFFFFC850);
		y = g.wrapped(Component.translatable("pokemine.notice.where"), x, y + 18, 300, 0xFFFFFFFF);
		y = g.wrapped(Component.translatable("pokemine.notice.rules"), x, y + 6, 300, 0xFFC8D0D8);
		y = g.wrapped(Component.translatable("pokemine.notice.risk"), x, y + 6, 300, 0xFFC8D0D8);
		g.wrapped(Component.translatable("pokemine.notice.off"), x, y + 6, 300, 0xFFC8D0D8);
	}

	@Override
	public void onClose() {
		Compat.setScreen(parent);
	}
}
