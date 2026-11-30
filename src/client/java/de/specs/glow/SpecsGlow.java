package de.specs.glow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLScancode;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;

public class SpecsGlow implements ClientModInitializer {
	public static final String MOD_ID = "specsglow";

	public enum Mode {
		OFF("Off", null),
		GLOW("Glow", Identifier.fromNamespaceAndPath(MOD_ID, "glow")),
		GLOW_MOTION("Glow + Motion Blur", Identifier.fromNamespaceAndPath(MOD_ID, "glow_motion"));

		final String label;
		final @Nullable Identifier effect;

		Mode(String label, @Nullable Identifier effect) {
			this.label = label;
			this.effect = effect;
		}
	}

	private static Mode mode = Mode.GLOW;
	private static KeyMapping keyToggle;

	public static @Nullable Identifier currentEffect() {
		return mode.effect;
	}

	public static void setMode(Mode newMode) {
		mode = newMode;
		save();
	}

	@Override
	public void onInitializeClient() {
		load();
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		keyToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.specsglow.toggle", InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_O, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (keyToggle.consumeClick()) {
				Mode[] all = Mode.values();
				setMode(all[(mode.ordinal() + 1) % all.length]);
				if (mc.player != null) mc.player.sendOverlayMessage(Component.literal("§6Specs Glow: §f" + mode.label));
			}
		});
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("specsglow.txt");
	}

	private static void load() {
		try {
			if (Files.exists(file())) mode = Mode.valueOf(Files.readString(file()).trim());
		} catch (IOException | IllegalArgumentException ignored) {
			mode = Mode.GLOW;
		}
	}

	private static void save() {
		try {
			Files.writeString(file(), mode.name());
		} catch (IOException ignored) {
			// not important
		}
	}
}
