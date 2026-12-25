package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//dark lower sky starts low on roshar
@Mixin(ClientLevel.ClientLevelData.class)
public class ClientLevelDataMixin
{
	private static final double ROSHAR_HORIZON = 10;

	@Inject(method = "getHorizonHeight(Lnet/minecraft/world/level/LevelHeightAccessor;)D", at = @At("HEAD"),
			cancellable = true)
	private void surgebinding$rosharHorizon(LevelHeightAccessor level, CallbackInfoReturnable<Double> cir)
	{
		if (level instanceof ClientLevel client && client.dimension().equals(SurgebindingDimensions.ROSHAR_DIM_KEY))
		{
			cir.setReturnValue(ROSHAR_HORIZON);
		}
	}
}
