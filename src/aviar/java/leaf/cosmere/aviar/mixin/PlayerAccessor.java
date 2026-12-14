package leaf.cosmere.aviar.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

//the shoulder setters are protected, respawn and the hop on time are private
@Mixin(Player.class)
public interface PlayerAccessor
{
	@Invoker("setShoulderEntityLeft")
	void cosmere$setShoulderEntityLeft(CompoundTag tag);

	@Invoker("setShoulderEntityRight")
	void cosmere$setShoulderEntityRight(CompoundTag tag);

	@Invoker("respawnEntityOnShoulder")
	void cosmere$respawnEntityOnShoulder(CompoundTag tag);

	@Accessor("timeEntitySatOnShoulder")
	long cosmere$getTimeEntitySatOnShoulder();
}
