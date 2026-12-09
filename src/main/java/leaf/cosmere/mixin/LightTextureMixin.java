/*
 * File updated ~ 20 - 12 - 2024 ~ Leaf
 */

package leaf.cosmere.mixin;

import leaf.cosmere.client.NightVisionHelper;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LightTexture.class)
public class LightTextureMixin
{
	//local 9 is the night vision float
	//max over the stored value
	@ModifyVariable(
			method = "updateLightTexture(F)V",
			at = @At("STORE"),
			index = 9)
	private float cosmere$nightVision(float incoming, float partialTick)
	{
		return Math.max(incoming, NightVisionHelper.value(partialTick));
	}
}
