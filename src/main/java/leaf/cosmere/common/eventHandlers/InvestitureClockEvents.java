/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.eventHandlers;

import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.common.registry.CosmereDataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Cosmere.MODID)
public class InvestitureClockEvents
{
	//runs after every tab has added its filled stacks
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event)
	{
		//don't let creative mode stacks drain, oops
		event.getParentEntries().forEach(InvestitureClockEvents::unsettle);
		event.getSearchEntries().forEach(InvestitureClockEvents::unsettle);
	}

	private static void unsettle(ItemStack stack)
	{
		stack.remove(CosmereDataComponents.INVESTITURE_SETTLED_AT.get());
	}

	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event)
	{
		Player player = event.getEntity();
		if (player.level().isClientSide || player.tickCount % 20 != 0)
		{
			return;
		}
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
		{
			settle(inventory.getItem(i));
		}
	}

	private static void settle(ItemStack stack)
	{
		if (stack.isEmpty() || stack.has(CosmereDataComponents.INVESTITURE_SETTLED_AT.get()))
		{
			return;
		}
		IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(stack);
		if (store != null && !store.contents().isEmpty())
		{
			stack.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), InvestitureClock.now());
		}
	}
}
