/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.Optional;

public final class CurioTestHelper
{
	private CurioTestHelper()
	{
	}

	//puts the stack in the first slot of that curio type and hands back what the slot now holds
	public static ItemStack equip(GameTestHelper helper, LivingEntity entity, String slot, ItemStack stack)
	{
		Optional<ICurioStacksHandler> handler = CuriosApi.getCuriosInventory(entity).flatMap(curios -> curios.getStacksHandler(slot));
		if (handler.isEmpty() || handler.get().getSlots() == 0)
		{
			helper.fail(entity.getName().getString() + " has no " + slot + " curio slot");
		}
		handler.get().getStacks().setStackInSlot(0, stack);
		return handler.get().getStacks().getStackInSlot(0);
	}
}
