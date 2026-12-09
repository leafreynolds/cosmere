/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.hemalurgy.common.eventHandlers;

import leaf.cosmere.hemalurgy.common.Hemalurgy;
import leaf.cosmere.hemalurgy.common.capabilities.HemalurgyItemCapabilities;
import leaf.cosmere.hemalurgy.common.items.IHemalurgicInfo;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyDataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

//a spike with no removed time doesn't leak, so filled spikes in creative tabs keep their full strength
//and start leaking once they're loose in a player's inventory
@EventBusSubscriber(modid = Hemalurgy.MODID)
public class SpikeLeakEvents
{
	//lowest so it runs after every tab has added its filled spikes
	//the sets are only iterated after this, so changing a stack in place is safe
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event)
	{
		event.getParentEntries().forEach(SpikeLeakEvents::stopLeak);
		event.getSearchEntries().forEach(SpikeLeakEvents::stopLeak);
	}

	private static void stopLeak(ItemStack stack)
	{
		stack.remove(HemalurgyDataComponents.SPIKE_REMOVED_AT.get());
	}

	//worn spikes are in a body and live in curio slots, so only the inventory is checked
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
			startLeak(inventory.getItem(i));
		}
	}

	private static void startLeak(ItemStack stack)
	{
		if (stack.isEmpty()
				|| !stack.has(HemalurgyDataComponents.SPIKE_POWERS.get())
				|| stack.has(HemalurgyDataComponents.SPIKE_REMOVED_AT.get()))
		{
			return;
		}
		IHemalurgicInfo spike = HemalurgyItemCapabilities.getSpike(stack);
		if (spike != null)
		{
			spike.leaveBody(stack);
		}
	}
}
