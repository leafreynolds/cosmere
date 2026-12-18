package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.surgebinding.common.eventHandlers.HighstormGroundEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelPrecipitationMixin
{
	//storm ground passes share snow's column
	@Inject(method = "tickPrecipitation(Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"))
	private void cosmere$highstormGround(BlockPos pos, CallbackInfo ci)
	{
		HighstormGroundEventHandler.onPrecipitationTick((ServerLevel) (Object) this, pos);
	}
}
