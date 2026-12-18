/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.tools;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Metals;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import leaf.cosmere.common.datamaps.SpikeProperties;
import leaf.cosmere.common.investiture.MetalStorage;
import leaf.cosmere.tools.common.registries.ToolsItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.DataMapProvider;

import java.util.concurrent.CompletableFuture;

//cosmere metals as spikes/metalminds
public class ToolsDataMapGen extends DataMapProvider
{
	public ToolsDataMapGen(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider)
	{
		super(packOutput, lookupProvider);
	}

	@Override
	protected void gather(HolderLookup.Provider provider)
	{
		var spikes = builder(CosmereDataMaps.SPIKE);
		var metalminds = builder(CosmereDataMaps.METALMIND);

		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (!metalType.hasMaterialItem())
			{
				continue;
			}

			if (metalType.hasHemalurgicEffect())
			{
				spikes.add(ToolsItems.METAL_SWORDS.get(metalType).get().builtInRegistryHolder(), new SpikeProperties(metalType, 2 * MetalStorage.NUGGETS_PER_INGOT), false);
				spikes.add(ToolsItems.METAL_AXES.get(metalType).get().builtInRegistryHolder(), new SpikeProperties(metalType, 3 * MetalStorage.NUGGETS_PER_INGOT), false);
				spikes.add(ToolsItems.METAL_PICKAXES.get(metalType).get().builtInRegistryHolder(), new SpikeProperties(metalType, 3 * MetalStorage.NUGGETS_PER_INGOT), false);
				spikes.add(ToolsItems.METAL_SHOVEL.get(metalType).get().builtInRegistryHolder(), new SpikeProperties(metalType, MetalStorage.NUGGETS_PER_INGOT), false);
				spikes.add(ToolsItems.METAL_HOE.get(metalType).get().builtInRegistryHolder(), new SpikeProperties(metalType, 2 * MetalStorage.NUGGETS_PER_INGOT), false);
			}

			if (metalType.hasFeruchemicalEffect())
			{
				metalminds.add(ToolsItems.METAL_HELMETS.get(metalType).get().builtInRegistryHolder(), new MetalmindProperties(metalType, 5 * MetalStorage.NUGGETS_PER_INGOT), false);
				metalminds.add(ToolsItems.METAL_CHESTPLATES.get(metalType).get().builtInRegistryHolder(), new MetalmindProperties(metalType, 8 * MetalStorage.NUGGETS_PER_INGOT), false);
				metalminds.add(ToolsItems.METAL_LEGGINGS.get(metalType).get().builtInRegistryHolder(), new MetalmindProperties(metalType, 7 * MetalStorage.NUGGETS_PER_INGOT), false);
				metalminds.add(ToolsItems.METAL_BOOTS.get(metalType).get().builtInRegistryHolder(), new MetalmindProperties(metalType, 4 * MetalStorage.NUGGETS_PER_INGOT), false);
			}
		}
	}
}
