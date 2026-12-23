package cc.noahwilliams.pokemine.gui;

import cc.noahwilliams.pokemine.PokeMine;
import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.compat.Compat;
import cc.noahwilliams.pokemine.compat.Hooks;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

/** The PokeMine button on the pause screen. */
public final class PauseButton {
	private PauseButton() {}

	public static void add(PauseScreen screen) {
		var widgets = Hooks.widgets(screen);
		int bottom = 0;
		for (AbstractWidget widget : widgets) {
			// Only the menu in the middle. Other mods may have buttons in the corners.
			boolean inMenu = widget instanceof Button && widget.getX() < screen.width / 2 + 10 && widget.getX() + widget.getWidth() > screen.width / 2 - 10
				|| widget instanceof Button && Math.abs(widget.getX() + widget.getWidth() / 2 - screen.width / 2) < 110;
			if (inMenu) bottom = Math.max(bottom, widget.getY() + widget.getHeight());
		}
		// F3 + Esc shows the pause screen without its menu.
		if (bottom == 0) return;
		Bot bot = PokeMine.bot();
		Component text = Component.translatable(bot.state() == Bot.State.OFF ? "pokemine.pause.off" : bot.state() == Bot.State.PAUSED ? "pokemine.pause.paused" : "pokemine.pause.working");
		boolean below = bottom + 24 <= screen.height;
		widgets.add(Compat.button(text, below ? screen.width / 2 - 102 : 4, below ? bottom + 4 : 4, below ? 204 : 98, 20,
			Component.translatable("pokemine.pause.tip"), PokeMine::openMenu));
	}
}
