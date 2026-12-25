package leaf.cosmere.allomancy.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.allomancy.client.render.IronSteelRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin
{
	@WrapMethod(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
	private void cosmere$captureMetalHeldItem(
			LivingEntity entity,
			ItemStack itemStack,
			ItemDisplayContext displayContext,
			boolean leftHand,
			PoseStack poseStack,
			MultiBufferSource buffer,
			int seed,
			Operation<Void> original)
	{
		MultiBufferSource wrapped = displayContext.firstPerson()
				? buffer
				: IronSteelRenderer.wrapEquipmentBuffer(entity, itemStack, buffer);
		original.call(entity, itemStack, displayContext, leftHand, poseStack, wrapped, seed);
	}
}
