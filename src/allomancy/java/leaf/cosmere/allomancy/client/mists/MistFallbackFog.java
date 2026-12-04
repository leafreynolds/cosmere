package leaf.cosmere.allomancy.client.mists;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.mists.Openness;
import leaf.cosmere.client.NightVisionHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

//fallback distance fog, mist fog colour always
@EventBusSubscriber(modid = Allomancy.MODID, value = Dist.CLIENT)
public final class MistFallbackFog
{
	private static final float MIST_R = 0.40F;
	private static final float MIST_G = 0.44F;
	private static final float MIST_B = 0.52F;
	private static final int FADE_TICKS = 20;
	private static final int OPEN_REACH = 2;

	private static float fade;
	private static float fadeOld;

	private MistFallbackFog()
	{
	}

	//one second fade to vanilla
	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event)
	{
		Minecraft mc = Minecraft.getInstance();
		fadeOld = fade;
		Camera camera = mc.gameRenderer.getMainCamera();
		boolean open = mc.level != null
				&& camera.isInitialized()
				&& openSkyNear(mc.level, camera.getBlockPosition());
		float step = 1F / FADE_TICKS;
		fade = Mth.clamp(fade + (open ? step : -step), 0F, 1F);
	}

	private static boolean openSkyNear(ClientLevel level, BlockPos eye)
	{
		for (int dx = -OPEN_REACH; dx <= OPEN_REACH; dx++)
		{
			for (int dz = -OPEN_REACH; dz <= OPEN_REACH; dz++)
			{
				int sky = MistVolumeFills.columnSky(level, eye.getX() + dx, eye.getZ() + dz);
				if (sky != Openness.UNLOADED && eye.getY() + OPEN_REACH >= sky)
				{
					return true;
				}
			}
		}
		return false;
	}

	//fog blend, 0 is vanilla
	private static float weight(Camera camera, float partial, boolean fallbackOnly)
	{
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null
				|| camera.getFluidInCamera() != FogType.NONE
				|| fallbackOnly && !MistRenderer.fallbackWanted())
		{
			return 0F;
		}
		MistRenderer.MistNow mist = MistRenderer.mistNow(mc.level);
		if (mist == null)
		{
			return 0F;
		}
		return Mth.lerp(partial, fadeOld, fade) * mist.amount();
	}

	@SubscribeEvent
	public static void onRenderFog(ViewportEvent.RenderFog event)
	{
		if (event.getType() != FogType.NONE)
		{
			return;
		}
		float partial = (float) event.getPartialTick();
		float w = weight(event.getCamera(), partial, true);
		if (w <= 0F)
		{
			return;
		}
		MistRenderer.MistNow mist = MistRenderer.mistNow(Minecraft.getInstance().level);
		float nightVision = NightVisionHelper.value(partial);
		float end = Math.min(
				event.getFarPlaneDistance(),
				mist.sight() * (1F + 2F * nightVision));
		float start = Math.min(event.getNearPlaneDistance(), 0.25F * end);
		event.setFarPlaneDistance(Mth.lerp(w, event.getFarPlaneDistance(), end));
		event.setNearPlaneDistance(Mth.lerp(w, event.getNearPlaneDistance(), start));
		//cancel to apply new distances
		event.setCanceled(true);
	}

	//horizon sky matches the mist, hides land gaps
	@SubscribeEvent
	public static void onFogColor(ViewportEvent.ComputeFogColor event)
	{
		Camera camera = event.getCamera();
		float partial = (float) event.getPartialTick();
		float w = weight(camera, partial, false);
		if (w <= 0F)
		{
			return;
		}
		float bright = 0.35F + 0.65F * NightVisionHelper.value(partial);
		event.setRed(Mth.lerp(w, event.getRed(), MIST_R * bright));
		event.setGreen(Mth.lerp(w, event.getGreen(), MIST_G * bright));
		event.setBlue(Mth.lerp(w, event.getBlue(), MIST_B * bright));
	}
}
