package leaf.cosmere.surgebinding.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.api.helpers.LashPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin
{
	@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
	private void cosmere$lashPose(AbstractClientPlayer player, PoseStack poseStack, float bob, float yBodyRot, float partialTick, float scale, CallbackInfo ci)
	{
		Quaternionf pose = LashPose.modelRotation(player, partialTick, yBodyRot);
		if (pose == null)
		{
			return;
		}
		float pivot = LashPose.pivotHeight(player);
		poseStack.translate(0, pivot, 0);
		poseStack.mulPose(pose);
		poseStack.translate(0, -pivot, 0);
	}
}
