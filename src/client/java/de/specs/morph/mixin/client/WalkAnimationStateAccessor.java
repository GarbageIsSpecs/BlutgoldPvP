package de.specs.morph.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.WalkAnimationState;

/** Lets the fake mob copy the player's walking animation exactly. */
@Mixin(WalkAnimationState.class)
public interface WalkAnimationStateAccessor {
	@Accessor("speedOld")
	float morph$getSpeedOld();

	@Accessor("speedOld")
	void morph$setSpeedOld(float value);

	@Accessor("speed")
	float morph$getSpeed();

	@Accessor("speed")
	void morph$setSpeed(float value);

	@Accessor("position")
	float morph$getPosition();

	@Accessor("position")
	void morph$setPosition(float value);
}
