package de.specs.morph;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Small mob features: sheep eat grass, cows can be milked, chickens lay eggs, villagers trade, ... */
public final class Extras {
	private Extras() {}

	private static final Map<UUID, Long> NEXT_EGG = new HashMap<>();
	/** A hidden villager per villager-player that holds their trades. */
	private static final Map<UUID, Villager> TRADERS = new HashMap<>();

	private static final List<ResourceKey<VillagerProfession>> PROFESSIONS = List.of(
			VillagerProfession.ARMORER, VillagerProfession.BUTCHER, VillagerProfession.CARTOGRAPHER, VillagerProfession.CLERIC,
			VillagerProfession.FARMER, VillagerProfession.FISHERMAN, VillagerProfession.FLETCHER, VillagerProfession.LEATHERWORKER,
			VillagerProfession.LIBRARIAN, VillagerProfession.MASON, VillagerProfession.SHEPHERD, VillagerProfession.TOOLSMITH,
			VillagerProfession.WEAPONSMITH);

	// ------------------------------------------------------------------ every tick

	public static void tick(ServerPlayer player, EntityType<?> type) {
		ServerLevel level = player.level();
		// chickens lay an egg every 5–10 minutes
		if (type == EntityTypes.CHICKEN) {
			long now = level.getGameTime();
			long next = NEXT_EGG.computeIfAbsent(player.getUUID(), u -> now + 6000 + player.getRandom().nextInt(6000));
			if (now >= next) {
				NEXT_EGG.put(player.getUUID(), now + 6000 + player.getRandom().nextInt(6000));
				level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.3, player.getZ(), new ItemStack(Items.EGG)));
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F,
						(player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.2F + 1.0F);
			}
		} else {
			NEXT_EGG.remove(player.getUUID());
		}
		// snow golems leave a snow trail
		if (type == EntityTypes.SNOW_GOLEM && player.onGround()) {
			BlockPos at = player.blockPosition();
			BlockState snow = Blocks.SNOW.defaultBlockState();
			if (level.getBlockState(at).isAir() && snow.canSurvive(level, at)) level.setBlock(at, snow, Block.UPDATE_ALL);
		}
	}

	public static void forget(UUID uuid) {
		NEXT_EGG.remove(uuid);
		TRADERS.remove(uuid);
	}

	// ------------------------------------------------------------------ abilities (key R)

	/** Sheep: eat the grass you stand on, heal a bit. */
	public static void eatGrass(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos feet = player.blockPosition();
		BlockPos below = feet.below();
		BlockState atFeet = level.getBlockState(feet);
		if (atFeet.is(Blocks.SHORT_GRASS) || atFeet.is(Blocks.FERN)) {
			level.destroyBlock(feet, false);
		} else if (level.getBlockState(below).is(Blocks.GRASS_BLOCK)) {
			level.levelEvent(null, 2001, below, Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
			level.setBlock(below, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
		} else {
			player.sendOverlayMessage(Component.literal("§7Stand on grass to eat it."));
			return;
		}
		player.heal(2.0F);
		player.getFoodData().eat(2, 0.3F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** Squid: ink cloud that blinds everything around. */
	public static void ink(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 c = player.position().add(0, player.getBbHeight() / 2, 0);
		level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 80, 1.2, 1.0, 1.2, 0.05);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.SQUID_SQUIRT, SoundSource.PLAYERS, 1.0F, 1.0F);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5), e -> e != player && e.isAlive())) {
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
		}
	}

	/** Shulker: whatever you look at floats up. */
	public static void levitate(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		for (int i = 1; i <= 24; i++) {
			Vec3 p = eye.add(look.scale(i));
			List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(0.6), e -> e != player && e.isAlive());
			if (!hits.isEmpty()) {
				LivingEntity target = hits.get(0);
				target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 1));
				level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
				return;
			}
			if (!level.getBlockState(BlockPos.containing(p)).getCollisionShape(level, BlockPos.containing(p)).isEmpty()) break;
		}
		player.sendOverlayMessage(Component.literal("§7Look at a mob or player."));
	}

	// ------------------------------------------------------------------ others right-clicking a morphed player

	public static InteractionResult interact(Player clicker, InteractionHand hand, Entity target) {
		if (!(clicker instanceof ServerPlayer player) || !(target instanceof ServerPlayer morphed) || player == morphed) return InteractionResult.PASS;
		EntityType<?> type = Morphs.formOf(morphed);
		if (type == null) return InteractionResult.PASS;
		ServerLevel level = player.level();
		ItemStack held = player.getItemInHand(hand);

		// milk a cow / mooshroom, stew from a mooshroom
		if ((type == EntityTypes.COW || type == EntityTypes.MOOSHROOM) && held.is(Items.BUCKET)) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.MILK_BUCKET)));
			level.playSound(null, morphed.getX(), morphed.getY(), morphed.getZ(), SoundEvents.COW_MILK, SoundSource.PLAYERS, 1.0F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		if (type == EntityTypes.MOOSHROOM && held.is(Items.BOWL)) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.MUSHROOM_STEW)));
			level.playSound(null, morphed.getX(), morphed.getY(), morphed.getZ(), SoundEvents.MOOSHROOM_MILK, SoundSource.PLAYERS, 1.0F, 1.0F);
			return InteractionResult.SUCCESS;
		}

		// trade with a villager player
		if (type == EntityTypes.VILLAGER) {
			Villager trader = TRADERS.computeIfAbsent(morphed.getUUID(), u -> {
				Villager v = EntityTypes.VILLAGER.create(level, EntitySpawnReason.LOAD);
				if (v == null) return null;
				ResourceKey<VillagerProfession> job = PROFESSIONS.get(morphed.getRandom().nextInt(PROFESSIONS.size()));
				v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess(), job).withLevel(1));
				return v;
			});
			if (trader == null) return InteractionResult.PASS;
			if (trader.level() != level) {
				TRADERS.remove(morphed.getUUID());
				return InteractionResult.PASS;
			}
			trader.setPos(morphed.getX(), morphed.getY(), morphed.getZ());
			if (trader.getOffers().isEmpty()) return InteractionResult.PASS;
			trader.setTradingPlayer(player);
			trader.openTradingScreen(player, morphed.getName(), 1);
			level.playSound(null, morphed.getX(), morphed.getY(), morphed.getZ(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
