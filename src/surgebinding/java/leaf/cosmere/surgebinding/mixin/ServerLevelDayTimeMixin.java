package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class ServerLevelDayTimeMixin
{
	//time set and sleeping move roshar's clock, not the overworld's
	@Inject(method = "setDayTime(J)V", at = @At("HEAD"), cancellable = true)
	private void cosmere$setRosharDayTime(long vanillaTime, CallbackInfo ci)
	{
		final ServerLevel level = (ServerLevel) (Object) this;
		RosharCapability.get(level).ifPresent(roshar ->
		{
			long ticks = RosharTime.ticksForTimeSet(roshar.rosharTicks(), vanillaTime);
			roshar.setRosharTicks(ticks);
			ci.cancel();
		});
	}

	//clients smooth the sky at roshar's speed
	@Inject(method = "getDayTimePerTick()F", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharDayTimePerTick(CallbackInfoReturnable<Float> cir)
	{
		final ServerLevel level = (ServerLevel) (Object) this;
		if (RosharCapability.isRoshar(level) || RosharCapability.isShadesmar(level))
		{
			cir.setReturnValue(RosharTime.VANILLA_PER_TICK);
		}
	}

	@Inject(method = "getDayTimeFraction()F", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharDayTimeFraction(CallbackInfoReturnable<Float> cir)
	{
		final ServerLevel level = (ServerLevel) (Object) this;
		RosharCapability.sky(level).ifPresent(roshar ->
				cir.setReturnValue(RosharTime.vanillaFraction(roshar.rosharTicks())));
	}
}
