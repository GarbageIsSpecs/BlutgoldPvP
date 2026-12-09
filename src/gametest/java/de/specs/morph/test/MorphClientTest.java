package de.specs.morph.test;

import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import de.specs.morph.Disguises;
import de.specs.morph.Morphs;

/** Automatic test: kill mobs, morph, use abilities, take screenshots. */
public class MorphClientTest implements FabricClientGameTest {
	private static void log(String s) {
		System.out.println("MORPH-TEST " + s);
	}

	private static String state(TestSingleplayerContext sp) {
		return sp.getServer().computeOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			EntityType<?> t = Morphs.formOf(p);
			return "form=" + (t == null ? "human" : EntityType.getKey(t)) + " hp=" + p.getHealth() + "/" + p.getMaxHealth()
					+ " scale=" + p.getAttributeValue(Attributes.SCALE) + " speed=" + p.getAttributeValue(Attributes.MOVEMENT_SPEED)
					+ " dmg=" + p.getAttributeValue(Attributes.ATTACK_DAMAGE) + " mayfly=" + p.getAbilities().mayfly
					+ " pos=" + p.blockPosition().toShortString() + " alive=" + p.isAlive();
		});
	}

	private static void morph(ClientGameTestContext ctx, TestSingleplayerContext sp, String mob, String shot) {
		sp.getServer().runCommand("morph " + mob + " @a");
		ctx.waitTicks(30);
		log(mob + " -> " + state(sp) + " clientForm=" + ctx.computeOnClient(mc -> String.valueOf(Disguises.formOf(mc.player))));
		ctx.takeScreenshot(shot);
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("weather clear");
			sp.getServer().runCommand("gamerule advance_time false");
			sp.getServer().runCommand("gamerule doDaylightCycle false");
			sp.getServer().runCommand("difficulty peaceful");
			sp.getServer().runCommand("gamemode survival @a");
			int[] home = sp.getServer().computeOnServer(server -> {
				ServerPlayer pl = server.getPlayerList().getPlayers().get(0);
				return new int[] {pl.getBlockX(), pl.getBlockY(), pl.getBlockZ()};
			});
			sp.getServer().runCommand("tp @a " + home[0] + " " + home[1] + " " + home[2] + " 0 0");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(10);
			log("start " + state(sp));
			ctx.takeScreenshot("00_human");

			// --- kill a cow, become a cow
			sp.getServer().runCommand("difficulty normal");
			sp.getServer().runCommand("summon cow " + home[0] + " " + home[1] + " " + (home[2] + 3) + " {NoAI:1b}");
			ctx.waitTicks(5);
			sp.getServer().runOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), e -> e != p)) {
					e.hurtServer(p.level(), p.damageSources().playerAttack(p), 1000.0F);
				}
			});
			ctx.waitTicks(6);
			ctx.takeScreenshot("01_morphing");
			ctx.waitTicks(30);
			log("after kill " + state(sp));
			ctx.takeScreenshot("02_cow");

			morph(ctx, sp, "enderman", "03_enderman");
			sp.getServer().runCommand("tp @a " + home[0] + " " + home[1] + " " + home[2] + " 0 60");
			ctx.waitTicks(3);
			sp.getServer().runOnServer(server -> Morphs.useAbility(server.getPlayerList().getPlayers().get(0)));
			ctx.waitTicks(5);
			log("after teleport " + state(sp));
			sp.getServer().runCommand("tp @a " + home[0] + " " + home[1] + " " + home[2] + " 0 0");

			morph(ctx, sp, "iron_golem", "04_iron_golem");
			morph(ctx, sp, "parrot", "05_parrot");
			morph(ctx, sp, "chicken", "06_chicken");
			morph(ctx, sp, "spider", "07_spider");
			morph(ctx, sp, "ghast", "08_ghast");
			morph(ctx, sp, "warden", "09_warden");
			morph(ctx, sp, "ender_dragon", "10_dragon");

			// --- creeper: explode, then become a random mob
			morph(ctx, sp, "creeper", "11_creeper");
			sp.getServer().runOnServer(server -> Morphs.useAbility(server.getPlayerList().getPlayers().get(0)));
			ctx.waitTicks(22);
			ctx.takeScreenshot("12_creeper_fuse");
			ctx.waitTicks(30);
			log("after explosion " + state(sp));
			ctx.takeScreenshot("13_after_explosion");

			// --- die and respawn as the same mob
			sp.getServer().runCommand("morph zombie @a");
			ctx.waitTicks(10);
			sp.getServer().runCommand("kill @a");
			ctx.waitTicks(30);
			ctx.runOnClient(mc -> {
				if (mc.player != null) mc.player.respawn();
				mc.gui.setScreen(null);
			});
			ctx.waitTicks(40);
			log("after respawn " + state(sp));
			ctx.takeScreenshot("14_respawned");

			sp.getServer().runCommand("unmorph @a");
			ctx.waitTicks(10);
			log("after unmorph " + state(sp));
			ctx.takeScreenshot("15_human_again");
			// animations: bat wings flap (two frames)
			sp.getServer().runCommand("effect give @a minecraft:fire_resistance infinite 0 true");
			sp.getServer().runCommand("tp @a " + home[0] + " " + (home[1] + 1) + " " + home[2] + " 0 0");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).clearFire());
			sp.getServer().runCommand("morph bat @a");
			ctx.waitTicks(40);
			ctx.takeScreenshot("20_bat_a");
			ctx.waitTicks(3);
			ctx.takeScreenshot("20_bat_b");
			morph(ctx, sp, "bee", "21_bee");
			morph(ctx, sp, "axolotl", "22_axolotl");

			// armour + held item on a humanoid mob
			sp.getServer().runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
			sp.getServer().runCommand("item replace entity @a armor.chest with minecraft:golden_chestplate");
			sp.getServer().runCommand("item replace entity @a armor.legs with minecraft:iron_leggings");
			sp.getServer().runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
			sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
			morph(ctx, sp, "zombie", "23_zombie_armor");
			morph(ctx, sp, "skeleton", "24_skeleton_armor");
			morph(ctx, sp, "piglin", "25_piglin_armor");
			morph(ctx, sp, "villager", "26_villager_item");
			morph(ctx, sp, "enderman", "27_enderman_item");
			ctx.waitTicks(60);
			ctx.takeScreenshot("27b_enderman_armor");
			sp.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 -40");
			ctx.waitTicks(10);
			ctx.takeScreenshot("27c_enderman_full");
			sp.getServer().runCommand("clear @a");

			// villager trades can be created
			log("villager trades=" + sp.getServer().computeOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				net.minecraft.world.entity.npc.villager.Villager v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
				v.setVillagerData(v.getVillagerData().withProfession(p.level().registryAccess(), net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN).withLevel(1));
				v.setPos(p.getX(), p.getY(), p.getZ());
				return String.valueOf(v.getOffers().size());
			}));

			// sheep eats grass
			sp.getServer().runCommand("setblock " + home[0] + " " + (home[1] - 1) + " " + (home[2] + 6) + " minecraft:grass_block");
			sp.getServer().runCommand("tp @a " + home[0] + ".5 " + home[1] + " " + (home[2] + 6) + ".5");
			sp.getServer().runCommand("morph sheep @a");
			ctx.waitTicks(10);
			sp.getServer().runOnServer(server -> Morphs.useAbility(server.getPlayerList().getPlayers().get(0)));
			ctx.waitTicks(5);
			log("sheep ate grass: block below=" + sp.getServer().computeOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				return p.level().getBlockState(p.blockPosition().below()).getBlock().toString();
			}));
			sp.getServer().runCommand("unmorph @a");
			ctx.waitTicks(5);

			// camouflage: zombies ignore a zombie player until it hits one
			sp.getServer().runCommand("difficulty normal");
			sp.getServer().runCommand("time set midnight");
			sp.getServer().runCommand("morph zombie @a");
			sp.getServer().runCommand("execute as @a at @s run summon zombie ~4 ~ ~ {PersistenceRequired:1b}");
			sp.getServer().runCommand("execute as @a at @s run summon husk ~-4 ~ ~ {PersistenceRequired:1b}");
			sp.getServer().runCommand("execute as @a at @s run summon skeleton ~ ~ ~6 {PersistenceRequired:1b}");
			ctx.waitTicks(100);
			log("camouflage before hit: " + sp.getServer().computeOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				StringBuilder b = new StringBuilder();
				for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(12))) {
					b.append(net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath()).append("->").append(m.getTarget() == p ? "PLAYER" : "none").append(" ");
				}
				return b.toString();
			}));
			sp.getServer().runOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, p.getBoundingBox().inflate(12),
						z -> z.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE)) {
					m.hurtServer(p.level(), p.damageSources().playerAttack(p), 1.0F);
					break;
				}
			});
			ctx.waitTicks(20);
			log("camouflage after hit: " + sp.getServer().computeOnServer(server -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				StringBuilder b = new StringBuilder();
				for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(12))) {
					b.append(net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath()).append("->").append(m.getTarget() == p ? "PLAYER" : "none").append(" ");
				}
				return b.toString();
			}));
			sp.getServer().runCommand("kill @e[type=!player]");
			sp.getServer().runCommand("unmorph @a");
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("difficulty peaceful");
			ctx.waitTicks(5);

			// Hide Names menu
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
			ctx.waitTicks(10);
			ctx.takeScreenshot("16_pause_menu");
			ctx.runOnClient(mc -> mc.gui.setScreen(new de.specs.morph.MorphScreen(mc.gui.screen())));
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new de.specs.morph.Net.HideNamesPayload(true)));
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> mc.gui.setScreen(new de.specs.morph.MorphScreen(new net.minecraft.client.gui.screens.PauseScreen(true))));
			ctx.waitTicks(5);
			ctx.takeScreenshot("17_morph_menu");
			log("hideNames server=" + sp.getServer().computeOnServer(server -> de.specs.morph.MorphMod.hideNames)
					+ " client=" + ctx.computeOnClient(mc -> de.specs.morph.MorphClient.hideNames));
			ctx.runOnClient(mc -> mc.gui.setScreen(null));

			// the maps
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			sp.getServer().runCommand("effect give @a minecraft:fire_resistance infinite 0 true");
			sp.getServer().runCommand("effect give @a minecraft:resistance infinite 255 true");
			sp.getServer().runCommand("effect give @a minecraft:regeneration infinite 255 true");
			String[] maps = {"FARM", "AQUARIUM", "VILLAGE", "FOREST"};
			for (int mi = 0; mi < maps.length; mi++) {
				String map = maps[mi];
				int mx = 30000 + mi * 256;
				ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new de.specs.morph.Net.MapPayload(map)));
				ctx.waitTicks(80);
				sp.getConnection().waitForChunksRender();
				log("map " + map + " " + state(sp) + " mobs=" + sp.getServer().computeOnServer(server -> {
					ServerPlayer p = server.getPlayerList().getPlayers().get(0);
					return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(80), e -> e != p).size();
				}));
				ctx.takeScreenshot("18_map_" + map.toLowerCase());
				sp.getServer().runCommand("gamemode spectator @a");
				sp.getServer().runCommand("tp @a " + (mx - 8) + " " + (230 + 26) + " " + (30000 - 8) + " -45 32");
				ctx.waitTicks(40);
				sp.getConnection().waitForChunksRender();
				ctx.takeScreenshot("19_map_" + map.toLowerCase() + "_above");
				sp.getServer().runCommand("tp @a " + (mx + 72) + " " + (230 + 20) + " " + (30000 + 72) + " 135 25");
				ctx.waitTicks(30);
				sp.getConnection().waitForChunksRender();
				ctx.takeScreenshot("19_map_" + map.toLowerCase() + "_above2");
				if (map.equals("AQUARIUM")) {
					sp.getServer().runCommand("tp @a " + (mx + 20) + " " + (230 + 1) + " " + (30000 + 31) + " -90 -10");
					ctx.waitTicks(30);
					ctx.takeScreenshot("19_map_aquarium_tunnel");
					sp.getServer().runCommand("tp @a " + (mx + 3) + " " + (230 + 4) + " " + (30000 + 12) + " -60 5");
					ctx.waitTicks(30);
					ctx.takeScreenshot("19_map_aquarium_glass");
				}
				sp.getServer().runCommand("gamemode survival @a");
			}
			ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new de.specs.morph.Net.MapPayload("leave")));
			ctx.waitTicks(40);
			log("after leave " + state(sp));
			log("done");
		}
	}
}
