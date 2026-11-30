package de.specs.glow.test;

import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import de.specs.glow.SpecsGlow;

/** Builds a little scene and takes screenshots with the effect off and on. */
public class GlowClientTest implements FabricClientGameTest {
	private static void log(String s) {
		System.out.println("GLOW-TEST " + s);
	}

	private static void fps(ClientGameTestContext ctx, String label) {
		ctx.waitTicks(60);
		log(label + " fps=" + ctx.computeOnClient(mc -> mc.getFps()));
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("weather clear");
			sp.getServer().runCommand("gamerule advance_time false");
			sp.getServer().runCommand("difficulty peaceful");
			int[] h = sp.getServer().computeOnServer(server -> {
				ServerPlayer pl = server.getPlayerList().getPlayers().get(0);
				return new int[] {pl.getBlockX(), pl.getBlockY(), pl.getBlockZ()};
			});
			int x = h[0], y = h[1], z = h[2];
			String[] build = {
					"fill " + (x - 3) + " " + y + " " + (z + 4) + " " + (x + 3) + " " + (y + 3) + " " + (z + 9) + " cobblestone hollow",
					"fill " + (x - 3) + " " + (y + 4) + " " + (z + 4) + " " + (x + 3) + " " + (y + 4) + " " + (z + 9) + " oak_planks",
					"fill " + (x - 2) + " " + (y - 1) + " " + (z + 5) + " " + (x + 2) + " " + (y - 1) + " " + (z + 8) + " oak_planks",
					"setblock " + x + " " + y + " " + (z + 4) + " oak_door[facing=north,half=lower]",
					"setblock " + x + " " + (y + 1) + " " + (z + 4) + " oak_door[facing=north,half=upper]",
					"setblock " + (x - 1) + " " + (y + 2) + " " + (z + 3) + " wall_torch[facing=north]",
					"setblock " + (x + 1) + " " + (y + 2) + " " + (z + 3) + " wall_torch[facing=north]",
					"setblock " + (x + 2) + " " + (y + 1) + " " + (z + 4) + " glass_pane",
					"setblock " + (x - 2) + " " + (y + 1) + " " + (z + 4) + " glass_pane",
					"fill " + (x + 4) + " " + y + " " + (z + 3) + " " + (x + 4) + " " + (y + 3) + " " + (z + 3) + " ladder[facing=north]",
					"fill " + (x + 4) + " " + y + " " + (z + 4) + " " + (x + 4) + " " + (y + 3) + " " + (z + 4) + " stone_bricks",
					"place feature minecraft:oak " + (x - 6) + " " + y + " " + (z + 5),
					"place feature minecraft:birch " + (x + 7) + " " + y + " " + (z + 7),
					"fill " + (x - 6) + " " + y + " " + z + " " + (x - 4) + " " + y + " " + (z + 2) + " grass_block",
					"setblock " + (x + 2) + " " + y + " " + (z + 1) + " chest[facing=north]",
					"setblock " + (x - 2) + " " + y + " " + (z + 1) + " lantern",
					"setblock " + (x - 1) + " " + y + " " + (z + 2) + " blue_wool",
					"setblock " + (x + 1) + " " + y + " " + (z + 2) + " light_blue_concrete",
					"setblock " + (x - 1) + " " + (y + 1) + " " + (z + 2) + " red_wool",
			};
			for (String cmd : build) sp.getServer().runCommand(cmd);
			sp.getServer().runCommand("tp @a " + (x + 0.5) + " " + y + " " + (z - 2.5) + " 0 12");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			ctx.waitTicks(40);
			sp.getConnection().waitForChunksRender();

			ctx.runOnClient(mc -> SpecsGlow.setMode(SpecsGlow.Mode.OFF));
			fps(ctx, "off");
			ctx.takeScreenshot("00_off");

			ctx.runOnClient(mc -> SpecsGlow.setMode(SpecsGlow.Mode.GLOW));
			fps(ctx, "glow");
			ctx.takeScreenshot("01_glow");

			sp.getServer().runCommand("tp @a " + (x + 5.5) + " " + y + " " + (z + 1.5) + " 20 -25");
			ctx.waitTicks(20);
			ctx.takeScreenshot("02_glow_ladder");
			ctx.runOnClient(mc -> SpecsGlow.setMode(SpecsGlow.Mode.OFF));
			ctx.waitTicks(5);
			ctx.takeScreenshot("03_off_ladder");

			// mobs and the player in third person
			sp.getServer().runCommand("summon cow " + (x - 2) + " " + y + " " + (z + 1) + " {NoAI:1b,Rotation:[150f,0f]}");
			sp.getServer().runCommand("summon villager " + (x + 2) + " " + y + " " + (z + 2) + " {NoAI:1b,Rotation:[180f,0f]}");
			sp.getServer().runCommand("tp @a " + (x + 0.5) + " " + y + " " + (z - 1.5) + " 0 10");
			ctx.runOnClient(mc -> {
				SpecsGlow.setMode(SpecsGlow.Mode.GLOW);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("05_glow_thirdperson");
			ctx.runOnClient(mc -> SpecsGlow.setMode(SpecsGlow.Mode.OFF));
			ctx.waitTicks(5);
			ctx.takeScreenshot("06_off_thirdperson");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			sp.getServer().runCommand("tp @a " + (x + 0.5) + " " + y + " " + (z - 2.5) + " 0 12");
			ctx.runOnClient(mc -> SpecsGlow.setMode(SpecsGlow.Mode.GLOW_MOTION));
			fps(ctx, "glow_motion");
			for (int i = 0; i < 6; i++) {
				ctx.runOnClient(mc -> {
					if (mc.player != null) mc.player.setYRot(mc.player.getYRot() + 7.0F);
				});
				ctx.waitTick();
			}
			ctx.takeScreenshot("04_motion_turning");
			ctx.runOnClient(mc -> SpecsGlow.setMode(SpecsGlow.Mode.GLOW));
			ctx.waitTicks(10);

			// settings change live: compare zero vs very strong at the same view
			sp.getServer().runCommand("tp @a " + (x + 0.5) + " " + y + " " + (z - 2.5) + " 0 12");
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> {
				de.specs.glow.GlowSettings.edge = 0.0F;
				de.specs.glow.GlowSettings.glow = 0.0F;
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("07a_zero_settings");
			ctx.runOnClient(mc -> {
				de.specs.glow.GlowSettings.edge = 2.0F;
				de.specs.glow.GlowSettings.glow = 1.5F;
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("07_strong_settings");
			ctx.runOnClient(mc -> de.specs.glow.GlowSettings.reset());

			// pause menu button + settings screen
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
			ctx.waitTicks(10);
			ctx.takeScreenshot("08_pause_menu");
			log("pause widgets=" + ctx.computeOnClient(mc -> String.valueOf(net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(mc.gui.screen()).stream().map(w -> w.getMessage().getString()).toList())));
			ctx.runOnClient(mc -> mc.gui.setScreen(new de.specs.glow.GlowSettingsScreen(mc.gui.screen())));
			ctx.waitTicks(10);
			ctx.takeScreenshot("09_settings_screen");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			log("done");
		}
	}
}
