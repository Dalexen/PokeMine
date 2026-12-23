package cc.noahwilliams.pokemine.mixin;

import cc.noahwilliams.pokemine.PokeMine;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/**
	 * Minecraft cancels block breaking on every tick in which the attack key is up. PokeMine breaks blocks without
	 * that key so that it keeps working while the window is in the background, so the check is skipped meanwhile.
	 */
	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void pokemine$keepMining(boolean attackKeyDown, CallbackInfo ci) {
		if (PokeMine.bot().isWorking()) ci.cancel();
	}
}
