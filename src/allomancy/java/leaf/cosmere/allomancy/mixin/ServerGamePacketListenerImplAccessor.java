/*
 * File created ~ 23 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerGamePacketListenerImplAccessor
{
	@Accessor("aboveGroundTickCount")
	void cosmere$setAboveGroundTickCount(int aboveGroundTickCount);
}
