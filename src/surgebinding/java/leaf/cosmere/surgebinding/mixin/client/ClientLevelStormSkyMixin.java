package leaf.cosmere.surgebinding.mixin.client;

import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//sky and light darken under storms
@Mixin(ClientLevel.class)
public abstract class ClientLevelStormSkyMixin
{
	@Unique
	private float cosmere$stormDarkness(float partialTick)
	{
		if (!RosharCapability.isRoshar((ClientLevel) (Object) this))
		{
			return 0;
		}
		return HighstormClientEffects.darkness(partialTick);
	}

	@Unique
	private static Vec3 cosmere$slate(Vec3 colour, float mix)
	{
		final double lum = (colour.x * 0.3 + colour.y * 0.59 + colour.z * 0.11) * 0.45;
		return colour.lerp(new Vec3(lum, lum * 1.03, lum * 1.12), mix);
	}

	@Inject(method = "getSkyDarken(F)F", at = @At("RETURN"), cancellable = true)
	private void cosmere$stormSkyDarken(float partialTick, CallbackInfoReturnable<Float> cir)
	{
		final float dark = cosmere$stormDarkness(partialTick);
		if (dark > 0.001f)
		{
			final float value = cir.getReturnValue();
			cir.setReturnValue(0.2f + (value - 0.2f) * (1 - 0.6f * dark));
		}
	}

	@Inject(method = "getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;",
			at = @At("RETURN"), cancellable = true)
	private void cosmere$stormSkyColor(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir)
	{
		final float dark = cosmere$stormDarkness(partialTick);
		if (dark > 0.001f)
		{
			cir.setReturnValue(cosmere$slate(cir.getReturnValue(), dark * 0.85f));
		}
	}

	@Inject(method = "getCloudColor(F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
	private void cosmere$stormCloudColor(float partialTick, CallbackInfoReturnable<Vec3> cir)
	{
		final float dark = cosmere$stormDarkness(partialTick);
		if (dark > 0.001f)
		{
			cir.setReturnValue(cosmere$slate(cir.getReturnValue(), dark * 0.7f));
		}
	}
}
