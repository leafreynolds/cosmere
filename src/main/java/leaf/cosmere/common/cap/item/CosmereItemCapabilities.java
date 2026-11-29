/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.common.cap.item;

import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.common.Cosmere;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.ItemCapability;

import javax.annotation.Nullable;

public final class CosmereItemCapabilities
{
	public static final ItemCapability<IInvestitureStore, Void> INVESTITURE_STORE =
			ItemCapability.createVoid(Cosmere.rl("investiture_store"), IInvestitureStore.class);

	private CosmereItemCapabilities()
	{
	}

	@Nullable
	public static IInvestitureStore getInvestitureStore(ItemStack stack)
	{
		return stack.isEmpty() ? null : stack.getCapability(INVESTITURE_STORE);
	}
}
