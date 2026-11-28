package leaf.cosmere.aviar.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import leaf.cosmere.aviar.common.entity.AviarShoulders;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

//death and spectator mode still drop everything through the ServerPlayer calls
@Mixin(Player.class)
public abstract class PlayerMixin
{
	@Unique
	private static final String REMOVE =
			"Lnet/minecraft/world/entity/player/Player;removeEntitiesOnShoulder()V";

	@WrapOperation(method = "aiStep()V", at = @At(value = "INVOKE", target = REMOVE))
	private void cosmere$keepAviarOnTick(Player player, Operation<Void> original)
	{
		cosmere$removeShoulders(player, original);
	}

	@WrapOperation(
			method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At(value = "INVOKE", target = REMOVE))
	private void cosmere$keepAviarOnHurt(Player player, Operation<Void> original)
	{
		cosmere$removeShoulders(player, original);
	}

	@WrapOperation(
			method = "startAutoSpinAttack(IFLnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = REMOVE))
	private void cosmere$keepAviarOnRiptide(Player player, Operation<Void> original)
	{
		cosmere$removeShoulders(player, original);
	}

	@Unique
	private static void cosmere$removeShoulders(Player player, Operation<Void> original)
	{
		if (AviarShoulders.shouldDropAviar(player))
		{
			original.call(player);
		}
		else
		{
			AviarShoulders.removeNonAviar(player);
		}
	}
}
