package leaf.cosmere.feruchemy.common.loot;

import leaf.cosmere.common.loot.LootHandler;
import leaf.cosmere.feruchemy.common.Feruchemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.Set;

//own inject tables so core loads without feruchemy installed
@EventBusSubscriber(modid = Feruchemy.MODID)
public final class FeruchemyLootHandler
{
	private static final String PREFIX = "minecraft:chests/";

	private static final Set<String> INJECTED_CHESTS = Set.of(
			"desert_pyramid",
			"jungle_temple",
			"simple_dungeon",
			"stronghold_corridor",
			"stronghold_crossing",
			"stronghold_library",
			"village_blacksmith");

	@SubscribeEvent
	public static void lootLoad(LootTableLoadEvent evt)
	{
		String name = evt.getName().toString();
		if (!name.startsWith(PREFIX))
		{
			return;
		}

		String file = name.substring(PREFIX.length());
		if (INJECTED_CHESTS.contains(file))
		{
			evt.getTable().addPool(LootHandler.getInjectPool(
					Feruchemy.rl("inject/" + file),
					"feruchemy_inject"));
		}
	}
}
