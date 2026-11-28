/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import leaf.cosmere.aviar.common.blocks.AviarPerchBlock;
import leaf.cosmere.aviar.common.blocks.entities.AviarPerchBlockEntity;
import net.minecraft.client.model.ParrotModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ParrotRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

//draws the stored bird sitting on the crossbar
@OnlyIn(Dist.CLIENT)
public class AviarPerchRenderer implements BlockEntityRenderer<AviarPerchBlockEntity>
{
	private final ParrotModel model;
	//the model only reads its pose from a parrot, so one unspawned parrot stands in
	@Nullable
	private Parrot poser;

	public AviarPerchRenderer(BlockEntityRendererProvider.Context context)
	{
		model = new ParrotModel(context.bakeLayer(ModelLayers.PARROT));
	}

	@Override
	public void render(AviarPerchBlockEntity perch, float partialTick, PoseStack poseStack,
	                   MultiBufferSource buffer, int packedLight, int packedOverlay)
	{
		final Level level = perch.getLevel();
		final Parrot.Variant variant = perch.getBirdVariant().orElse(null);
		if (variant == null || level == null || sittingPoser(level) == null)
		{
			return;
		}

		final float yaw = perch.getBlockState().getValue(AviarPerchBlock.FACING).toYRot();
		poseStack.pushPose();
		poseStack.translate(0.5, AviarPerchBlock.PERCH_TOP, 0.5);
		poseStack.mulPose(Axis.YP.rotationDegrees(180f - yaw));
		//same flip and offset the living entity renderer uses, so the feet land at zero
		poseStack.scale(-1f, -1f, 1f);
		poseStack.translate(0, -1.501, 0);

		final float age = level.getGameTime() + partialTick;
		model.prepareMobModel(poser, 0, 0, partialTick);
		model.setupAnim(poser, 0, 0, age, 0, 0);
		final VertexConsumer vertices = buffer.getBuffer(
				model.renderType(ParrotRenderer.getVariantTexture(variant)));
		model.renderToBuffer(poseStack, vertices, packedLight, packedOverlay);
		poseStack.popPose();
	}

	@Nullable
	private Parrot sittingPoser(Level level)
	{
		if (poser == null || poser.level() != level)
		{
			poser = EntityType.PARROT.create(level);
			if (poser != null)
			{
				poser.setInSittingPose(true);
				poser.setOnGround(true);
			}
		}
		return poser;
	}

	//the bird sits above the block
	@Override
	public AABB getRenderBoundingBox(AviarPerchBlockEntity perch)
	{
		return new AABB(perch.getBlockPos()).expandTowards(0, 1, 0);
	}
}
