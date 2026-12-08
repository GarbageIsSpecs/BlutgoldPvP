package de.specs.morph;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.monster.enderman.EndermanModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** Held items for an Enderman player: like a zombie's, but at the end of the Enderman's long arms. */
public class EndermanItemLayer extends ItemInHandLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {
	public EndermanItemLayer(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> renderer) {
		super(renderer);
	}

	@Override
	protected void submitArmWithItem(EndermanRenderState state, ItemStackRenderState item, ItemStack itemStack, HumanoidArm arm,
			PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords) {
		if (item.isEmpty() || !state.carriedBlock.isEmpty()) return;
		poseStack.pushPose();
		this.getParentModel().translateToHand(state, arm, poseStack);
		poseStack.rotateDegrees(Axis.XP, -90.0F);
		poseStack.rotateDegrees(Axis.YP, 180.0F);
		boolean left = arm == HumanoidArm.LEFT;
		// the arm is 30 pixels long instead of 12
		poseStack.translate((left ? -1 : 1) / 16.0F, 2.0F / 16.0F, -27.0F / 16.0F);
		item.submit(poseStack, submitNodeCollector, lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
	}
}
