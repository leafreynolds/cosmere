package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.mixin.client.LevelRendererWeatherInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import javax.annotation.Nullable;

//overworld sky, but plain clouds give way to the storm
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public class RosharSkyEffects extends DimensionSpecialEffects.OverworldEffects
{
	//clouds gone before the wall gets close, fading from where it shows
	private static final double CLEAR_NEAR = 1200;
	private static final double CLEAR_FAR = 4096;
	//and return once the tail is past
	private static final double RETURN = 1000;

	//higher than vanilla's 192
	private static final float CLOUD_HEIGHT = 241;

	private boolean drawing;
	private static boolean drawingRain;
	@Nullable
	private static TextureTarget cloudDepth;

	@SubscribeEvent
	public static void register(RegisterDimensionSpecialEffectsEvent event)
	{
		event.register(Surgebinding.rl("roshar"), new RosharSkyEffects());
	}

	@Override
	public float getCloudHeight()
	{
		return CLOUD_HEIGHT;
	}

	@Override
	public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
	                            double camX, double camY, double camZ, Matrix4f modelView, Matrix4f projection)
	{
		if (drawing)
		{
			return false;
		}
		final float show = cloudShare(level, partialTick, camX);
		if (show >= 1)
		{
			return false;
		}
		if (show > 0)
		{
			drawing = true;
			RenderSystem.setShaderColor(1, 1, 1, show);
			//fading clouds draw whole, then their depth is undone so the storm haze covers what's behind them
			final RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
			final TextureTarget saved = savedDepth(main);
			saved.copyDepthFrom(main);
			main.bindWrite(false);
			Minecraft.getInstance().levelRenderer.renderClouds(poseStack, modelView, projection,
					partialTick, camX, camY, camZ);
			main.copyDepthFrom(saved);
			main.bindWrite(false);
			RenderSystem.setShaderColor(1, 1, 1, 1);
			drawing = false;
		}
		return true;
	}

	@Override
	public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
	                                 double camX, double camY, double camZ)
	{
		//held back until the storm is drawn, fabulous layers weather on its own target already
		return !drawingRain && !Minecraft.useShaderTransparency();
	}

	//vanilla rain after the storm wall and haze, which write no depth and would paint over it
	public static void renderHeldRain(Minecraft mc, Matrix4f modelView, float partialTick,
	                                  double camX, double camY, double camZ)
	{
		if (Minecraft.useShaderTransparency())
		{
			return;
		}
		final Matrix4fStack stack = RenderSystem.getModelViewStack();
		stack.pushMatrix();
		stack.set(modelView);
		RenderSystem.applyModelViewMatrix();
		drawingRain = true;
		((LevelRendererWeatherInvoker) mc.levelRenderer).cosmere$renderSnowAndRain(
				mc.gameRenderer.lightTexture(), partialTick, camX, camY, camZ);
		drawingRain = false;
		stack.popMatrix();
		RenderSystem.applyModelViewMatrix();
	}

	//scene depth from before the fading clouds
	private static TextureTarget savedDepth(RenderTarget main)
	{
		if (cloudDepth == null)
		{
			cloudDepth = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
		}
		else if (cloudDepth.width != main.width || cloudDepth.height != main.height)
		{
			cloudDepth.resize(main.width, main.height, Minecraft.ON_OSX);
		}
		return cloudDepth;
	}

	//1 clear sky, 0 storm overhead
	private static float cloudShare(ClientLevel level, float partialTick, double camX)
	{
		final IRoshar roshar = RosharCapability.get(level).orElse(null);
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		if (schedule == null)
		{
			return 1;
		}
		final double[] span = schedule.span(HighstormClientEffects.renderDay(level, roshar, partialTick));
		if (span == null)
		{
			return 1;
		}
		if (camX < span[0])
		{
			return smooth(CLEAR_NEAR, CLEAR_FAR, span[0] - camX);
		}
		return smooth(0, RETURN, camX - span[1]);
	}

	private static float smooth(double edge0, double edge1, double x)
	{
		final double s = Mth.clamp((x - edge0) / (edge1 - edge0), 0, 1);
		return (float) (s * s * (3 - 2 * s));
	}
}
