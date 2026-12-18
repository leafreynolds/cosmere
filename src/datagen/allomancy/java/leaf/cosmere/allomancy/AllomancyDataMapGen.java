/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy;

import leaf.cosmere.allomancy.common.datamaps.AllomancyDataMaps;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.DataMapProvider;

import java.util.concurrent.CompletableFuture;

//allomancy:burn_time entries, one per metal's allomancy power
public class AllomancyDataMapGen extends DataMapProvider
{
	public AllomancyDataMapGen(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider)
	{
		super(packOutput, lookupProvider);
	}

	@Override
	protected void gather(HolderLookup.Provider provider)
	{
		var burnTimes = builder(AllomancyDataMaps.BURN_TIME);

		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (!metalType.hasAssociatedManifestation())
			{
				continue;
			}
			Manifestation manifestation = Manifestations.ManifestationTypes.ALLOMANCY.getManifestation(metalType.getID());
			burnTimes.add(CosmereAPI.manifestationRegistry().wrapAsHolder(manifestation), new AllomancyDataMaps.BurnTime(secondsPerNugget(metalType)), false);
		}
	}

	private static int secondsPerNugget(Metals.MetalType metalType)
	{
		return switch (metalType)
		{
			case TIN -> 900;
			case COPPER -> 600;
			case BRONZE, CADMIUM -> 450;
			case IRON, STEEL, ZINC, BRASS -> 300;
			case PEWTER, BENDALLOY, GOLD, ELECTRUM -> 150;
			//aluminum, duralumin, chromium and nicrosil burn out fast by their own rules
			case ALUMINUM, DURALUMIN, CHROMIUM, NICROSIL, ATIUM -> 30;
			default -> AllomancyDataMaps.DEFAULT_SECONDS_PER_NUGGET;
		};
	}
}
