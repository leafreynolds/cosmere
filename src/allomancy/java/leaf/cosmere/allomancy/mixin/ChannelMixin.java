package leaf.cosmere.allomancy.mixin;

import com.mojang.blaze3d.audio.Channel;
import leaf.cosmere.allomancy.client.mists.MistSound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Channel.class)
public abstract class ChannelMixin implements MistSound.MuffledChannel
{
	@Shadow
	@Final
	private int source;

	@Unique
	private float cosmere$rawVolume = 1F;

	@Unique
	private float cosmere$volumeScale = 1F;

	@Shadow
	public abstract void setVolume(float volume);

	//scale every volume set
	@ModifyVariable(method = "setVolume(F)V", at = @At("HEAD"), argsOnly = true)
	private float cosmere$scaleVolume(float volume)
	{
		cosmere$rawVolume = volume;
		return volume * cosmere$volumeScale;
	}

	@Override
	public void cosmere$muffle(float volumeScale, float gainHf)
	{
		cosmere$volumeScale = volumeScale;
		//first volume predates the muffle
		setVolume(cosmere$rawVolume);
		MistSound.applyLowPass(source, gainHf);
	}
}
