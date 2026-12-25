package leaf.cosmere.surgebinding.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

public class BridgeCarryPose
{
	//both hands up
	public static final EnumProxy<HumanoidModel.ArmPose> CARRY = new EnumProxy<>(
			HumanoidModel.ArmPose.class,
			true,
			(IArmPoseTransformer) BridgeCarryPose::raiseArm);

	private static void raiseArm(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm)
	{
		boolean right = arm == HumanoidArm.RIGHT;
		ModelPart part = right ? model.rightArm : model.leftArm;
		part.xRot = -Mth.PI;
		part.yRot = 0;
		part.zRot = right ? -0.2f : 0.2f;
	}
}
