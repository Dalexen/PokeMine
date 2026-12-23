package cc.noahwilliams.pokemine.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif

/** The few drawing operations PokeMine needs, with one set of names for every Minecraft version. */
public final class Gfx {
	//#if MC >= 26.1
	private final GuiGraphicsExtractor g;
	//#else
	//$$ private final GuiGraphics g;
	//#endif
	private final Font font = Minecraft.getInstance().font;

	//#if MC >= 26.1
	public Gfx(GuiGraphicsExtractor g) {
	//#else
	//$$ public Gfx(GuiGraphics g) {
	//#endif
		this.g = g;
	}

	public int width() {
		return g.guiWidth();
	}

	public int height() {
		return g.guiHeight();
	}

	/** Fills a rectangle. Colors are 0xAARRGGBB. */
	public void fill(int x1, int y1, int x2, int y2, int color) {
		g.fill(x1, y1, x2, y2, color);
	}

	/** Draws a one pixel frame just inside the rectangle. */
	public void frame(int x1, int y1, int x2, int y2, int color) {
		g.fill(x1, y1, x2, y1 + 1, color);
		g.fill(x1, y2 - 1, x2, y2, color);
		g.fill(x1, y1 + 1, x1 + 1, y2 - 1, color);
		g.fill(x2 - 1, y1 + 1, x2, y2 - 1, color);
	}

	public void text(Component text, int x, int y, int color) {
		//#if MC >= 26.1
		g.text(font, text, x, y, color);
		//#else
		//$$ g.drawString(font, text, x, y, color);
		//#endif
	}

	public void centered(Component text, int x, int y, int color) {
		text(text, x - font.width(text) / 2, y, color);
	}

	/** Draws text over several lines and returns the Y position below the last one. */
	public int wrapped(Component text, int x, int y, int width, int color) {
		for (var line : font.split(text, width)) {
			//#if MC >= 26.1
			g.text(font, line, x, y, color);
			//#else
			//$$ g.drawString(font, line, x, y, color);
			//#endif
			y += font.lineHeight + 1;
		}
		return y;
	}

	public void item(ItemStack stack, int x, int y) {
		//#if MC >= 26.1
		g.fakeItem(stack, x, y);
		//#else
		//$$ g.renderFakeItem(stack, x, y);
		//#endif
	}
}
