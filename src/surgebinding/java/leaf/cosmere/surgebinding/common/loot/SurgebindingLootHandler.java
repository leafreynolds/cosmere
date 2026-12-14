package leaf.cosmere.surgebinding.common.loot;

import leaf.cosmere.common.loot.LootHandler;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.Set;

//own inject tables so core loads without surgebinding installed
@EventBusSubscriber(modid = Surgebinding.MODID)
public final class SurgebindingLootHandler
{
	private static final String PREFIX = "minecraft:chests/";

	private static final Set<String> INJECTED_CHESTS = Set.of(
			"ancient_city",
			"end_city_treasure",
			"stronghold_corridor",
			"woodland_mansion");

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
					Surgebinding.rl("inject/" + file),
					"surgebinding_inject"));
		}
	}
}
