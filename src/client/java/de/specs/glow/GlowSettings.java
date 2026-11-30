package de.specs.glow;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

import org.lwjgl.system.MemoryStack;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;

import net.fabricmc.loader.api.FabricLoader;

/** All settings of the mod. They are saved in config/specsglow.properties and sent to the shader every frame. */
public final class GlowSettings {
	private GlowSettings() {}

	public static final float DEF_EDGE = 0.8F, DEF_GLOW = 0.55F, DEF_GLOW_COLOR = 1.8F, DEF_CONTRAST = 0.35F, DEF_BRIGHTNESS = 1.04F,
			DEF_SATURATION = 1.15F, DEF_MOTION = 0.5F;

	public static SpecsGlow.Mode mode = SpecsGlow.Mode.GLOW;
	public static float edge = DEF_EDGE;
	public static float glow = DEF_GLOW;
	public static float glowColor = DEF_GLOW_COLOR;
	public static float contrast = DEF_CONTRAST;
	public static float brightness = DEF_BRIGHTNESS;
	public static float saturation = DEF_SATURATION;
	public static float motionBlur = DEF_MOTION;

	public static void reset() {
		edge = DEF_EDGE;
		glow = DEF_GLOW;
		glowColor = DEF_GLOW_COLOR;
		contrast = DEF_CONTRAST;
		brightness = DEF_BRIGHTNESS;
		saturation = DEF_SATURATION;
		motionBlur = DEF_MOTION;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("specsglow.properties");
	}

	public static void load() {
		if (!Files.exists(file())) return;
		Properties p = new Properties();
		try (Reader r = Files.newBufferedReader(file())) {
			p.load(r);
			mode = SpecsGlow.Mode.valueOf(p.getProperty("mode", mode.name()));
			edge = f(p, "edge", edge);
			glow = f(p, "glow", glow);
			glowColor = f(p, "glowColor", glowColor);
			contrast = f(p, "contrast", contrast);
			brightness = f(p, "brightness", brightness);
			saturation = f(p, "saturation", saturation);
			motionBlur = f(p, "motionBlur", motionBlur);
		} catch (IOException | IllegalArgumentException ignored) {
			// broken file: keep defaults
		}
	}

	private static float f(Properties p, String key, float fallback) {
		try {
			return Float.parseFloat(p.getProperty(key, Float.toString(fallback)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static void save() {
		Properties p = new Properties();
		p.setProperty("mode", mode.name());
		p.setProperty("edge", Float.toString(edge));
		p.setProperty("glow", Float.toString(glow));
		p.setProperty("glowColor", Float.toString(glowColor));
		p.setProperty("contrast", Float.toString(contrast));
		p.setProperty("brightness", Float.toString(brightness));
		p.setProperty("saturation", Float.toString(saturation));
		p.setProperty("motionBlur", Float.toString(motionBlur));
		try (Writer w = Files.newBufferedWriter(file())) {
			p.store(w, "Specs Glow settings");
		} catch (IOException ignored) {
			// not important
		}
	}

	/** Called for every screen-effect pass before it runs: put the current settings into the shader. */
	private static final java.util.Set<String> LOGGED = new java.util.HashSet<>();

	public static void writeUniforms(String passName, Map<String, GpuBuffer> uniforms) {
		if (LOGGED.add(passName)) {
			org.slf4j.LoggerFactory.getLogger("specsglow").info("GLOW pass {} uniforms {}", passName,
					uniforms.entrySet().stream().map(e -> e.getKey() + "(" + e.getValue().size() + ")").toList());
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			if (passName.contains("glow_composite")) {
				GpuBuffer buffer = uniforms.get("GlowConfig");
				if (buffer == null) return;
				Std140Builder b = Std140Builder.onStack(stack, 32);
				b.putFloat(brightness);
				b.putFloat(glow);
				b.putFloat(edge);
				b.putFloat(saturation);
				b.putFloat(mode == SpecsGlow.Mode.GLOW_MOTION ? motionBlur : 0.0F);
				b.putFloat(contrast);
				b.putFloat(1.0F + (glowColor - 1.0F) * 0.6F);
				RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), b.get());
			} else if (passName.contains("glow_extract")) {
				GpuBuffer buffer = uniforms.get("GlowExtract");
				if (buffer == null) return;
				Std140Builder b = Std140Builder.onStack(stack, 16);
				b.putFloat(glowColor);
				RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), b.get());
			}
		}
	}
}
