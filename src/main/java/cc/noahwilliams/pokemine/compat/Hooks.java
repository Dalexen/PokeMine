package cc.noahwilliams.pokemine.compat;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
//#if MC >= 26.1
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//#else
//$$ import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//#endif
//#if MC >= 1.21.6
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//#else
//$$ import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//#endif
//#if MC >= 1.21.11
import net.minecraft.resources.Identifier;
//#elseif MC >= 1.21.6
//$$ import net.minecraft.resources.ResourceLocation;
//#endif

/** Registers PokeMine with Fabric API, whose names changed along with Minecraft's. */
public final class Hooks {
	//#if MC >= 1.21.11
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pokemine", "pokemine"));
	//#elseif MC >= 1.21.9
	//$$ private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("pokemine", "pokemine"));
	//#else
	//$$ private static final String CATEGORY = "key.category.pokemine.pokemine";
	//#endif

	private Hooks() {}

	/** Adds a key to the controls screen. The key is a GLFW key code. */
	public static KeyMapping key(String name, int code) {
		KeyMapping key = new KeyMapping("key.pokemine." + name, code, CATEGORY);
		//#if MC >= 26.1
		return KeyMappingHelper.registerKeyMapping(key);
		//#else
		//$$ return KeyBindingHelper.registerKeyBinding(key);
		//#endif
	}

	/** Draws on the in-game HUD every frame. */
	public static void hud(Consumer<Gfx> draw) {
		//#if MC >= 26.4
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pokemine", "status"), g -> draw.accept(new Gfx(g)));
		//#elseif MC >= 1.21.11
		//$$ HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pokemine", "status"), (g, delta) -> draw.accept(new Gfx(g)));
		//#elseif MC >= 1.21.6
		//$$ HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("pokemine", "status"), (g, delta) -> draw.accept(new Gfx(g)));
		//#else
		//$$ HudRenderCallback.EVENT.register((g, delta) -> draw.accept(new Gfx(g)));
		//#endif
	}

	/** Called with the pause screen whenever it has laid out its buttons. */
	public static void pauseScreen(Consumer<PauseScreen> opened) {
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (screen instanceof PauseScreen pause) opened.accept(pause);
		});
	}

	/** The buttons of a screen. Adding to this list adds a button. */
	public static java.util.List<AbstractWidget> widgets(PauseScreen screen) {
		//#if MC >= 26.1
		return Screens.getWidgets(screen);
		//#else
		//$$ return Screens.getButtons(screen);
		//#endif
	}
}
