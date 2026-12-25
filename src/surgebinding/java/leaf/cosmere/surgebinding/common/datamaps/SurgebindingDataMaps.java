/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.datamaps;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.gems.GemData;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

public final class SurgebindingDataMaps
{
	//makes any gem item something that holds stormlight, including other mods' items
	public static final DataMapType<Item, GemData> GEM =
			DataMapType.builder(Surgebinding.rl("gem"), Registries.ITEM, GemData.CODEC)
					.synced(GemData.CODEC, false)
					.build();

	private SurgebindingDataMaps()
	{
	}
}
