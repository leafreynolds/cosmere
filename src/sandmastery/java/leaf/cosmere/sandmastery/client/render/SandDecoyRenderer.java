package leaf.cosmere.sandmastery.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.entities.SandDecoyEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

//a player-shaped figure of pale sand with the pearl sheen over it
public class SandDecoyRenderer extends LivingEntityRenderer<SandDecoyEntity, PlayerModel<SandDecoyEntity>>
{
	private static final ResourceLocation SAND = Sandmastery.rl("textures/block/white_sand.png");

	public SandDecoyRenderer(EntityRendererProvider.Context context)
	{
		super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		addLayer(new RenderLayer<>(this)
		{
			@Override
			public void render(PoseStack poseStack, MultiBufferSource buffers, int light, SandDecoyEntity decoy, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch)
			{
				getParentModel().renderToBuffer(poseStack, buffers.getBuffer(PearlRenderType.RIBBON_PEARL), light, OverlayTexture.NO_OVERLAY);
			}
		});
	}

	@Override
	public ResourceLocation getTextureLocation(SandDecoyEntity decoy)
	{
		return SAND;
	}

	@Override
	protected boolean shouldShowName(SandDecoyEntity decoy)
	{
		return false;
	}
}
