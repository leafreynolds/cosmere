/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.Planet;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.datamaps.SurgebindingDataMaps;
import leaf.cosmere.surgebinding.common.gems.GemData;
import leaf.cosmere.surgebinding.common.gems.GemForm;
import leaf.cosmere.surgebinding.common.gems.Gems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.data.DataMapProvider;

import java.util.concurrent.CompletableFuture;

public class SurgebindingDataMapGen extends DataMapProvider
{
	public SurgebindingDataMapGen(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider)
	{
		super(packOutput, lookupProvider);
	}

	@Override
	protected void gather(HolderLookup.Provider provider)
	{
		builder(CosmereDataMaps.DIMENSION_PLANET)
				.add(ResourceKey.create(Registries.DIMENSION_TYPE, Surgebinding.rl("roshar_type")), Planet.ROSHAR, false);

		//gems from outside the mod count as small uncut stones, so common ones don't turn into piles of spheres
		builder(SurgebindingDataMaps.GEM)
				.add(Items.EMERALD.builtInRegistryHolder(), smallUncut(Roshar.Gemstone.EMERALD), false)
				.add(Items.AMETHYST_SHARD.builtInRegistryHolder(), smallUncut(Roshar.Gemstone.AMETHYST), false)
				.add(Items.DIAMOND.builtInRegistryHolder(), smallUncut(Roshar.Gemstone.DIAMOND), false);

		//husks don't burn as well as wood
		builder(NeoForgeDataMaps.FURNACE_FUELS)
				.add(
						SurgebindingItems.ROCKBUD_HUSK.get().builtInRegistryHolder(),
						new FurnaceFuel(150),
						false
				);
	}

	private static GemData smallUncut(Roshar.Gemstone gem)
	{
		return new GemData(gem, GemForm.UNCUT, Gems.SMALL_VOLUME);
	}
}
