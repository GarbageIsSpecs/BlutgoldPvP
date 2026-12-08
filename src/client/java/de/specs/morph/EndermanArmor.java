package de.specs.morph;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;

/**
 * Armour models shaped for the Enderman: same armour pieces as zombies wear,
 * but moved to where the Enderman's head, body, long arms and long legs are.
 */
public final class EndermanArmor {
	private EndermanArmor() {}

	public static ArmorModelSet<HumanoidModel<EndermanRenderState>> create() {
		ArmorModelSet<MeshDefinition> meshes = HumanoidModel.createArmorMeshSet(new CubeDeformation(0.5F), new CubeDeformation(1.0F));
		return new ArmorModelSet<>(
				bake(meshes.head(), false),
				bake(meshes.chest(), false),
				bake(meshes.legs(), false),
				bake(meshes.feet(), true));
	}

	private static HumanoidModel<EndermanRenderState> bake(MeshDefinition mesh, boolean boots) {
		ModelPart root = LayerDefinition.create(mesh, 64, 32).bakeRoot();
		// pivot points of the Enderman model (see EndermanModel)
		move(root, "head", 0.0F, -13.0F);
		move(root, "body", 0.0F, -14.0F);
		move(root, "right_arm", -5.0F, -12.0F);
		move(root, "left_arm", 5.0F, -12.0F);
		// the legs are 30 pixels long: leggings sit at the top, boots at the bottom
		float legY = boots ? -5.0F + 18.0F : -5.0F;
		move(root, "right_leg", -2.0F, legY);
		move(root, "left_leg", 2.0F, legY);
		return new HumanoidModel<>(root);
	}

	private static void move(ModelPart root, String name, float x, float y) {
		if (!root.hasChild(name)) return;
		ModelPart part = root.getChild(name);
		PartPose pose = part.getInitialPose();
		part.setInitialPose(PartPose.offsetAndRotation(x, y, pose.z(), pose.xRot(), pose.yRot(), pose.zRot()));
		part.resetPose();
	}
}
