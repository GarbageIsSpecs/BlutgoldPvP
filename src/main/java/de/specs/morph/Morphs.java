package de.specs.morph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import de.specs.morph.Forms.Ability;

/** Everything that happens on the server: turning into mobs, stats, abilities, side effects. */
public final class Morphs {
	private Morphs() {}

	private static final Identifier MOD_HEALTH = id("health");
	private static final Identifier MOD_ATTACK = id("attack");
	private static final Identifier MOD_ARMOR = id("armor");
	private static final Identifier MOD_KNOCKBACK = id("knockback");
	private static final Identifier MOD_SPEED = id("speed");
	private static final Identifier MOD_SCALE = id("scale");
	private static final Identifier MOD_JUMP = id("jump");
	private static final Identifier MOD_FALL = id("fall");
	private static final Identifier MOD_STEP = id("step");

	/** Which form is currently applied to which player object (a respawned player is a new object). */
	private static final Map<ServerPlayer, String> APPLIED = new WeakHashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();
	private static final Map<UUID, Integer> FUSE = new HashMap<>();
	private static final Map<UUID, Integer> DRY_TICKS = new HashMap<>();
	/** Players whose own creeper explosion is going off right now (they don't get hurt by it). */
	private static final Set<UUID> EXPLODING = new HashSet<>();

	private static @Nullable List<EntityType<?>> randomPool;

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, path);
	}

	// ------------------------------------------------------------------ state

	public static @Nullable EntityType<?> formOf(Player player) {
		String id = player.getAttached(MorphMod.FORM);
		if (id == null || id.isEmpty()) return null;
		Identifier ident = Identifier.tryParse(id);
		if (ident == null) return null;
		return BuiltInRegistries.ENTITY_TYPE.getOptional(ident).orElse(null);
	}

	public static boolean canBecome(Entity entity) {
		return entity instanceof LivingEntity && !(entity instanceof Player) && !(entity instanceof ArmorStand) && !(entity instanceof Mannequin);
	}

	/** Turn a player into a mob (or back into a human with {@code null}). */
	public static void morph(ServerPlayer player, @Nullable EntityType<?> type, boolean announce) {
		EntityType<?> before = formOf(player);
		if (type == null) {
			player.removeAttached(MorphMod.FORM);
		} else {
			player.setAttached(MorphMod.FORM, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
		}
		FUSE.remove(player.getUUID());
		DRY_TICKS.remove(player.getUUID());
		applyForm(player, type != null);

		ServerLevel level = player.level();
		double x = player.getX(), y = player.getY() + player.getBbHeight() / 2, z = player.getZ();
		if (before != type) {
			level.sendParticles(ParticleTypes.POOF, x, y, z, 40, 0.5, 0.7, 0.5, 0.08);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 60, 0.4, 0.8, 0.4, 0.4);
			level.sendParticles(ParticleTypes.WITCH, x, y, z, 20, 0.4, 0.6, 0.4, 0.1);
			level.playSound(null, x, y, z, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 0.8F, 1.4F);
			level.playSound(null, x, y, z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.0F);
		}

		if (announce) {
			if (type == null) {
				player.sendOverlayMessage(Component.literal("§fYou are human again."));
			} else {
				Ability ability = Forms.ability(type);
				String extra = ability == Ability.NONE ? "" : "  §7[§eR§7] §f" + ability.label;
				player.sendOverlayMessage(Component.literal("§fYou are now: §6§l").append(type.getDescription()).append(Component.literal(extra)));
			}
		}
	}

	public static void morphRandom(ServerPlayer player) {
		List<EntityType<?>> pool = randomPool(player.level());
		if (pool.isEmpty()) return;
		EntityType<?> current = formOf(player);
		EntityType<?> pick;
		int tries = 0;
		do {
			pick = pool.get(player.getRandom().nextInt(pool.size()));
		} while (pick == current && ++tries < 10);
		morph(player, pick, true);
	}

	private static List<EntityType<?>> randomPool(ServerLevel level) {
		if (randomPool == null) {
			List<EntityType<?>> list = new ArrayList<>();
			for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
				if (type == EntityTypes.PLAYER || type == EntityTypes.ENDER_DRAGON || type == EntityTypes.WITHER || type == EntityTypes.GIANT
						|| type == EntityTypes.ILLUSIONER) continue;
				try {
					Entity e = type.create(level, EntitySpawnReason.LOAD);
					if (e != null && canBecome(e)) list.add(type);
					if (e != null) e.discard();
				} catch (Throwable ignored) {
					// some entity types can't exist on their own, skip them
				}
			}
			randomPool = list;
		}
		return randomPool;
	}

	// ------------------------------------------------------------------ stats

	/** Puts the mob's stats on the player. {@code heal}: fill up health afterwards. */
	public static void applyForm(ServerPlayer player, boolean heal) {
		EntityType<?> type = formOf(player);
		APPLIED.put(player, type == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());

		for (Holder<Attribute> attr : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.KNOCKBACK_RESISTANCE,
				Attributes.MOVEMENT_SPEED, Attributes.SCALE, Attributes.JUMP_STRENGTH, Attributes.FALL_DAMAGE_MULTIPLIER, Attributes.STEP_HEIGHT)) {
			AttributeInstance inst = player.getAttribute(attr);
			if (inst == null) continue;
			for (Identifier mod : List.of(MOD_HEALTH, MOD_ATTACK, MOD_ARMOR, MOD_KNOCKBACK, MOD_SPEED, MOD_SCALE, MOD_JUMP, MOD_FALL, MOD_STEP)) {
				inst.removeModifier(mod);
			}
		}
		for (Holder<MobEffect> effect : List.of(MobEffects.WATER_BREATHING, MobEffects.DOLPHINS_GRACE, MobEffects.NIGHT_VISION, MobEffects.SLOW_FALLING)) {
			MobEffectInstance active = player.getEffect(effect);
			if (active != null && !active.isVisible()) player.removeEffect(effect);
		}
		setFlight(player, type != null && Forms.flies(type));

		if (type == null) {
			if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
			return;
		}

		Entity template;
		try {
			template = type.create(player.level(), EntitySpawnReason.LOAD);
		} catch (Throwable t) {
			template = null;
		}
		if (!(template instanceof LivingEntity mob)) return;

		// capped at 200 (10 rows of hearts), otherwise a warden fills the whole screen with hearts
		double health = Mth.clamp(stat(mob, Attributes.MAX_HEALTH, 20), 1, 200);
		double attack = stat(mob, Attributes.ATTACK_DAMAGE, 1);
		double armor = stat(mob, Attributes.ARMOR, 0);
		double knockback = stat(mob, Attributes.KNOCKBACK_RESISTANCE, 0);
		double mobSpeed = stat(mob, Attributes.MOVEMENT_SPEED, 0.25);
		double speed = Forms.SPEED.getOrDefault(type, Mth.clamp(mobSpeed / 0.25, 0.6, 1.3));
		double scale = Mth.clamp(type.getHeight() / 1.8, 0.2, 4.0);
		mob.discard();

		add(player, Attributes.MAX_HEALTH, MOD_HEALTH, health - 20, AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.ATTACK_DAMAGE, MOD_ATTACK, attack - 1, AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.ARMOR, MOD_ARMOR, armor, AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.KNOCKBACK_RESISTANCE, MOD_KNOCKBACK, knockback, AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.SCALE, MOD_SCALE, scale - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		if (Forms.HIGH_JUMP.contains(type)) add(player, Attributes.JUMP_STRENGTH, MOD_JUMP, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		if (Forms.noFallDamage(type)) add(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		if (Forms.HIGH_JUMP.contains(type) || Forms.CLIMBS.contains(type)) {
			add(player, Attributes.STEP_HEIGHT, MOD_STEP, 0.5, AttributeModifier.Operation.ADD_VALUE);
		}

		if (heal || player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
		refreshEffects(player, type);
	}

	private static double stat(LivingEntity mob, Holder<Attribute> attr, double fallback) {
		return mob.getAttributes().hasAttribute(attr) ? mob.getAttributeValue(attr) : fallback;
	}

	private static void add(ServerPlayer player, Holder<Attribute> attr, Identifier id, double amount, AttributeModifier.Operation op) {
		AttributeInstance inst = player.getAttribute(attr);
		if (inst == null || Math.abs(amount) < 1.0E-6) return;
		inst.addOrReplacePermanentModifier(new AttributeModifier(id, amount, op));
	}

	private static void setFlight(ServerPlayer player, boolean fly) {
		if (player.isCreative() || player.isSpectator()) return;
		if (player.getAbilities().mayfly == fly && (fly || !player.getAbilities().flying)) return;
		player.getAbilities().mayfly = fly;
		if (!fly) player.getAbilities().flying = false;
		player.onUpdateAbilities();
	}

	private static void hiddenEffect(ServerPlayer player, Holder<MobEffect> effect) {
		MobEffectInstance active = player.getEffect(effect);
		if (active == null || (!active.isVisible() && active.getDuration() < 300)) {
			player.addEffect(new MobEffectInstance(effect, 400, 0, true, false, false));
		}
	}

	private static void refreshEffects(ServerPlayer player, EntityType<?> type) {
		if (Forms.AQUATIC.contains(type)) {
			hiddenEffect(player, MobEffects.WATER_BREATHING);
			hiddenEffect(player, MobEffects.DOLPHINS_GRACE);
		}
		if (Forms.NIGHT_VISION.contains(type)) hiddenEffect(player, MobEffects.NIGHT_VISION);
		if (Forms.SLOW_FALL.contains(type)) hiddenEffect(player, MobEffects.SLOW_FALLING);
	}

	// ------------------------------------------------------------------ every tick

	public static void tick(ServerPlayer player) {
		EntityType<?> type = formOf(player);
		String want = type == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
		if (!want.equals(APPLIED.get(player))) applyForm(player, false);
		if (type == null || !player.isAlive() || player.isSpectator()) return;

		ServerLevel level = player.level();
		UUID uuid = player.getUUID();

		Extras.tick(player, type);
		if (player.tickCount % 20 == 0) {
			// mobs of the same kind that were already chasing us lose interest
			for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(32),
					m -> m.getTarget() == player && Camouflage.hides(m, player))) {
				mob.setTarget(null);
			}
			refreshEffects(player, type);
			setFlight(player, Forms.flies(type));
		}

		// creeper fuse
		Integer fuse = FUSE.get(uuid);
		if (fuse != null) {
			if (fuse <= 1) {
				FUSE.remove(uuid);
				explode(player);
				return;
			}
			FUSE.put(uuid, fuse - 1);
		}

		// undead burn in the sun
		if (Forms.burnsInSun(type) && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()
				&& !player.isInWaterOrRain() && !player.isInPowderSnow
				&& level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position())) {
			float br = player.getLightLevelDependentMagicValue();
			BlockPos eye = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
			if (br > 0.5F && player.getRandom().nextFloat() * 30.0F < (br - 0.4F) * 2.0F && level.canSeeSky(eye)) {
				player.igniteForSeconds(8.0F);
			}
		}

		// endermen, blazes and snow golems hate water
		if (Forms.WATER_HURTS.contains(type) && player.tickCount % 20 == 0 && player.isInWaterOrRain()) {
			player.hurtServer(level, player.damageSources().drown(), 1.0F);
		}

		// fish dry out on land
		if (Forms.DRIES_OUT.contains(type)) {
			if (player.isInWaterOrRain()) {
				DRY_TICKS.remove(uuid);
			} else {
				int dry = DRY_TICKS.merge(uuid, 1, Integer::sum);
				if (dry > 300 && dry % 20 == 0) player.hurtServer(level, player.damageSources().dryOut(), 1.0F);
				if (dry == 200) player.sendOverlayMessage(Component.literal("§bYou are drying out! Find water!"));
			}
		}
	}

	// ------------------------------------------------------------------ damage rules

	/** @return false if the damage should be cancelled. */
	public static boolean allowDamage(LivingEntity entity, DamageSource source) {
		if (source.getEntity() != null) Camouflage.onHurt(entity, source.getEntity());
		if (!(entity instanceof ServerPlayer player)) return true;
		if (source.is(DamageTypeTags.IS_EXPLOSION) && EXPLODING.contains(player.getUUID())) return false;
		EntityType<?> type = formOf(player);
		if (type == null) return true;
		if (type.fireImmune() && source.is(DamageTypeTags.IS_FIRE)) return false;
		if (Forms.AQUATIC.contains(type) && source.is(DamageTypeTags.IS_DROWNING)) return false;
		return true;
	}

	public static void onKill(LivingEntity victim, DamageSource source) {
		if (!(source.getEntity() instanceof ServerPlayer killer) || killer == victim || !killer.isAlive()) return;
		if (!canBecome(victim) || EXPLODING.contains(killer.getUUID())) return;
		if (formOf(killer) == victim.getType()) return;
		morph(killer, victim.getType(), true);
	}

	// ------------------------------------------------------------------ abilities

	public static void useAbility(ServerPlayer player) {
		EntityType<?> type = formOf(player);
		if (type == null || !player.isAlive() || player.isSpectator()) return;
		Ability ability = Forms.ability(type);
		if (ability == Ability.NONE) {
			player.sendOverlayMessage(Component.literal("§7This mob has no special ability."));
			return;
		}
		ServerLevel level = player.level();
		long now = level.getGameTime();
		if (COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L) > now || FUSE.containsKey(player.getUUID())) return;
		COOLDOWN_UNTIL.put(player.getUUID(), now + Forms.cooldown(ability));

		Vec3 look = player.getLookAngle();
		Vec3 eye = player.getEyePosition();
		Vec3 spawn = eye.add(look.scale(1.2));
		double px = player.getX(), py = player.getY(), pz = player.getZ();

		switch (ability) {
			case EXPLODE -> {
				FUSE.put(player.getUUID(), 30);
				level.playSound(null, px, py, pz, SoundEvents.CREEPER_PRIMED, SoundSource.PLAYERS, 1.0F, 0.5F);
				sendFx(player, "fuse");
			}
			case TELEPORT -> teleport(player);
			case SMALL_FIREBALL -> {
				for (int i = 0; i < 3; i++) {
					Vec3 dir = look.add(player.getRandom().triangle(0, 0.08), player.getRandom().triangle(0, 0.08), player.getRandom().triangle(0, 0.08));
					SmallFireball ball = new SmallFireball(level, player, dir.normalize());
					ball.setPos(spawn.x, spawn.y, spawn.z);
					level.addFreshEntity(ball);
				}
				level.playSound(null, px, py, pz, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case BIG_FIREBALL -> {
				LargeFireball ball = new LargeFireball(level, player, look, 2);
				ball.setPos(spawn.x, spawn.y, spawn.z);
				level.addFreshEntity(ball);
				level.playSound(null, px, py, pz, SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case WITHER_SKULL -> {
				WitherSkull skull = new WitherSkull(level, player, look);
				skull.setPos(spawn.x, spawn.y, spawn.z);
				level.addFreshEntity(skull);
				level.playSound(null, px, py, pz, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case DRAGON_BREATH -> {
				DragonFireball ball = new DragonFireball(level, player, look);
				Vec3 far = eye.add(look.scale(4));
				ball.setPos(far.x, far.y, far.z);
				level.addFreshEntity(ball);
				level.playSound(null, px, py, pz, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case SNOWBALL -> {
				Snowball ball = new Snowball(level, player, new ItemStack(Items.SNOWBALL));
				ball.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.6F, 1.0F);
				level.addFreshEntity(ball);
				level.playSound(null, px, py, pz, SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case ARROW -> {
				Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
				arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
				arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 3.0F, 1.0F);
				level.addFreshEntity(arrow);
				level.playSound(null, px, py, pz, SoundEvents.SKELETON_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case SONIC_BOOM -> sonicBoom(player, look, eye);
			case FANGS -> {
				float yaw = (float) Math.toRadians(player.getYRot() + 90.0F);
				Vec3 flat = new Vec3(look.x, 0, look.z);
				if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0, Math.cos(Math.toRadians(player.getYRot())));
				flat = flat.normalize();
				for (int i = 1; i <= 14; i++) {
					double fx = px + flat.x * i * 1.25, fz = pz + flat.z * i * 1.25;
					level.addFreshEntity(new EvokerFangs(level, fx, py, fz, yaw, i, player));
				}
				level.playSound(null, px, py, pz, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case WIND_CHARGE -> {
				WindCharge charge = new WindCharge(player, level, spawn.x, spawn.y, spawn.z);
				charge.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
				level.addFreshEntity(charge);
				level.playSound(null, px, py, pz, SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case TOSS -> {
				AABB box = player.getBoundingBox().inflate(2.5).move(look.x * 2, 0, look.z * 2);
				for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
					target.hurtServer(level, player.damageSources().playerAttack(player), 8.0F);
					target.setDeltaMovement(target.getDeltaMovement().add(look.x * 0.4, 1.1, look.z * 0.4));
					target.needsSync = true;
				}
				level.playSound(null, px, py, pz, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case RAM -> {
				Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
				player.setDeltaMovement(flat.x * 1.6, 0.25, flat.z * 1.6);
				player.needsSync = true;
				FUSE.remove(player.getUUID());
				RAMMING.put(player.getUUID(), 12);
				level.playSound(null, px, py, pz, SoundEvents.GOAT_PREPARE_RAM, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			case EAT_GRASS -> Extras.eatGrass(player);
			case INK -> Extras.ink(player);
			case LEVITATE -> Extras.levitate(player);
			case NONE -> {}
		}
	}

	private static final Map<UUID, Integer> RAMMING = new HashMap<>();

	/** Goat ram: hit whatever is in front of you while dashing. */
	public static void tickRam(ServerPlayer player) {
		Integer left = RAMMING.get(player.getUUID());
		if (left == null) return;
		if (left <= 0) {
			RAMMING.remove(player.getUUID());
			return;
		}
		RAMMING.put(player.getUUID(), left - 1);
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle();
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(0.6), e -> e != player && e.isAlive())) {
			target.hurtServer(level, player.damageSources().playerAttack(player), 6.0F);
			target.setDeltaMovement(look.x * 2.0, 0.6, look.z * 2.0);
			target.needsSync = true;
			level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.PLAYERS, 1.0F, 1.0F);
			RAMMING.remove(player.getUUID());
			break;
		}
	}

	private static void sendFx(ServerPlayer player, String kind) {
		Net.FxPayload payload = new Net.FxPayload(player.getId(), kind);
		ServerPlayNetworking.send(player, payload);
		for (ServerPlayer other : PlayerLookup.tracking(player)) {
			if (other != player) ServerPlayNetworking.send(other, payload);
		}
	}

	private static void explode(ServerPlayer player) {
		ServerLevel level = player.level();
		EXPLODING.add(player.getUUID());
		try {
			level.explode(player, player.getX(), player.getY(), player.getZ(), 3.0F, Level.ExplosionInteraction.MOB);
		} finally {
			EXPLODING.remove(player.getUUID());
		}
		morphRandom(player);
	}

	private static void teleport(ServerPlayer player) {
		HitResult hit = player.pick(64.0, 1.0F, false);
		if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
			player.sendOverlayMessage(Component.literal("§7Look at a block to teleport."));
			COOLDOWN_UNTIL.remove(player.getUUID());
			return;
		}
		ServerLevel level = player.level();
		BlockPos target = blockHit.getBlockPos().relative(blockHit.getDirection());
		BlockPos stand = null;
		for (int up = 0; up < 4 && stand == null; up++) {
			BlockPos p = target.above(up);
			if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
				stand = p;
			}
		}
		if (stand == null) {
			player.sendOverlayMessage(Component.literal("§7No room to teleport there."));
			COOLDOWN_UNTIL.remove(player.getUUID());
			return;
		}
		double ox = player.getX(), oy = player.getY(), oz = player.getZ();
		level.sendParticles(ParticleTypes.PORTAL, ox, oy + 1, oz, 60, 0.4, 0.9, 0.4, 0.5);
		level.playSound(null, ox, oy, oz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
		player.resetFallDistance();
		level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), 60, 0.4, 0.9, 0.4, 0.5);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	private static void sonicBoom(ServerPlayer player, Vec3 look, Vec3 eye) {
		ServerLevel level = player.level();
		Set<LivingEntity> hit = new HashSet<>();
		for (int i = 1; i <= 16; i++) {
			Vec3 p = eye.add(look.scale(i));
			level.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(1.0), e -> e != player && e.isAlive())) {
				if (hit.add(target)) {
					target.hurtServer(level, player.damageSources().sonicBoom(player), 10.0F);
					target.setDeltaMovement(target.getDeltaMovement().add(look.x * 2.5, 0.5, look.z * 2.5));
					target.needsSync = true;
				}
			}
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.0F, 1.0F);
	}

	public static void forget(UUID uuid) {
		Extras.forget(uuid);
		COOLDOWN_UNTIL.remove(uuid);
		FUSE.remove(uuid);
		DRY_TICKS.remove(uuid);
		RAMMING.remove(uuid);
	}
}
