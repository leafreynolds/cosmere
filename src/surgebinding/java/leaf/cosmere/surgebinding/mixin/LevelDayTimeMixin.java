package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelDayTimeMixin implements LevelTimeAccess
{
	//server roshar and shadesmar read roshar's clock
	//sent to client by packet
	@Inject(method = "getDayTime()J", at = @At("HEAD"), cancellable = true)
	private void cosmere$rosharDayTime(CallbackInfoReturnable<Long> cir)
	{
		final Level level = (Level) (Object) this;
		if (!level.isClientSide())
		{
			RosharCapability.sky(level).ifPresent(roshar ->
					cir.setReturnValue(RosharTime.toVanilla(roshar.rosharTicks())));
		}
	}

	//override so we can target the above inject instead
	//used for sky, daylight and moon
	@Override
	public long dayTime()
	{
		return ((Level) (Object) this).getDayTime();
	}
}
