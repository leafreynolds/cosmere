/*
 * File updated ~ 8 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class GameRendererMixin
{
	//modify the return, don't overwrite
	@ModifyReturnValue(method = "getNightVisionScale", at = @At("RETURN"))
	private static float removeNightVisionFlash(
			float original,
			LivingEntity livingEntity,
			float f)
	{
		return livingEntity.hasEffect(MobEffects.NIGHT_VISION) ? 1F : original;
	}
}
