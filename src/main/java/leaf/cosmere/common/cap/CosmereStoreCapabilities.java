/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.cap;

import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.common.Cosmere;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;

import javax.annotation.Nullable;

//investiture stores on blocks,
// the item one lives in CosmereItemCapabilities
public final class CosmereStoreCapabilities
{
	//the side is the face being drawn from, null for the block as a whole
	public static final BlockCapability<IInvestitureStore, Direction> BLOCK =
			BlockCapability.createSided(Cosmere.rl("investiture_store"), IInvestitureStore.class);

	private CosmereStoreCapabilities()
	{
	}

	@Nullable
	public static IInvestitureStore getBlockStore(Level level, BlockPos pos, @Nullable Direction side)
	{
		return level.getCapability(BLOCK, pos, side);
	}
}
