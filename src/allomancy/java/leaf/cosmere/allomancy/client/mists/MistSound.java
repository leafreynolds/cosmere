package leaf.cosmere.allomancy.client.mists;

import com.mojang.blaze3d.audio.Channel;
import leaf.cosmere.allomancy.common.config.AllomancyClientConfig;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.mists.MistField;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Metals;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCapabilities;
import org.lwjgl.openal.EXTEfx;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

//mist muffles sound, tin hears through
public final class MistSound
{
	private static final float IN_MIST = 0.05F;

	//weak keys
	//render thread writes, sound thread reads
	private static final Map<SoundInstance, Muffle> PENDING =
			Collections.synchronizedMap(new WeakHashMap<>());

	//sound thread only
	private static int filter = AL10.AL_NONE;
	private static long filterContext = 0L;
	private static boolean efxBroken = false;

	private MistSound()
	{
	}

	//implemented on Channel by ChannelMixin
	public interface MuffledChannel
	{
		void cosmere$muffle(float volumeScale, float gainHf);
	}

	private record Muffle(float volumeScale, float gainHf)
	{
	}

	//render thread, before resolve
	public static void onPlaySound(PlaySoundEvent event)
	{
		SoundInstance sound = event.getSound();
		if (sound == null
				|| sound.isRelative()
				|| sound.getAttenuation() == SoundInstance.Attenuation.NONE)
		{
			return;
		}

		AllomancyClientConfig config = AllomancyConfigs.CLIENT;
		if (!config.muffledSound.get())
		{
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		LocalPlayer player = mc.player;
		if (level == null || player == null)
		{
			return;
		}

		Camera camera = mc.gameRenderer.getMainCamera();
		Vec3 ear = camera.isInitialized()
				? camera.getPosition()
				: player.getEyePosition();
		Vec3 from = new Vec3(sound.getX(), sound.getY(), sound.getZ());
		double distance = ear.distanceTo(from);
		double near = config.muffleNear.get();
		double far = Math.max(near + 1D, config.muffleFar.get());
		if (distance <= near || burningTin(player))
		{
			return;
		}

		float density = MistField.densityAt(level, ear);
		if (density <= IN_MIST)
		{
			return;
		}

		float muffle = density * smoothstep(near, far, distance);
		float volume = 1F - config.muffleVolume.get().floatValue() * muffle;
		float gainHf = 1F - config.muffleTreble.get().floatValue() * muffle;
		PENDING.put(sound, new Muffle(
				Mth.clamp(volume, 0F, 1F),
				Mth.clamp(gainHf, 0F, 1F)));
	}

	//sound thread, after source start
	public static void onSourceStarted(SoundInstance sound, Channel channel)
	{
		if (sound == null || channel == null)
		{
			return;
		}
		Muffle muffle = PENDING.remove(sound);
		if (muffle != null)
		{
			((MuffledChannel) channel).cosmere$muffle(
					muffle.volumeScale(), muffle.gainHf());
		}
	}

	//sound thread, one shared filter
	public static void applyLowPass(int source, float gainHf)
	{
		int f = lowPassFilter();
		if (f == AL10.AL_NONE)
		{
			return;
		}
		AL10.alGetError();
		EXTEfx.alFilterf(f, EXTEfx.AL_LOWPASS_GAINHF, gainHf);
		AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, f);
		int error = AL10.alGetError();
		if (error != AL10.AL_NO_ERROR)
		{
			CosmereAPI.logger.warn("Mist low-pass filter failed, AL error {}", error);
			efxBroken = true;
			filter = AL10.AL_NONE;
		}
	}

	//once per context, needs EFX
	private static int lowPassFilter()
	{
		if (efxBroken)
		{
			return AL10.AL_NONE;
		}
		long context = ALC10.alcGetCurrentContext();
		if (context == 0L)
		{
			return AL10.AL_NONE;
		}
		//sound reload invalidates the filter
		if (filter != AL10.AL_NONE && context == filterContext)
		{
			return filter;
		}
		filter = AL10.AL_NONE;
		filterContext = context;

		ALCapabilities caps;
		try
		{
			caps = AL.getCapabilities();
		}
		catch (IllegalStateException e)
		{
			return AL10.AL_NONE;
		}
		if (!caps.ALC_EXT_EFX || caps.alGenFilters == 0L)
		{
			efxBroken = true;
			CosmereAPI.logger.info("No OpenAL EFX, mist sound is volume only");
			return AL10.AL_NONE;
		}

		AL10.alGetError();
		int f = EXTEfx.alGenFilters();
		EXTEfx.alFilteri(f, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
		EXTEfx.alFilterf(f, EXTEfx.AL_LOWPASS_GAIN, 1F);
		int error = AL10.alGetError();
		if (error != AL10.AL_NO_ERROR)
		{
			CosmereAPI.logger.warn("Mist low-pass filter unavailable, AL error {}", error);
			efxBroken = true;
			return AL10.AL_NONE;
		}
		filter = f;
		return f;
	}

	private static boolean burningTin(LocalPlayer player)
	{
		var tin = AllomancyManifestations.ALLOMANCY_POWERS
				.get(Metals.MetalType.TIN).get();
		return SpiritwebCapability.get(player)
				.map(tin::isAllomanticBurn)
				.orElse(false);
	}

	private static float smoothstep(double edge0, double edge1, double x)
	{
		float t = (float) Mth.clamp((x - edge0) / (edge1 - edge0), 0D, 1D);
		return t * t * (3F - 2F * t);
	}
}
