package de.specs.glow.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;

import de.specs.glow.SpecsGlow;

/** Adds the glow effect to the list of screen effects Minecraft draws every frame. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Shadow
	@Final
	private List<Identifier> requestedPostEffects;

	@Inject(method = "update", at = @At("TAIL"))
	private void specsglow$addEffect(DeltaTracker deltaTracker, CallbackInfo ci) {
		Identifier effect = SpecsGlow.currentEffect();
		if (effect != null) this.requestedPostEffects.add(effect);
	}
}
