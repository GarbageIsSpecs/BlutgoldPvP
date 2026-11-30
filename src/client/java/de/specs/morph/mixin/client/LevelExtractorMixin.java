package de.specs.morph.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import de.specs.morph.Disguises;

/** When the world is drawn, morphed players are drawn as their mob instead. */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@Shadow
	private EntityRenderState extractEntity(final Entity entity, final float partialTickTime) {
		throw new AssertionError();
	}

	@Redirect(
			method = "extractVisibleEntities",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
	private EntityRenderState morph$drawAsMob(LevelExtractor self, Entity entity, float partialTicks) {
		LivingEntity mob = Disguises.forRender(entity, partialTicks);
		return this.extractEntity(mob != null ? mob : entity, partialTicks);
	}
}
