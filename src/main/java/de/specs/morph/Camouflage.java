package de.specs.morph;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Camouflage: a mob ignores a player who is morphed into the same kind of mob
 * (e.g. zombies ignore a zombie player) until that player hurts it.
 */
public final class Camouflage {
	private Camouflage() {}

	/** Mobs that count as "the same kind" for each other. Anything not listed only matches itself. */
	private static final List<Set<EntityType<?>>> FAMILIES = List.of(
			Set.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.ZOMBIE_VILLAGER),
			Set.of(EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED, EntityTypes.WITHER_SKELETON),
			Set.of(EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER),
			Set.of(EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.EVOKER, EntityTypes.ILLUSIONER, EntityTypes.RAVAGER, EntityTypes.WITCH, EntityTypes.VEX),
			Set.of(EntityTypes.GUARDIAN, EntityTypes.ELDER_GUARDIAN),
			Set.of(EntityTypes.PIGLIN, EntityTypes.PIGLIN_BRUTE, EntityTypes.ZOMBIFIED_PIGLIN),
			Set.of(EntityTypes.SLIME, EntityTypes.MAGMA_CUBE));

	/** Which players each mob was hurt by (those players lose their camouflage for that mob). */
	private static final Map<Mob, Set<UUID>> PROVOKED = new WeakHashMap<>();

	public static boolean sameKind(EntityType<?> a, EntityType<?> b) {
		if (a == b) return true;
		for (Set<EntityType<?>> family : FAMILIES) {
			if (family.contains(a) && family.contains(b)) return true;
		}
		return false;
	}

	/** Should this mob leave this target alone? */
	public static boolean hides(Mob mob, LivingEntity target) {
		if (!(target instanceof ServerPlayer player)) return false;
		EntityType<?> form = Morphs.formOf(player);
		if (form == null || !sameKind(form, mob.getType())) return false;
		Set<UUID> by = PROVOKED.get(mob);
		return by == null || !by.contains(player.getUUID());
	}

	/** A player hurt a mob: that mob now sees through the disguise. */
	public static void onHurt(LivingEntity victim, Entity attacker) {
		if (victim instanceof Mob mob && attacker instanceof ServerPlayer player) {
			PROVOKED.computeIfAbsent(mob, m -> new HashSet<>()).add(player.getUUID());
			mob.setTarget(player);
		}
	}
}
