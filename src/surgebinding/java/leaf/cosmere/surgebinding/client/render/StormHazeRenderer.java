package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;

//one screen pass of storm haze over the scene
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public final class StormHazeRenderer
{
	//extinction per block at full storm
	private static final float DENSITY = 0.08f;

	//sky pixels see storms this far off
	//far enough that the storm's ends are a sliver at the horizon, not a wall that moves with you
	public static final float SKY_FAR = 12000;

	@Nullable
	private static ShaderInstance shader;
	@Nullable
	private static TextureTarget depthCopy;

	//depth copied this frame, for passes after the haze
	private static boolean copied;

	private StormHazeRenderer()
	{
	}

	@SubscribeEvent
	public static void registerShaders(RegisterShadersEvent event)
	{
		shader = null;
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(),
					Surgebinding.rl("storm_haze"), DefaultVertexFormat.POSITION), s -> shader = s);
		}
		catch (Exception e)
		{
			//fog alone covers a broken shader
			CosmereAPI.logger.error("Storm haze shader failed to load, using fog only", e);
		}
	}

	//false means vanilla fog carries the storm
	public static boolean available()
	{
		return shader != null && !ShaderPackCheck.active();
	}

	public static void render(RenderLevelStageEvent event, Minecraft mc, IRoshar roshar)
	{
		copied = false;
		final float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
		final ShaderInstance haze = shader;
		final HighstormSchedule schedule = roshar.schedule();
		if (haze == null || schedule == null || !available() || mc.level == null)
		{
			return;
		}
		final double[] span = schedule.span(HighstormClientEffects.renderDay(mc.level, roshar, pt));
		final Vec3 cam = event.getCamera().getPosition();

		//storm out of sight
		if (span == null || cam.x < span[0] - SKY_FAR || cam.x > span[1] + SKY_FAR)
		{
			return;
		}

		final RenderTarget main = mc.getMainRenderTarget();
		final TextureTarget depth = depthTarget(main);
		depth.copyDepthFrom(main);
		main.bindWrite(false);
		copied = true;

		final Matrix4f inverse = new Matrix4f(event.getProjectionMatrix())
				.mul(event.getModelViewMatrix())
				.invert();

		//slate storm light, dimmer at night
		final float day = Mth.clamp((mc.level.getSkyDarken(pt) - 0.2f) / 0.8f, 0f, 1f);
		final float light = 0.6f + 0.4f * day;
		final float flash = HighstormClientEffects.flash(pt);

		final int sky = StormSkyMap.update(mc.level, cam);
		haze.setSampler("DepthSampler", depth.getDepthTextureId());
		haze.setSampler("HeightSampler", sky);
		haze.safeGetUniform("InvViewProj").set(inverse);
		haze.safeGetUniform("CameraPos").set((float) cam.x, (float) cam.y, (float) cam.z);
		haze.safeGetUniform("HazeColor").set(0.3f * light, 0.32f * light, 0.37f * light);
		final float[] fog = RenderSystem.getShaderFogColor();
		haze.safeGetUniform("FogColor").set(fog[0], fog[1], fog[2]);
		haze.safeGetUniform("Density").set(DENSITY);
		haze.safeGetUniform("FrontX").set((float) span[0]);
		haze.safeGetUniform("TailX").set((float) span[1]);
		haze.safeGetUniform("Flash").set(HighstormClientEffects.exposed() ? flash : flash * 0.3f);
		haze.safeGetUniform("Time").set((mc.level.getGameTime() % 24000L) + pt);
		haze.safeGetUniform("MapOrigin").set((float) StormSkyMap.originX(), (float) StormSkyMap.originZ());
		haze.safeGetUniform("MapSize").set((float) StormSkyMap.SIZE);
		haze.safeGetUniform("Detail").set(mc.options.graphicsMode().get() == GraphicsStatus.FAST ? 0f : 1f);
		haze.safeGetUniform("TopY").set((float) HighstormClientEffects.topY());
		haze.safeGetUniform("SkyDist").set(SKY_FAR);
		haze.safeGetUniform("FogStart").set(RenderSystem.getShaderFogStart());
		haze.safeGetUniform("FogEnd").set(RenderSystem.getShaderFogEnd());

		final boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);

		GlStateManager._disableDepthTest();
		GlStateManager._depthMask(false);
		GlStateManager._disableCull();
		GlStateManager._enableBlend();
		GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
		haze.apply();
		fullscreen();
		haze.clear();

		RenderSystem.defaultBlendFunc();
		if (!blend)
		{
			GlStateManager._disableBlend();
		}
		if (cull)
		{
			GlStateManager._enableCull();
		}
		GlStateManager._depthMask(depthMask);
		if (depthTest)
		{
			GlStateManager._enableDepthTest();
		}
	}

	//scene depth from this frame, null if the haze skipped
	@Nullable
	public static TextureTarget copiedDepth()
	{
		return copied ? depthCopy : null;
	}

	//one quad over the whole screen
	public static void fullscreen()
	{
		final BufferBuilder quad = RenderSystem.renderThreadTesselator()
				.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
		quad.addVertex(0f, 0f, 0f);
		quad.addVertex(1f, 0f, 0f);
		quad.addVertex(1f, 1f, 0f);
		quad.addVertex(0f, 1f, 0f);
		BufferUploader.draw(quad.buildOrThrow());
	}

	//depth copy sized to the main target
	private static TextureTarget depthTarget(RenderTarget main)
	{
		if (depthCopy == null)
		{
			depthCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
		}
		else if (depthCopy.width != main.width || depthCopy.height != main.height)
		{
			depthCopy.resize(main.width, main.height, Minecraft.ON_OSX);
		}
		if (main.isStencilEnabled() && !depthCopy.isStencilEnabled())
		{
			depthCopy.enableStencil();
		}
		return depthCopy;
	}
}
