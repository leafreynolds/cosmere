package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingFluids;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public class EmeraldPoolClient
{
	private static final ResourceLocation STILL = Surgebinding.rl("block/emerald_pool_still");
	private static final ResourceLocation FLOW = Surgebinding.rl("block/emerald_pool_flow");
	private static final ResourceLocation OVERLAY = ResourceLocation.withDefaultNamespace("textures/misc/underwater.png");
	private static final Vector3f FOG = new Vector3f(0.04f, 0.38f, 0.22f);

	private static final float FOG_END = 8f;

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
			public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
			                               float darkenWorldAmount, Vector3f fluidFogColor)
			{
				return FOG;
			}

			@Override
			public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance,
			                            float partialTick, float nearDistance, float farDistance, FogShape shape)
			{
				RenderSystem.setShaderFogStart(0f);
				RenderSystem.setShaderFogEnd(FOG_END);
				RenderSystem.setShaderFogShape(FogShape.SPHERE);
			}
		}, SurgebindingFluids.EMERALD_POOL.getType());
	}
}
