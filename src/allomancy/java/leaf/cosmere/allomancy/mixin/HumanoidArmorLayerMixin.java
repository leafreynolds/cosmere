package leaf.cosmere.allomancy.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.allomancy.client.render.IronSteelRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>>
{
	@WrapMethod(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V")
	private void cosmere$captureMetalArmorPiece(
			PoseStack poseStack,
			MultiBufferSource buffer,
			T livingEntity,
			EquipmentSlot slot,
			int packedLight,
			A model,
			float limbSwing,
			float limbSwingAmount,
			float partialTick,
			float ageInTicks,
			float netHeadYaw,
			float headPitch,
			Operation<Void> original)
	{
		MultiBufferSource wrapped = IronSteelRenderer.wrapEquipmentBuffer(
				livingEntity, livingEntity.getItemBySlot(slot), buffer);
		original.call(poseStack, wrapped, livingEntity, slot, packedLight, model,
				limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
	}
}
