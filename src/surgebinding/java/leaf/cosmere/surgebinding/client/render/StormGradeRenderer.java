package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;

//the world greys toward slate inside a storm
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public final class StormGradeRenderer
{
	//colour the scene is multiplied toward at full storm
	private static final float[] SHADE = {0.6f, 0.65f, 0.78f};
	//then this much of a flat slate drains the colour
	private static final float[] SLATE = {0.22f, 0.24f, 0.29f};
	private static final float DRAIN = 0.22f;

	@Nullable
	private static ShaderInstance shader;

	private StormGradeRenderer()
	{
	}

	@SubscribeEvent
	public static void registerShaders(RegisterShadersEvent event)
	{
		shader = null;
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(),
					Surgebinding.rl("storm_grade"), DefaultVertexFormat.POSITION), s -> shader = s);
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Storm grade shader failed to load, skipping the grade", e);
		}
	}

	public static void render(RenderLevelStageEvent event, Minecraft mc)
	{
		final ShaderInstance grade = shader;
		final float g = HighstormClientEffects.grade(event.getPartialTick().getGameTimeDeltaPartialTick(false));
		if (grade == null || g <= 0.005f || ShaderPackCheck.active())
		{
			return;
		}
		final boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
		GlStateManager._disableDepthTest();
		GlStateManager._depthMask(false);
		GlStateManager._disableCull();
		GlStateManager._enableBlend();

		//darken and cool
		GlStateManager._blendFuncSeparate(GL11.GL_DST_COLOR, GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ONE);
		grade.safeGetUniform("Tint").set(1 + (SHADE[0] - 1) * g, 1 + (SHADE[1] - 1) * g, 1 + (SHADE[2] - 1) * g, 1f);
		grade.apply();
		StormHazeRenderer.fullscreen();
		grade.clear();

		//drain colour toward slate
		GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
		grade.safeGetUniform("Tint").set(SLATE[0], SLATE[1], SLATE[2], DRAIN * g);
		grade.apply();
		StormHazeRenderer.fullscreen();
		grade.clear();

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
}
