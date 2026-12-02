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
		int y = this.height / 2 - 70;
		this.addRenderableWidget(Button.builder(label(), b -> {
			boolean hide = !MorphClient.hideNames;
			MorphClient.hideNames = hide; // show it right away, the server confirms it
			if (ClientPlayNetworking.canSend(Net.HideNamesPayload.TYPE)) {
				ClientPlayNetworking.send(new Net.HideNamesPayload(hide));
			}
			b.setMessage(label());
		}).bounds(x, y, w, h).build());

		// hide & seek maps
		int half = (w - 4) / 2;
		int my = y + 44;
		Maps.GameMap[] maps = Maps.GameMap.values();
		for (int i = 0; i < maps.length; i++) {
			Maps.GameMap map = maps[i];
			int bx = x + (i % 2) * (half + 4);
			int by = my + (i / 2) * (h + 4);
			this.addRenderableWidget(Button.builder(Component.literal(map.label), b -> sendMap(map.name())).bounds(bx, by, half, h).build());
		}
		int after = my + ((maps.length + 1) / 2) * (h + 4);
		this.addRenderableWidget(Button.builder(Component.literal("Back to world"), b -> sendMap("leave")).bounds(x, after, w, h).build());
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose()).bounds(x, after + 34, w, h).build());
	}

	private void sendMap(String id) {
		if (ClientPlayNetworking.canSend(Net.MapPayload.TYPE)) ClientPlayNetworking.send(new Net.MapPayload(id));
		this.minecraft.gui.setScreen(null);
	}

	private static Component label() {
		return Component.literal("Hide Names: " + (MorphClient.hideNames ? "§aON" : "§cOFF"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.width / 2 - this.font.width(this.title) / 2, this.height / 2 - 98, 0xFFFFAA00);
		Component hint = Component.literal("Hides the name tags of all players, for everyone with the mod.");
		graphics.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, this.height / 2 - 84, 0xFFAAAAAA);
		Component maps = Component.literal("Hide & Seek maps (takes everyone there):");
		graphics.text(this.font, maps, this.width / 2 - this.font.width(maps) / 2, this.height / 2 - 38, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
