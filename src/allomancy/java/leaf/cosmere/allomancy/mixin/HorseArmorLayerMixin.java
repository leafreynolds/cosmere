package leaf.cosmere.allomancy.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.allomancy.client.render.IronSteelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HorseArmorLayer;
import net.minecraft.world.entity.animal.horse.Horse;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(HorseArmorLayer.class)
public abstract class HorseArmorLayerMixin
{
	@WrapMethod(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/horse/Horse;FFFFFF)V")
	private void cosmere$captureMetalHorseArmor(
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight,
			Horse horse,
			float limbSwing,
			float limbSwingAmount,
			float partialTicks,
			float ageInTicks,
			float netHeadYaw,
			float headPitch,
			Operation<Void> original)
	{
		MultiBufferSource wrapped = IronSteelRenderer.wrapEquipmentBuffer(
				horse, horse.getBodyArmorItem(), buffer);
		original.call(poseStack, wrapped, packedLight, horse,
				limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
	}
}
