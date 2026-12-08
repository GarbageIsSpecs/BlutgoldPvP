package de.specs.morph;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLScancode;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

public class MorphClient implements ClientModInitializer {
	private static KeyMapping keyAbility;

	/** Hide Names is on (set by the server, for everyone). */
	public static boolean hideNames = false;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, "main"));
		keyAbility = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.morphchallenge.ability", InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_R, category));

		// Endermen use a humanoid model but normally can't wear armour: give them the armour layer,
		// so an Enderman player shows the armour they wear.
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof EndermanRenderer enderman) {
				helper.register(new HumanoidArmorLayer<>(enderman,
						ArmorModelSet.<HumanoidModel<EndermanRenderState>>bake(ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), HumanoidModel::new),
						context.getEquipmentRenderer()));
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(Net.FxPayload.TYPE, (payload, context) -> Disguises.onFx(context.client(), payload.entityId(), payload.kind()));
		ClientPlayNetworking.registerGlobalReceiver(Net.HideNamesPayload.TYPE, (payload, context) -> hideNames = payload.hide());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			Disguises.clear();
			hideNames = false;
		});

		// "Morph" button at the top right of the pause menu (Escape)
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("Morph"), b -> client.gui.setScreen(new MorphScreen(screen)))
						.bounds(width - 66, 6, 60, 20).build());
			}
		});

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
