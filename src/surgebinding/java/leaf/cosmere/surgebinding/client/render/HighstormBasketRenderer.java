package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import leaf.cosmere.surgebinding.common.blocks.HighstormBasketBlock;
import leaf.cosmere.surgebinding.common.blocks.entities.HighstormBasketBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class HighstormBasketRenderer implements BlockEntityRenderer<HighstormBasketBlockEntity>
{
	private static final float SPACING = 3f / 16f;
	private static final float SCALE = 0.22f;
	private static final float LEAN = 45f;

	private final ItemRenderer items;

	public HighstormBasketRenderer(BlockEntityRendererProvider.Context context)
	{
		items = context.getItemRenderer();
	}

	@Override
	public void render(HighstormBasketBlockEntity basket, float partialTick, PoseStack pose,
	                   MultiBufferSource buffers, int light, int overlay)
	{
		float rest = 1f / 16f + SCALE / 2f * (float) Math.cos(Math.toRadians(LEAN));
		Direction facing = basket.getBlockState().getOptionalValue(HighstormBasketBlock.FACING).orElse(Direction.SOUTH);
		pose.pushPose();
		pose.translate(0.5f, 0, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		pose.translate(-0.5f, 0, -0.5f);
		for (int slot = 0; slot < HighstormBasketBlockEntity.SIZE; slot++)
		{
			ItemStack stack = basket.getItem(slot);
			if (stack.isEmpty())
			{
				continue;
			}
			pose.pushPose();
			pose.translate(0.5f + (slot % 3 - 1) * SPACING, rest, 0.5f + (slot / 3 - 1) * SPACING);
			pose.mulPose(Axis.XP.rotationDegrees(-LEAN));
			pose.scale(SCALE, SCALE, SCALE);
			items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers,
					basket.getLevel(), (int) basket.getBlockPos().asLong() + slot);
			pose.popPose();
		}
		pose.popPose();
	}
}
