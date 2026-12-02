package de.specs.morph.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.Avatar;

import de.specs.morph.MorphClient;

/** Hide Names: no name tags above players. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("HEAD"), cancellable = true)
	private void morph$hideNames(Avatar entity, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
		if (MorphClient.hideNames) cir.setReturnValue(false);
	}
}
