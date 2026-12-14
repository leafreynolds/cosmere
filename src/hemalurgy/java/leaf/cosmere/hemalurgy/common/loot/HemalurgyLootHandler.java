package leaf.cosmere.hemalurgy.common.loot;

import leaf.cosmere.common.loot.LootHandler;
import leaf.cosmere.hemalurgy.common.Hemalurgy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.Set;

//own inject tables so core loads without hemalurgy installed
@EventBusSubscriber(modid = Hemalurgy.MODID)
public final class HemalurgyLootHandler
{
	private static final String PREFIX = "minecraft:chests/";

	private static final Set<String> INJECTED_CHESTS = Set.of(
			"ancient_city",
			"bastion_bridge",
			"bastion_other",
			"bastion_treasure",
			"desert_pyramid",
			"end_city_treasure",
			"jungle_temple",
			"simple_dungeon",
			"spawn_bonus_chest",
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
		if (!INJECTED_CHESTS.contains(file))
		{
			return;
		}

		//spikes double as metalminds, the charged variant only loads with feruchemy
		String folder = ModList.get().isLoaded("feruchemy")
		                ? "inject/with_feruchemy/"
		                : "inject/";
		evt.getTable().addPool(LootHandler.getInjectPool(
				Hemalurgy.rl(folder + file),
				"hemalurgy_inject"));
	}
}
