package de.specs.glow.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.renderpearl.api.buffers.GpuBuffer;

import net.minecraft.client.renderer.PostPass;

import de.specs.glow.GlowSettings;

/** Lets the settings menu change the glow live, without reloading anything. */
@Mixin(PostPass.class)
public abstract class PostPassMixin {
	@Shadow
	@Final
	private String name;

	@Shadow
	@Final
	private Map<String, GpuBuffer> customUniforms;

	/** Uniform buffers must allow being overwritten. */
	@ModifyArg(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"),
			index = 1)
	private int specsglow$allowWrites(int usage) {
		return usage | GpuBuffer.USAGE_COPY_DST;
	}

	@Inject(method = "addToFrame", at = @At("HEAD"))
	private void specsglow$updateSettings(CallbackInfo ci) {
		if (this.name.contains("specsglow")) GlowSettings.writeUniforms(this.name, this.customUniforms);
	}
}
