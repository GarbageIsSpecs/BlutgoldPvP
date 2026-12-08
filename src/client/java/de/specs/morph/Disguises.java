package de.specs.morph;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;

import de.specs.morph.mixin.client.CreeperAccessor;
import de.specs.morph.mixin.client.WalkAnimationStateAccessor;

/**
 * Client side: for every morphed player we keep a fake mob that copies the player's movement.
 * When the world is drawn, that mob is drawn in place of the player.
 */
public final class Disguises {
	private Disguises() {}

	/** How long the "morphing" animation lasts, in ticks. */
	public static final int MORPH_TICKS = 18;

	private static final class Disguise {
		final EntityType<?> type;
		final LivingEntity mob;
		/** Ticks since the morph started, or -1 if no animation is running. */
		int morphAge = -1;
		/** Creeper fuse progress, or -1. */
		int fuse = -1;
		/** Run the mob's own client logic (animations)? Turned off if that ever crashes for this mob. */
		boolean tickable = true;
		boolean wasSwinging = false;

		Disguise(EntityType<?> type, LivingEntity mob) {
			this.type = type;
			this.mob = mob;
		}
	}

	private static final Map<Integer, Disguise> BY_PLAYER = new HashMap<>();
	/** The form we last saw on each player ("" = human), so we know when to play the animation. */
	private static final Map<Integer, String> LAST_FORM = new HashMap<>();

	public static void clear() {
		BY_PLAYER.clear();
		LAST_FORM.clear();
	}

	public static @Nullable EntityType<?> parse(@Nullable String id) {
		if (id == null || id.isEmpty()) return null;
		Identifier ident = Identifier.tryParse(id);
		return ident == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(ident).orElse(null);
	}

	public static @Nullable EntityType<?> formOf(Entity player) {
		return parse(player.getAttached(MorphMod.FORM));
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			clear();
			return;
		}
		Set<Integer> present = new HashSet<>();
		for (AbstractClientPlayer player : mc.level.players()) {
			int id = player.getId();
			present.add(id);
			String formId = player.getAttached(MorphMod.FORM);
			if (formId == null) formId = "";
			String before = LAST_FORM.put(id, formId);
			boolean changed = before != null && !before.equals(formId);
			EntityType<?> type = parse(formId);

			Disguise d = BY_PLAYER.get(id);
			if (type == null) {
				BY_PLAYER.remove(id);
				continue;
			}
			if (d == null || d.type != type) {
				LivingEntity mob = create(mc, type);
				if (mob == null) {
					BY_PLAYER.remove(id);
					continue;
				}
				d = new Disguise(type, mob);
				BY_PLAYER.put(id, d);
				copy(player, d, true);
			}
			if (changed) d.morphAge = 0;
			copy(player, d, false);
			// let Minecraft run the mob's own client logic: that drives all its animations
			// (bat wings, chicken flapping, bee wings, axolotl, frog, camel, ...)
			if (d.tickable) {
				try {
					d.mob.tick();
				} catch (Throwable t) {
					d.tickable = false;
				}
				copy(player, d, false); // put it back exactly where the player is
			}
			copyEquipment(player, d);

			if (d.morphAge >= 0) {
				if (d.morphAge < MORPH_TICKS) spiral(mc, player, d.morphAge);
				if (++d.morphAge > MORPH_TICKS) d.morphAge = -1;
			}
			if (d.fuse >= 0 && d.mob instanceof Creeper creeper) {
				CreeperAccessor acc = (CreeperAccessor) creeper;
				acc.morph$setOldSwell(acc.morph$getSwell());
				acc.morph$setSwell(Math.min(30, ++d.fuse));
				if (d.fuse >= 30) {
					d.fuse = -1;
				}
			} else if (d.mob instanceof Creeper creeper) {
				CreeperAccessor acc = (CreeperAccessor) creeper;
				acc.morph$setOldSwell(acc.morph$getSwell());
				acc.morph$setSwell(Math.max(0, acc.morph$getSwell() - 2));
			}
		}
		BY_PLAYER.keySet().removeIf(id -> !present.contains(id));
		for (Iterator<Integer> it = LAST_FORM.keySet().iterator(); it.hasNext();) {
			if (!present.contains(it.next())) it.remove();
		}
	}

	public static void onFx(Minecraft mc, int entityId, String kind) {
		Disguise d = BY_PLAYER.get(entityId);
		if (d == null) return;
		if (kind.equals("fuse")) d.fuse = 0;
	}

	private static int nextFakeId = -1_000_000;

	private static @Nullable LivingEntity create(Minecraft mc, EntityType<?> type) {
		try {
			Entity e = type.create(mc.level, EntitySpawnReason.LOAD);
			if (e instanceof LivingEntity mob) {
				// the fake mob is never added to the world, but renderers still ask for an id
				mob.setId(nextFakeId--);
				mob.setSilent(true);
				mob.setNoGravity(true);
				return mob;
			}
		} catch (Throwable ignored) {
			// can't show this mob, the player stays visible
		}
		return null;
	}

	/** Armour and held items show on the mob (zombies, skeletons, piglins, ... show armour; most mobs show held items). */
	private static void copyEquipment(AbstractClientPlayer player, Disguise d) {
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			if (slot == EquipmentSlot.BODY || slot == EquipmentSlot.SADDLE) continue;
			ItemStack want = player.getItemBySlot(slot);
			if (!ItemStack.matches(want, d.mob.getItemBySlot(slot))) d.mob.setItemSlot(slot, want.copy());
		}
		// arm swing when the player hits or uses something
		boolean swinging = player.isSwinging();
		LivingEntity.SwingDescription swing = player.getCurrentSwing();
		if (swinging && !d.wasSwinging && swing != null) d.mob.swing(swing.hand(), swing.animation(), false);
		d.wasSwinging = swinging;
	}

	/** Make the fake mob stand exactly where the player is and move like the player. */
	private static void copy(AbstractClientPlayer player, Disguise d, boolean snap) {
		LivingEntity mob = d.mob;
		mob.setPos(player.getX(), player.getY(), player.getZ());
		mob.xo = snap ? player.getX() : player.xo;
		mob.yo = snap ? player.getY() : player.yo;
		mob.zo = snap ? player.getZ() : player.zo;
		mob.xOld = snap ? player.getX() : player.xOld;
		mob.yOld = snap ? player.getY() : player.yOld;
		mob.zOld = snap ? player.getZ() : player.zOld;
		mob.setYRot(player.getYRot());
		mob.yRotO = player.yRotO;
		mob.setXRot(player.getXRot());
		mob.xRotO = player.xRotO;
		mob.yBodyRot = player.yBodyRot;
		mob.yBodyRotO = player.yBodyRotO;
		mob.yHeadRot = player.yHeadRot;
		mob.yHeadRotO = player.yHeadRotO;

		WalkAnimationStateAccessor from = (WalkAnimationStateAccessor) player.walkAnimation;
		WalkAnimationStateAccessor to = (WalkAnimationStateAccessor) mob.walkAnimation;
		to.morph$setSpeedOld(from.morph$getSpeedOld());
		to.morph$setSpeed(from.morph$getSpeed());
		to.morph$setPosition(from.morph$getPosition());

		mob.hurtTime = player.hurtTime;
		mob.hurtDuration = player.hurtDuration;
		mob.deathTime = player.deathTime;
		mob.tickCount = player.tickCount;
		mob.setOnGround(player.onGround());
		mob.setInvisible(player.isInvisible());
		mob.setSharedFlagOnFire(player.isOnFire());
		mob.setShiftKeyDown(player.isShiftKeyDown());
		mob.setSprinting(player.isSprinting());

		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player && !MorphClient.hideNames) {
			mob.setCustomName(player.getName());
			mob.setCustomNameVisible(!player.isShiftKeyDown());
		} else {
			mob.setCustomName(null);
			mob.setCustomNameVisible(false);
		}
	}

	private static void spiral(Minecraft mc, AbstractClientPlayer player, int age) {
		if (mc.level == null) return;
		double h = Math.max(0.5, player.getBbHeight());
		for (int i = 0; i < 3; i++) {
			double angle = (age * 3 + i) * 0.7 + i * (Math.PI * 2 / 3);
			double r = 0.4 + 0.6 * (1.0 - age / (double) MORPH_TICKS) * Math.max(1.0, player.getBbWidth());
			double y = player.getY() + h * ((age + i * 0.33) / MORPH_TICKS);
			mc.level.addParticle(ParticleTypes.END_ROD, player.getX() + Math.cos(angle) * r, y, player.getZ() + Math.sin(angle) * r, 0, 0.02, 0);
		}
	}

	/** The mob to draw instead of this entity, or null to draw the entity normally. */
	public static @Nullable LivingEntity forRender(Entity entity, float partialTicks) {
		if (!(entity instanceof AbstractClientPlayer player) || player.isSpectator()) return null;
		Disguise d = BY_PLAYER.get(player.getId());
		if (d == null) return null;
		LivingEntity mob = d.mob;

		// grow + spin while morphing
		float scale = 1.0F;
		float spin = 0.0F;
		if (d.morphAge >= 0) {
			float t = Mth.clamp((d.morphAge + partialTicks) / MORPH_TICKS, 0.0F, 1.0F);
			scale = easeOutBack(t);
			spin = (1.0F - t) * (1.0F - t) * 720.0F;
		}
		AttributeInstance scaleAttr = mob.getAttribute(Attributes.SCALE);
		if (scaleAttr != null) scaleAttr.setBaseValue(Math.max(0.02, scale));
		mob.yBodyRot = player.yBodyRot + spin;
		mob.yBodyRotO = player.yBodyRotO + spin;
		mob.yHeadRot = player.yHeadRot + spin;
		mob.yHeadRotO = player.yHeadRotO + spin;
		return mob;
	}

	private static float easeOutBack(float t) {
		float c1 = 1.70158F, c3 = c1 + 1.0F;
		float u = t - 1.0F;
		return 1.0F + c3 * u * u * u + c1 * u * u;
	}
}
