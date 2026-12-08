package de.specs.morph.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import de.specs.morph.Camouflage;

/** Mobs don't target a player who is disguised as their own kind (until provoked). */
@Mixin(Mob.class)
public abstract class MobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private @Nullable LivingEntity morph$camouflage(@Nullable LivingEntity target) {
		Mob self = (Mob) (Object) this;
		if (target != null && !self.level().isClientSide() && Camouflage.hides(self, target)) return null;
		return target;
	}
}
