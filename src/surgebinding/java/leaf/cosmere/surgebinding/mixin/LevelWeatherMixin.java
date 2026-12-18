package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttachments;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//roshar only rains through the weeping, never with overworld weather
@Mixin(Level.class)
public abstract class LevelWeatherMixin
{
	@Unique
	private static float cosmere$rosharRain(Level level)
	{
		return level.getData(SurgebindingAttachments.ROSHAR.get()).weepingRain();
	}

	@Inject(method = "getRainLevel(F)F", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharRainLevel(float partialTick, CallbackInfoReturnable<Float> cir)
	{
		final Level level = (Level) (Object) this;
		if (RosharCapability.isRoshar(level))
		{
			cir.setReturnValue(cosmere$rosharRain(level));
		}
	}

	@Inject(method = "isRaining()Z", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharRaining(CallbackInfoReturnable<Boolean> cir)
	{
		final Level level = (Level) (Object) this;
		if (RosharCapability.isRoshar(level))
		{
			cir.setReturnValue(cosmere$rosharRain(level) > 0.2f);
		}
	}

	@Inject(method = "getThunderLevel(F)F", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharThunderLevel(float partialTick, CallbackInfoReturnable<Float> cir)
	{
		if (RosharCapability.isRoshar((Level) (Object) this))
		{
			cir.setReturnValue(0f);
		}
	}

	@Inject(method = "isThundering()Z", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharThundering(CallbackInfoReturnable<Boolean> cir)
	{
		if (RosharCapability.isRoshar((Level) (Object) this))
		{
			cir.setReturnValue(false);
		}
	}
}
