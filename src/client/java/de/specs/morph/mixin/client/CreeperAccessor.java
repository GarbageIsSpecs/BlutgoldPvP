package de.specs.morph.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.monster.Creeper;

/** Lets a creeper player swell up before exploding. */
@Mixin(Creeper.class)
public interface CreeperAccessor {
	@Accessor("swell")
	int morph$getSwell();

	@Accessor("swell")
	void morph$setSwell(int value);

	@Accessor("oldSwell")
	void morph$setOldSwell(int value);
}
