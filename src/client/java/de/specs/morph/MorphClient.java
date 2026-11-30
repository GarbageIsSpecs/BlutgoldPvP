package de.specs.morph;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLScancode;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class MorphClient implements ClientModInitializer {
	private static KeyMapping keyAbility;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, "main"));
		keyAbility = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.morphchallenge.ability", InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_R, category));

		ClientPlayNetworking.registerGlobalReceiver(Net.FxPayload.TYPE, (payload, context) -> Disguises.onFx(context.client(), payload.entityId(), payload.kind()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Disguises.clear());

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (keyAbility.consumeClick()) {
				if (mc.player != null && Disguises.formOf(mc.player) != null) {
					ClientPlayNetworking.send(new Net.AbilityPayload(0));
				}
			}
			Disguises.tick(mc);
			climb(mc);
		});
	}

	/** Spiders walk up walls. */
	private static void climb(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || player.getAbilities().flying) return;
		EntityType<?> type = Disguises.formOf(player);
		if (type == null || !Forms.CLIMBS.contains(type) || !player.horizontalCollision) return;
		Vec3 v = player.getDeltaMovement();
		if (player.isShiftKeyDown()) {
			player.setDeltaMovement(v.x, Math.max(v.y, 0.0), v.z);
		} else {
			player.setDeltaMovement(v.x, 0.22, v.z);
		}
		player.resetFallDistance();
	}
}
