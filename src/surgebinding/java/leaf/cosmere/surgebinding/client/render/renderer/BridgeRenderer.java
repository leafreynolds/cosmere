package leaf.cosmere.surgebinding.client.render.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import leaf.cosmere.surgebinding.client.render.SurgebindingLayerDefinitions;
import leaf.cosmere.surgebinding.client.render.model.BridgeModel;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.entity.bridge.BridgeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BridgeRenderer extends EntityRenderer<BridgeEntity>
{
	private static final ResourceLocation TEXTURE = Surgebinding.rl("textures/entity/bridge/bridge.png");

	private final BridgeModel model;

	public BridgeRenderer(EntityRendererProvider.Context context)
	{
		super(context);
		model = new BridgeModel(context.bakeLayer(SurgebindingLayerDefinitions.BRIDGE));
		shadowRadius = 1.5f;
	}

	@Override
	public void render(BridgeEntity bridge, float entityYaw, float partialTicks, PoseStack poseStack,
	                   MultiBufferSource buffer, int packedLight)
	{
		poseStack.pushPose();
		poseStack.translate(0, bridge.deckLift(), 0);
		float yaw = Mth.rotLerp(partialTicks, bridge.yRotO, bridge.getYRot());
		poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
		poseStack.mulPose(Axis.XP.rotation((float) -Math.atan(bridge.rise())));
		//model space has y pointing down
		poseStack.scale(-1, -1, 1);
		model.renderToBuffer(
				poseStack,
				buffer.getBuffer(model.renderType(TEXTURE)),
				packedLight,
				OverlayTexture.NO_OVERLAY,
				-1);
		poseStack.popPose();
		super.render(bridge, entityYaw, partialTicks, poseStack, buffer, packedLight);
	}

	@Override
	public ResourceLocation getTextureLocation(BridgeEntity bridge)
	{
		return TEXTURE;
	}
}
