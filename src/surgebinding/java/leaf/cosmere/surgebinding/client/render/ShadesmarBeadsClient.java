package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.shaders.FogShape;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingFluids;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public class ShadesmarBeadsClient
{
	private static final ResourceLocation STILL = Surgebinding.rl("block/shadesmar_beads_still");
	private static final ResourceLocation FLOW = Surgebinding.rl("block/shadesmar_beads_flow");
	private static final ResourceLocation OVERLAY = Surgebinding.rl("textures/misc/shadesmar_beads_overlay.png");

	private static final Vector3f FOG = new Vector3f(0.05f, 0.06f, 0.1f);

	@SubscribeEvent
	public static void registerExtensions(RegisterClientExtensionsEvent event)
	{
		event.registerFluidType(new IClientFluidTypeExtensions()
		{
			@Override
			public ResourceLocation getStillTexture()
			{
				return STILL;
			}

			@Override
			public ResourceLocation getFlowingTexture()
			{
				return FLOW;
			}

			@Override
			public ResourceLocation getRenderOverlayTexture(Minecraft mc)
			{
				return OVERLAY;
			}

			@Override
			public void renderOverlay(Minecraft mc, PoseStack poseStack)
			{
				drawOverlay(mc, poseStack);
			}

			@Override
			public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
			                               float darkenWorldAmount, Vector3f fluidFogColor)
			{
				return FOG;
			}

			//a couple of blocks of sight
			@Override
			public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance,
			                            float partialTick, float nearDistance, float farDistance, FogShape shape)
			{
				RenderSystem.setShaderFogStart(0f);
				RenderSystem.setShaderFogEnd(3f);
				RenderSystem.setShaderFogShape(FogShape.SPHERE);
			}
		}, SurgebindingFluids.BEADS.getType());
	}

	private static void drawOverlay(Minecraft mc, PoseStack poseStack)
	{
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderTexture(0, OVERLAY);
		RenderSystem.enableBlend();
		RenderSystem.setShaderColor(1f, 1f, 1f, 0.85f);
		final float u = -mc.player.getYRot() / 64f;
		final float v = mc.player.getXRot() / 64f;
		final Matrix4f pose = poseStack.last().pose();
		final BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
				DefaultVertexFormat.POSITION_TEX);
		buffer.addVertex(pose, -1f, -1f, -0.5f).setUv(4f + u, 4f + v);
		buffer.addVertex(pose, 1f, -1f, -0.5f).setUv(u, 4f + v);
		buffer.addVertex(pose, 1f, 1f, -0.5f).setUv(u, v);
		buffer.addVertex(pose, -1f, 1f, -0.5f).setUv(4f + u, v);
		BufferUploader.drawWithShader(buffer.buildOrThrow());
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		RenderSystem.disableBlend();
	}
}
