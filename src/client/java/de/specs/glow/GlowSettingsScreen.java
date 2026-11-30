package de.specs.glow;

import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The settings menu, opened from the pause menu. Changes show up live. */
public class GlowSettingsScreen extends Screen {
	private final Screen parent;

	public GlowSettingsScreen(Screen parent) {
		super(Component.literal("Specs Glow"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int w = 150, h = 20, gap = 4;
		int left = this.width / 2 - w - gap / 2;
		int right = this.width / 2 + gap / 2;
		int y = 40;

		this.addRenderableWidget(Button.builder(modeLabel(), b -> {
			SpecsGlow.Mode[] all = SpecsGlow.Mode.values();
			GlowSettings.mode = all[(GlowSettings.mode.ordinal() + 1) % all.length];
			b.setMessage(modeLabel());
		}).bounds(this.width / 2 - w / 2, y, w, h).build());
		y += h + gap * 2;

		this.addRenderableWidget(new Slider(left, y, w, h, "Edge Glow", 0, 2, () -> GlowSettings.edge, v -> GlowSettings.edge = v));
		this.addRenderableWidget(new Slider(right, y, w, h, "Soft Glow", 0, 1.5F, () -> GlowSettings.glow, v -> GlowSettings.glow = v));
		y += h + gap;
		this.addRenderableWidget(new Slider(left, y, w, h, "Glow Colour", 0, 3, () -> GlowSettings.glowColor, v -> GlowSettings.glowColor = v));
		this.addRenderableWidget(new Slider(right, y, w, h, "HDR Contrast", 0, 1, () -> GlowSettings.contrast, v -> GlowSettings.contrast = v));
		y += h + gap;
		this.addRenderableWidget(new Slider(left, y, w, h, "Brightness", 0.7F, 1.4F, () -> GlowSettings.brightness, v -> GlowSettings.brightness = v));
		this.addRenderableWidget(new Slider(right, y, w, h, "Colour", 0.5F, 2, () -> GlowSettings.saturation, v -> GlowSettings.saturation = v));
		y += h + gap;
		this.addRenderableWidget(new Slider(this.width / 2 - w / 2, y, w, h, "Motion Blur", 0, 0.9F, () -> GlowSettings.motionBlur, v -> GlowSettings.motionBlur = v));
		y += h + gap * 3;

		this.addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
			GlowSettings.reset();
			this.rebuildWidgets();
		}).bounds(left, y, w, h).build());
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose()).bounds(right, y, w, h).build());
	}

	private static Component modeLabel() {
		return Component.literal("Mode: " + GlowSettings.mode.label);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.width / 2 - this.font.width(this.title) / 2, 15, 0xFFFFAA00);
		Component hint = Component.literal("Key O switches the mode in game");
		graphics.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, this.height - 20, 0xFFAAAAAA);
	}

	@Override
	public void onClose() {
		GlowSettings.save();
		this.minecraft.gui.setScreen(this.parent);
	}

	private static final class Slider extends AbstractSliderButton {
		private final String label;
		private final float min, max;
		private final Consumer<Float> setter;

		Slider(int x, int y, int w, int h, String label, float min, float max, Supplier<Float> getter, Consumer<Float> setter) {
			super(x, y, w, h, Component.empty(), (Mth.clamp(getter.get(), min, max) - min) / (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.setter = setter;
			this.updateMessage();
		}

		private float current() {
			return (float) (this.min + this.value * (this.max - this.min));
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Component.literal(this.label + ": " + Math.round(current() * 100) + "%"));
		}

		@Override
		protected void applyValue() {
			this.setter.accept(current());
		}
	}
}
