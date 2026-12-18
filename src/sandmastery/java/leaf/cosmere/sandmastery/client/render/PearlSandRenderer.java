package leaf.cosmere.sandmastery.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

//lays the pearl sheen over the faces of a block's own model that use a pearl texture
public class PearlSandRenderer<T extends BlockEntity> implements BlockEntityRenderer<T>
{
	private final BlockRenderDispatcher blockRenderer;
	private final RandomSource random = RandomSource.create();

	public PearlSandRenderer(BlockEntityRendererProvider.Context context)
	{
		this.blockRenderer = context.getBlockRenderDispatcher();
	}

	@Override
	public void render(T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay)
	{
		if (blockEntity.getLevel() == null)
		{
			return;
		}
		final BlockState state = blockEntity.getBlockState();
		//same seed and face culling as the terrain, so the sheen lands on the rotation variant actually drawn
		blockRenderer.getModelRenderer().tesselateBlock(
				blockEntity.getLevel(),
				PearlModels.pearlOnly(blockRenderer.getBlockModel(state)),
				state,
				blockEntity.getBlockPos(),
				poseStack,
				buffers.getBuffer(PearlRenderType.PEARL),
				true,
				random,
				state.getSeed(blockEntity.getBlockPos()),
				packedOverlay,
				ModelData.EMPTY,
				null);
	}
}
