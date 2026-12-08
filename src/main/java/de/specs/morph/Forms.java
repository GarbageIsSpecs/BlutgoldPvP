package de.specs.morph;

import java.util.Map;
import java.util.Set;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/** What each mob form can do. Everything not listed here just gets the mob's own stats. */
public final class Forms {
	private Forms() {}

	public enum Ability {
		NONE(""),
		EXPLODE("Explode"),
		TELEPORT("Teleport"),
		SMALL_FIREBALL("Shoot fireballs"),
		BIG_FIREBALL("Shoot a fireball"),
		WITHER_SKULL("Shoot wither skulls"),
		DRAGON_BREATH("Dragon breath"),
		SNOWBALL("Throw snowballs"),
		ARROW("Shoot arrows"),
		SONIC_BOOM("Sonic boom"),
		FANGS("Evoker fangs"),
		WIND_CHARGE("Wind charge"),
		TOSS("Toss mobs into the air"),
		RAM("Ram"),
		EAT_GRASS("Eat grass"),
		INK("Squirt ink"),
		LEVITATE("Make the mob you look at float");

		public final String label;

		Ability(String label) {
			this.label = label;
		}
	}

	/** Can fly like in creative mode. */
	public static final Set<EntityType<?>> FLYING = Set.of(
			EntityTypes.BAT, EntityTypes.BEE, EntityTypes.PARROT, EntityTypes.ALLAY, EntityTypes.VEX,
			EntityTypes.GHAST, EntityTypes.HAPPY_GHAST, EntityTypes.BLAZE, EntityTypes.PHANTOM,
			EntityTypes.WITHER, EntityTypes.ENDER_DRAGON);

	/** Takes no fall damage (flyers are added automatically). */
	public static final Set<EntityType<?>> NO_FALL_DAMAGE = Set.of(
			EntityTypes.CAT, EntityTypes.OCELOT, EntityTypes.CHICKEN, EntityTypes.IRON_GOLEM, EntityTypes.SNOW_GOLEM,
			EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.BREEZE, EntityTypes.FROG, EntityTypes.GOAT,
			EntityTypes.SHULKER, EntityTypes.WARDEN);

	/** Jumps much higher. */
	public static final Set<EntityType<?>> HIGH_JUMP = Set.of(
			EntityTypes.RABBIT, EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.FROG, EntityTypes.GOAT,
			EntityTypes.BREEZE, EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE,
			EntityTypes.DONKEY, EntityTypes.MULE);

	/** Breathes under water and swims fast. */
	public static final Set<EntityType<?>> AQUATIC = Set.of(
			EntityTypes.COD, EntityTypes.SALMON, EntityTypes.PUFFERFISH, EntityTypes.TROPICAL_FISH, EntityTypes.TADPOLE,
			EntityTypes.SQUID, EntityTypes.GLOW_SQUID, EntityTypes.DOLPHIN, EntityTypes.AXOLOTL, EntityTypes.GUARDIAN,
			EntityTypes.ELDER_GUARDIAN, EntityTypes.DROWNED, EntityTypes.TURTLE, EntityTypes.FROG,
			EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS);

	/** Slowly suffocates on land, like a real fish. */
	public static final Set<EntityType<?>> DRIES_OUT = Set.of(
			EntityTypes.COD, EntityTypes.SALMON, EntityTypes.PUFFERFISH, EntityTypes.TROPICAL_FISH, EntityTypes.TADPOLE,
			EntityTypes.SQUID, EntityTypes.GLOW_SQUID);

	/** Water and rain hurt. */
	public static final Set<EntityType<?>> WATER_HURTS = Set.of(EntityTypes.ENDERMAN, EntityTypes.BLAZE, EntityTypes.SNOW_GOLEM);

	/** Can climb up walls. */
	public static final Set<EntityType<?>> CLIMBS = Set.of(EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER);

	/** Sees in the dark. */
	public static final Set<EntityType<?>> NIGHT_VISION = Set.of(
			EntityTypes.BAT, EntityTypes.CAT, EntityTypes.OCELOT, EntityTypes.FOX, EntityTypes.ENDERMAN, EntityTypes.SPIDER,
			EntityTypes.CAVE_SPIDER);

	/** Falls slowly. */
	public static final Set<EntityType<?>> SLOW_FALL = Set.of(EntityTypes.CHICKEN);

	/** Hand-picked walking speeds (1.0 = normal player speed). Others are worked out from the mob. */
	public static final Map<EntityType<?>, Double> SPEED = Map.ofEntries(
			Map.entry(EntityTypes.HORSE, 1.7), Map.entry(EntityTypes.SKELETON_HORSE, 1.7), Map.entry(EntityTypes.ZOMBIE_HORSE, 1.4),
			Map.entry(EntityTypes.DONKEY, 1.3), Map.entry(EntityTypes.MULE, 1.3), Map.entry(EntityTypes.CAMEL, 1.4),
			Map.entry(EntityTypes.CAT, 1.3), Map.entry(EntityTypes.OCELOT, 1.45), Map.entry(EntityTypes.WOLF, 1.3),
			Map.entry(EntityTypes.FOX, 1.35), Map.entry(EntityTypes.RABBIT, 1.25), Map.entry(EntityTypes.SPIDER, 1.2),
			Map.entry(EntityTypes.CAVE_SPIDER, 1.25), Map.entry(EntityTypes.ENDERMAN, 1.2), Map.entry(EntityTypes.RAVAGER, 1.15),
			Map.entry(EntityTypes.TURTLE, 0.45), Map.entry(EntityTypes.SNIFFER, 0.6), Map.entry(EntityTypes.IRON_GOLEM, 0.8),
			Map.entry(EntityTypes.WARDEN, 0.9), Map.entry(EntityTypes.COD, 0.4), Map.entry(EntityTypes.SALMON, 0.4),
			Map.entry(EntityTypes.PUFFERFISH, 0.4), Map.entry(EntityTypes.TROPICAL_FISH, 0.4), Map.entry(EntityTypes.TADPOLE, 0.4),
			Map.entry(EntityTypes.SQUID, 0.4), Map.entry(EntityTypes.GLOW_SQUID, 0.4), Map.entry(EntityTypes.DOLPHIN, 0.6),
			Map.entry(EntityTypes.SILVERFISH, 1.1), Map.entry(EntityTypes.ENDERMITE, 1.1), Map.entry(EntityTypes.SHULKER, 0.3));

	public static final Map<EntityType<?>, Ability> ABILITIES = Map.ofEntries(
			Map.entry(EntityTypes.CREEPER, Ability.EXPLODE),
			Map.entry(EntityTypes.ENDERMAN, Ability.TELEPORT),
			Map.entry(EntityTypes.BLAZE, Ability.SMALL_FIREBALL),
			Map.entry(EntityTypes.GHAST, Ability.BIG_FIREBALL),
			Map.entry(EntityTypes.WITHER, Ability.WITHER_SKULL),
			Map.entry(EntityTypes.ENDER_DRAGON, Ability.DRAGON_BREATH),
			Map.entry(EntityTypes.SNOW_GOLEM, Ability.SNOWBALL),
			Map.entry(EntityTypes.WARDEN, Ability.SONIC_BOOM),
			Map.entry(EntityTypes.EVOKER, Ability.FANGS),
			Map.entry(EntityTypes.BREEZE, Ability.WIND_CHARGE),
			Map.entry(EntityTypes.IRON_GOLEM, Ability.TOSS),
			Map.entry(EntityTypes.GOAT, Ability.RAM),
			Map.entry(EntityTypes.SKELETON, Ability.ARROW),
			Map.entry(EntityTypes.STRAY, Ability.ARROW),
			Map.entry(EntityTypes.BOGGED, Ability.ARROW),
			Map.entry(EntityTypes.PARCHED, Ability.ARROW),
			Map.entry(EntityTypes.PILLAGER, Ability.ARROW),
			Map.entry(EntityTypes.SHEEP, Ability.EAT_GRASS),
			Map.entry(EntityTypes.SQUID, Ability.INK),
			Map.entry(EntityTypes.GLOW_SQUID, Ability.INK),
			Map.entry(EntityTypes.SHULKER, Ability.LEVITATE));

	/** Cooldown in ticks (20 ticks = 1 second). */
	public static int cooldown(Ability ability) {
		return switch (ability) {
			case EXPLODE -> 40;
			case TELEPORT -> 15;
			case SMALL_FIREBALL, WITHER_SKULL, ARROW, TOSS -> 15;
			case BIG_FIREBALL, DRAGON_BREATH, FANGS -> 40;
			case SNOWBALL -> 4;
			case SONIC_BOOM -> 60;
			case WIND_CHARGE -> 10;
			case RAM -> 30;
			case EAT_GRASS -> 20;
			case INK -> 100;
			case LEVITATE -> 40;
			case NONE -> 0;
		};
	}

	public static Ability ability(EntityType<?> type) {
		return ABILITIES.getOrDefault(type, Ability.NONE);
	}

	public static boolean flies(EntityType<?> type) {
		return FLYING.contains(type);
	}

	public static boolean noFallDamage(EntityType<?> type) {
		return FLYING.contains(type) || NO_FALL_DAMAGE.contains(type);
	}

	public static boolean burnsInSun(EntityType<?> type) {
		return type.builtInRegistryHolder().is(EntityTypeTags.BURN_IN_DAYLIGHT);
	}
}
