package leaf.cosmere.surgebinding.client.sound;

import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import leaf.cosmere.surgebinding.common.registries.SurgebindingSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

public class StormWindSound extends AbstractTickableSoundInstance
{
	public StormWindSound()
	{
		super(SurgebindingSounds.HIGHSTORM_WIND.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
		this.looping = true;
		this.delay = 0;
		this.volume = 0.001f;
		this.relative = true;
		this.attenuation = Attenuation.NONE;
	}

	@Override
	public boolean canStartSilent()
	{
		return true;
	}

	@Override
	public void tick()
	{
		final float target = HighstormClientEffects.windTarget();
		volume += (target - volume) * (target > volume ? 0.08f : 0.12f);
		pitch += (HighstormClientEffects.windPitch() - pitch) * 0.05f;
		if (target <= 0 && volume < 0.004f)
		{
			stop();
		}
	}
}
