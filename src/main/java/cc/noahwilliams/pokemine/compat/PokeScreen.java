package cc.noahwilliams.pokemine.compat;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif

/** A screen that draws behind and in front of its widgets the same way in every Minecraft version. */
public abstract class PokeScreen extends Screen {
	protected PokeScreen(Component title) {
		super(title);
	}

	/** Draws on top of the background, below the buttons. */
	protected void drawBehind(Gfx g) {}

	/** Draws on top of the buttons. */
	protected void drawFront(Gfx g) {}

	//#if MC >= 26.4
	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		drawBehind(new Gfx(g));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		drawFront(new Gfx(g));
	}
	//#elseif MC >= 26.1
	//$$ @Override
	//$$ public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		//$$ super.extractBackground(g, mouseX, mouseY, delta);
		//$$ drawBehind(new Gfx(g));
	//$$ }

	//$$ @Override
	//$$ public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		//$$ super.extractRenderState(g, mouseX, mouseY, delta);
		//$$ drawFront(new Gfx(g));
	//$$ }
	//#elseif MC >= 1.20.2
	//$$ @Override
	//$$ public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		//$$ super.renderBackground(g, mouseX, mouseY, delta);
		//$$ drawBehind(new Gfx(g));
	//$$ }

	//$$ @Override
	//$$ public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		//$$ super.render(g, mouseX, mouseY, delta);
		//$$ drawFront(new Gfx(g));
	//$$ }
	//#else
	//$$ @Override
	//$$ public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		//$$ renderBackground(g);
		//$$ drawBehind(new Gfx(g));
		//$$ super.render(g, mouseX, mouseY, delta);
		//$$ drawFront(new Gfx(g));
	//$$ }
	//#endif
}
