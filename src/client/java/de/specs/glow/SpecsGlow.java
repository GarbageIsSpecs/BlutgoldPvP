package de.specs.glow;

import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLScancode;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

public class SpecsGlow implements ClientModInitializer {
	public static final String MOD_ID = "specsglow";

	public enum Mode {
		OFF("Off", null),
		GLOW("Glow", Identifier.fromNamespaceAndPath(MOD_ID, "glow")),
		GLOW_MOTION("Glow + Motion Blur", Identifier.fromNamespaceAndPath(MOD_ID, "glow_motion"));

		public final String label;
		final @Nullable Identifier effect;

		Mode(String label, @Nullable Identifier effect) {
			this.label = label;
			this.effect = effect;
		}
	}

	private static KeyMapping keyToggle;

	public static @Nullable Identifier currentEffect() {
		return GlowSettings.mode.effect;
	}

	public static void setMode(Mode newMode) {
		GlowSettings.mode = newMode;
		GlowSettings.save();
	}

	@Override
	public void onInitializeClient() {
		GlowSettings.load();
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		keyToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.specsglow.toggle", InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_O, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (keyToggle.consumeClick()) {
				Mode[] all = Mode.values();
				setMode(all[(GlowSettings.mode.ordinal() + 1) % all.length]);
				if (mc.player != null) mc.player.sendOverlayMessage(Component.literal("§6Specs Glow: §f" + GlowSettings.mode.label));
			}
		});

		// "Specs Glow" button in the pause menu (Escape)
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("✦ Specs Glow"), b -> client.gui.setScreen(new GlowSettingsScreen(screen)))
						.bounds(6, 6, 90, 20).build());
			}
		});
	}

}
