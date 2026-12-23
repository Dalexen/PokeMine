package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.compat.Compat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Moves the player by holding down the normal movement keys, one tick at a time. */
public final class Controls {
	public boolean forward, back, left, right, jump, sneak, use;
	private final boolean[] held = new boolean[7];

	/** Lets go of everything at the start of a tick. Nothing changes in the game before {@link #apply()}. */
	void reset() {
		forward = back = left = right = jump = sneak = use = false;
	}

	void apply() {
		KeyMapping[] keys = keys();
		boolean[] wanted = {forward, back, left, right, jump, sneak, use};
		for (int i = 0; i < keys.length; i++) {
			Compat.hold(keys[i], wanted[i]);
			held[i] = wanted[i];
		}
	}

	void releaseAll() {
		reset();
		for (int i = 0; i < held.length; i++) if (held[i]) Compat.hold(keys()[i], false);
		java.util.Arrays.fill(held, false);
	}

	/** Whether the player has pressed a movement key that PokeMine is not holding down itself. */
	boolean playerTookOver() {
		KeyMapping[] keys = keys();
		for (int i = 0; i < 5; i++) if (keys[i].isDown() && !held[i]) return true;
		return false;
	}

	private static KeyMapping[] keys() {
		var o = Minecraft.getInstance().options;
		return new KeyMapping[] {o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift, o.keyUse};
	}

	/** Holds the movement keys that lead toward a point, whichever way the player is looking. */
	public void moveToward(LocalPlayer player, double x, double z) {
		double dx = x - player.getX(), dz = z - player.getZ();
		if (dx * dx + dz * dz < 1e-4) return;
		double angle = Math.toRadians(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - player.getYRot()));
		double ahead = Math.cos(angle), side = Math.sin(angle);
		forward = ahead > 0.38;
		back = ahead < -0.38;
		right = side > 0.38;
		left = side < -0.38;
	}

	/** Moves to the middle of a block. Returns whether the player is there. Sneaks for the last bit to be exact. */
	public boolean center(LocalPlayer player, BlockPos cell, double tolerance) {
		double x = cell.getX() + 0.5, z = cell.getZ() + 0.5;
		double distance = Math.max(Math.abs(player.getX() - x), Math.abs(player.getZ() - z));
		if (distance <= tolerance) return true;
		moveToward(player, x, z);
		// In water that would be too slow to get anywhere against a current.
		sneak = distance < 0.45 && !player.isInWater();
		return false;
	}
}
