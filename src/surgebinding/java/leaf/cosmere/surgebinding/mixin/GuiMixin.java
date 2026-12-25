package leaf.cosmere.surgebinding.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import leaf.cosmere.surgebinding.client.ShardbladeHeartbeatHud;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//a dead blade summon takes over the heart row with its own beat
@Mixin(Gui.class)
public class GuiMixin
{
	private static final String RENDER_HEARTS =
			"Lnet/minecraft/client/gui/Gui;renderHearts(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;IIIIFIIIZ)V";
	private static final String RENDER_HEART =
			"Lnet/minecraft/client/gui/Gui;renderHeart(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Gui$HeartType;IIZZZ)V";

	//no regeneration wave over the beat
	@ModifyArg(method = "renderHealthLevel", at = @At(value = "INVOKE", target = RENDER_HEARTS), index = 5)
	private int cosmere$noRegenerationWave(int waveIndex)
	{
		return ShardbladeHeartbeatHud.active() ? -1 : waveIndex;
	}

	//counts hearts itself, so any number of hearts or rows works
	@Inject(method = "renderHearts", at = @At("HEAD"))
	private void cosmere$beginHeartRow(
			GuiGraphics graphics, Player player, int x, int y, int height, int waveIndex,
			float maxHealth, int health, int displayHealth, int absorption, boolean highlight, CallbackInfo ci)
	{
		ShardbladeHeartbeatHud.beginRow(maxHealth, absorption);
	}

	//each heart jumps when the beat's ripple reaches it
	@ModifyArg(method = "renderHearts", at = @At(value = "INVOKE", target = RENDER_HEART), index = 3)
	private int cosmere$heartbeatRipple(
			GuiGraphics graphics, Gui.HeartType type, int x, int y, boolean hardcore, boolean half, boolean blinking)
	{
		final int lift = type == Gui.HeartType.CONTAINER
				? ShardbladeHeartbeatHud.nextHeartLift()
				: ShardbladeHeartbeatHud.heartLift();
		return y - lift;
	}

	//no low health shiver over the beat
	@ModifyExpressionValue(
			method = "renderHearts",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I")
	)
	private int cosmere$noLowHealthShiver(int shiver)
	{
		return ShardbladeHeartbeatHud.active() ? 0 : shiver;
	}
}
