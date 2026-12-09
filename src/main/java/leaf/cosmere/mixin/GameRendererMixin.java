/*
 * File updated ~ 8 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.mixin;

import leaf.cosmere.common.fog.FogManager;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin
{
	@Inject(at = @At("RETURN"), method = "getNightVisionScale", cancellable = true)
	private static void removeNightVisionFlash(LivingEntity livingEntity, float f, CallbackInfoReturnable<Float> info)
	{
		//infinite effects have a duration of -1
		if (livingEntity.hasEffect(MobEffects.NIGHT_VISION))
		{
			info.setReturnValue(1f);
		}
	}

	@Inject(method = "tick()V", at = @At("TAIL"))
	private void tick(CallbackInfo info)
	{
		FogManager.getDensityManagerOptional().ifPresent((FogManager::tick));
	}
}
