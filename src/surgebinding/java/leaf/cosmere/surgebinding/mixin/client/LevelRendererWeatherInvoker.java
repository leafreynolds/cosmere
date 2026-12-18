package leaf.cosmere.surgebinding.mixin.client;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

//lets roshar draw vanilla rain after the storm
@Mixin(LevelRenderer.class)
public interface LevelRendererWeatherInvoker
{
	@Invoker("renderSnowAndRain")
	void cosmere$renderSnowAndRain(LightTexture lightTexture, float partialTick, double camX, double camY, double camZ);
}
