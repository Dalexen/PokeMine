package cc.noahwilliams.pokemine.compat;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
//#if MC >= 26.1
import net.minecraft.world.inventory.ContainerInput;
//#else
//$$ import net.minecraft.world.inventory.ClickType;
//#endif
//#if MC >= 1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
//#endif
//#if MC < 1.20.5
//$$ import net.minecraft.world.item.enchantment.EnchantmentHelper;
//#endif

/**
 * The parts of Minecraft that differ between the versions PokeMine supports. Everything outside this package only
 * uses what has stayed the same since 1.20, so a new Minecraft version should only need changes here.
 */
public final class Compat {
	/** How an inventory slot is clicked. */
	public enum Click { PICKUP, QUICK_MOVE, SWAP, THROW }

	private static final Map<String, Item> ITEMS = new HashMap<>();
	private static final Map<String, Block> BLOCKS = new HashMap<>();

	private Compat() {}

	// Registries. Blocks and items are handled by their id without the "minecraft:" part.

	public static String id(Item item) {
		var key = BuiltInRegistries.ITEM.getKey(item);
		return key.getNamespace().equals("minecraft") ? key.getPath() : key.toString();
	}

	public static String id(ItemStack stack) {
		return stack.isEmpty() ? "air" : id(stack.getItem());
	}

	public static String id(Block block) {
		var key = BuiltInRegistries.BLOCK.getKey(block);
		return key.getNamespace().equals("minecraft") ? key.getPath() : key.toString();
	}

	public static String id(Entity entity) {
		var key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		return key.getNamespace().equals("minecraft") ? key.getPath() : key.toString();
	}

	/** The item with this id, or null when this Minecraft version does not have it. */
	public static Item item(String id) {
		if (ITEMS.isEmpty()) for (Item item : BuiltInRegistries.ITEM) ITEMS.put(id(item), item);
		return ITEMS.get(id);
	}

	/** Whether the current world has this item. */
	public static boolean enabled(String id) {
		var level = Minecraft.getInstance().level;
		return level == null || item(id).isEnabled(level.enabledFeatures());
	}

	/** The block with this id, or null when this Minecraft version does not have it. */
	public static Block block(String id) {
		if (BLOCKS.isEmpty()) for (Block block : BuiltInRegistries.BLOCK) BLOCKS.put(id(block), block);
		return BLOCKS.get(id);
	}

	// Screens

	public static Screen screen() {
		//#if MC >= 26.2
		return Minecraft.getInstance().gui.screen();
		//#else
		//$$ return Minecraft.getInstance().screen;
		//#endif
	}

	public static void setScreen(Screen screen) {
		//#if MC >= 26.2
		Minecraft.getInstance().gui.setScreen(screen);
		//#else
		//$$ Minecraft.getInstance().setScreen(screen);
		//#endif
	}

	public static Button button(Component text, int x, int y, int width, int height, Component tooltip, Runnable press) {
		Button button = Button.builder(text, b -> press.run()).bounds(x, y, width, height).build();
		if (tooltip != null) button.setTooltip(Tooltip.create(tooltip));
		return button;
	}

	/** A checkbox with its text on the right, centered on x. */
	public static Checkbox checkbox(Component text, int x, int y, boolean ticked, Component tooltip, Consumer<Boolean> changed) {
		Font font = Minecraft.getInstance().font;
		int left = x - (24 + font.width(text)) / 2;
		//#if MC >= 1.20.3
		Checkbox box = Checkbox.builder(text, font).pos(left, y).selected(ticked).onValueChange((b, now) -> changed.accept(now)).build();
		//#else
		//$$ Checkbox box = new Checkbox(left, y, 24 + font.width(text), 20, text, ticked) {
			//$$ @Override
			//$$ public void onPress() {
				//$$ super.onPress();
				//$$ changed.accept(selected());
			//$$ }
		//$$ };
		//#endif
		if (tooltip != null) box.setTooltip(Tooltip.create(tooltip));
		return box;
	}

	// Keys

	/**
	 * Presses or releases a key binding. Bindings in "toggle" mode flip on every press, so this checks that the
	 * binding really ends up in the wanted state.
	 */
	public static void hold(KeyMapping key, boolean down) {
		if (key.isDown() == down) return;
		key.setDown(down);
		if (key.isDown() != down) key.setDown(true);
	}

	// Player

	public static int selectedSlot(LocalPlayer player) {
		//#if MC >= 1.21.5
		return player.getInventory().getSelectedSlot();
		//#else
		//$$ return player.getInventory().selected;
		//#endif
	}

	public static void selectSlot(LocalPlayer player, int slot) {
		//#if MC >= 1.21.5
		player.getInventory().setSelectedSlot(slot);
		//#else
		//$$ player.getInventory().selected = slot;
		//#endif
	}

	/**
	 * Swings the player's arm and tells the server.
	 *
	 * @param hit whether this is for hitting something, rather than for placing or using it
	 */
	public static void swing(LocalPlayer player, boolean hit) {
		//#if MC >= 26.3
		player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
		if (hit) player.connection.send(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
		//#else
		//$$ player.swing(InteractionHand.MAIN_HAND);
		//#endif
	}

	/** How far the player can reach blocks. */
	public static double reach(Player player) {
		//#if MC >= 1.20.5
		return player.blockInteractionRange();
		//#else
		//$$ return 4.5;
		//#endif
	}

	public static void click(int containerId, int slot, int button, Click click, LocalPlayer player) {
		//#if MC >= 26.1
		Minecraft.getInstance().gameMode.handleContainerInput(containerId, slot, button, ContainerInput.valueOf(click.name()), player);
		//#else
		//$$ Minecraft.getInstance().gameMode.handleInventoryMouseClick(containerId, slot, button, ClickType.valueOf(click.name()), player);
		//#endif
	}

	/** Shows a message above the hotbar. */
	public static void actionBar(LocalPlayer player, Component message) {
		//#if MC >= 26.1
		player.sendOverlayMessage(message);
		//#else
		//$$ player.displayClientMessage(message, true);
		//#endif
	}

	/** Shows a message in the player's own chat. Nobody else sees it. */
	public static void chat(LocalPlayer player, Component message) {
		//#if MC >= 26.1
		player.sendSystemMessage(message);
		//#else
		//$$ player.displayClientMessage(message, false);
		//#endif
	}

	// Items

	/** The level of an enchantment such as "silk_touch", or 0. */
	public static int enchantment(ItemStack stack, String id) {
		//#if MC >= 1.20.5
		for (var entry : stack.getEnchantments().entrySet()) {
			var key = entry.getKey().unwrapKey();
			if (key.isEmpty()) continue;
			//#if MC >= 1.21.11
			String path = key.get().identifier().getPath();
			//#else
			//$$ String path = key.get().location().getPath();
			//#endif
			if (path.equals(id)) return entry.getIntValue();
		}
		return 0;
		//#else
		//$$ for (var entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
			//$$ var key = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
			//$$ if (key != null && key.getPath().equals(id)) return entry.getValue();
		//$$ }
		//$$ return 0;
		//#endif
	}

	/** How much hunger this item restores, or 0 when it is not food. */
	public static int nutrition(ItemStack stack) {
		//#if MC >= 1.20.5
		FoodProperties food = stack.get(DataComponents.FOOD);
		return food == null ? 0 : food.nutrition();
		//#else
		//$$ var food = stack.getItem().getFoodProperties();
		//$$ return food == null ? 0 : food.getNutrition();
		//#endif
	}

	// World

	/** The lowest Y level of the world. */
	public static int minY(Level level) {
		//#if MC >= 1.21.2
		return level.getMinY();
		//#else
		//$$ return level.getMinBuildHeight();
		//#endif
	}

	/** A name for the server the player is on, or null in singleplayer. */
	public static String server() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.hasSingleplayerServer()) return null;
		ServerData server = mc.getCurrentServer();
		return server == null || server.ip == null ? "unknown" : server.ip.toLowerCase(java.util.Locale.ROOT);
	}

	/** Saves and leaves the world, or disconnects from the server, then opens a screen. */
	public static void leaveWorld(Component reason, Screen next) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		//#if MC >= 1.21.9
		mc.disconnectFromWorld(reason);
		//#elseif MC >= 1.21.6
		//$$ boolean local = mc.isLocalServer();
		//$$ mc.level.disconnect(reason);
		//$$ if (local) mc.disconnectWithSavingScreen();
		//$$ else mc.disconnectWithProgressScreen();
		//#elseif MC >= 1.20.5
		//$$ boolean local = mc.isLocalServer();
		//$$ mc.level.disconnect();
		//$$ if (local) mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(Component.translatable("menu.savingLevel")));
		//$$ else mc.disconnect();
		//#elseif MC >= 1.20.2
		//$$ boolean local = mc.isLocalServer();
		//$$ mc.level.disconnect();
		//$$ if (local) mc.disconnect(new net.minecraft.client.gui.screens.GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
		//$$ else mc.disconnect();
		//#else
		//$$ boolean local = mc.isLocalServer();
		//$$ mc.level.disconnect();
		//$$ if (local) mc.clearLevel(new net.minecraft.client.gui.screens.GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
		//$$ else mc.clearLevel();
		//#endif
		setScreen(next);
	}
}
