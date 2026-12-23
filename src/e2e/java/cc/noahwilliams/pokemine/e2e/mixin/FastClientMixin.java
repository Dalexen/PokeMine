package cc.noahwilliams.pokemine.e2e.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
//#if MC >= 1.20.3
import cc.noahwilliams.pokemine.e2e.Speed;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#endif

/** The client never ticks faster than 20 times a second, even when the server does. The test needs both. */
@Mixin(Minecraft.class)
abstract class FastClientMixin {
	//#if MC >= 1.20.3
	@Inject(method = "getTickTargetMillis", at = @At("HEAD"), cancellable = true)
	private void pokemine$fast(float normal, CallbackInfoReturnable<Float> cir) {
		if (Speed.rate != 20) cir.setReturnValue(1000F / Speed.rate);
	}
	//#endif
}
