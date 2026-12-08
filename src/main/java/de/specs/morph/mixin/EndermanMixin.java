package de.specs.morph.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;

import de.specs.morph.Morphs;

/** An Enderman player can look at Endermen without making them angry. */
@Mixin(Enderman.class)
public abstract class EndermanMixin {
	@Inject(method = "isBeingStaredBy", at = @At("HEAD"), cancellable = true)
	private void morph$noStare(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (player instanceof ServerPlayer sp && Morphs.formOf(sp) == EntityTypes.ENDERMAN) cir.setReturnValue(false);
	}
}
