package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.api.helpers.LashPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public class HumanoidModelMixin
{
	private static final float HEAD_UP = (float) (-Math.PI / 4);

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void cosmere$lashPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci)
	{
		if (!(entity instanceof Player))
		{
			return;
		}
		//ageInTicks is tickCount + partial for a rendered entity
		float amount = LashPose.amount(entity, Mth.frac(ageInTicks));
		if (amount <= 0)
		{
			return;
		}
		HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
		//the body already turned to face where the head looks
		model.head.yRot = Mth.lerp(amount, model.head.yRot, 0);
		model.head.xRot = Mth.lerp(amount, model.head.xRot, HEAD_UP);
		model.hat.copyFrom(model.head);

		//leave a swinging arm alone so attacks and item use still show
		if (model.attackTime <= 0)
		{
			streamline(model, amount);
		}
		model.rightLeg.xRot = Mth.lerp(amount, model.rightLeg.xRot, 0);
		model.leftLeg.xRot = Mth.lerp(amount, model.leftLeg.xRot, 0);
		model.rightLeg.zRot = Mth.lerp(amount, model.rightLeg.zRot, 0.05F);
		model.leftLeg.zRot = Mth.lerp(amount, model.leftLeg.zRot, -0.05F);
	}

	private static void streamline(HumanoidModel<?> model, float amount)
	{
		model.rightArm.xRot = Mth.lerp(amount, model.rightArm.xRot, 0);
		model.leftArm.xRot = Mth.lerp(amount, model.leftArm.xRot, 0);
		model.rightArm.yRot = Mth.lerp(amount, model.rightArm.yRot, 0);
		model.leftArm.yRot = Mth.lerp(amount, model.leftArm.yRot, 0);
		model.rightArm.zRot = Mth.lerp(amount, model.rightArm.zRot, 0.1F);
		model.leftArm.zRot = Mth.lerp(amount, model.leftArm.zRot, -0.1F);
	}
}
