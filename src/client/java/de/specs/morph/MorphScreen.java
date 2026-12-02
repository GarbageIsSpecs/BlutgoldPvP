package de.specs.morph;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Small menu from the pause screen: Hide Names on/off (for everyone on the server). */
public class MorphScreen extends Screen {
	private final Screen parent;

	public MorphScreen(Screen parent) {
		super(Component.literal("Morph"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int w = 200, h = 20;
		int x = this.width / 2 - w / 2;
		int y = this.height / 2 - 30;
		this.addRenderableWidget(Button.builder(label(), b -> {
			boolean hide = !MorphClient.hideNames;
			MorphClient.hideNames = hide; // show it right away, the server confirms it
			if (ClientPlayNetworking.canSend(Net.HideNamesPayload.TYPE)) {
				ClientPlayNetworking.send(new Net.HideNamesPayload(hide));
			}
			b.setMessage(label());
		}).bounds(x, y, w, h).build());
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose()).bounds(x, y + 34, w, h).build());
	}

	private static Component label() {
		return Component.literal("Hide Names: " + (MorphClient.hideNames ? "§aON" : "§cOFF"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.width / 2 - this.font.width(this.title) / 2, this.height / 2 - 60, 0xFFFFAA00);
		Component hint = Component.literal("Hides the name tags of all players, for everyone with the mod.");
		graphics.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, this.height / 2 - 44, 0xFFAAAAAA);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
