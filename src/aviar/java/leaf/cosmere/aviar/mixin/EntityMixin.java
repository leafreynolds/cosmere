/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.mixin;

import leaf.cosmere.aviar.client.HostileTargets;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin
{

	@Inject(method = "isCurrentlyGlowing()Z", at = @At("RETURN"), cancellable = true)
	private void handleIsGlowing(CallbackInfoReturnable<Boolean> cir)
	{
		Entity e = (Entity) (Object) this;

		if (!e.level().isClientSide || cir.getReturnValue())
		{
			return;
		}

		if (e instanceof Mob && HostileTargets.contains(e.getId()))
		{
			cir.setReturnValue(true);
		}
	}
}
