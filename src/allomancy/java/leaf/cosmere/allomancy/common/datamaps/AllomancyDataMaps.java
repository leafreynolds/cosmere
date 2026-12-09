/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.common.datamaps;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

public final class AllomancyDataMaps
{
	//how long one nugget lasts at a normal burn. every nugget holds the same investiture, so this is how fast a metal spends it
	//canon has stronger allomancers burning faster too,
	// todo - decide if we should too? https://wob.coppermind.net/events/120/#e1901
	public record BurnTime(int secondsPerNugget)
	{
		public static final Codec<BurnTime> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.intRange(1, Integer.MAX_VALUE).fieldOf("seconds_per_nugget").forGetter(BurnTime::secondsPerNugget)
		).apply(instance, BurnTime::new));
	}

	//used until a datapack gives the metal a burn time
	public static final int DEFAULT_SECONDS_PER_NUGGET = 300;

	@SuppressWarnings("unchecked")
	public static final DataMapType<Manifestation, BurnTime> BURN_TIME =
			DataMapType.builder(ResourceLocation.fromNamespaceAndPath(Allomancy.MODID, "burn_time"), (ResourceKey<Registry<Manifestation>>) CosmereAPI.manifestationRegistryName(), BurnTime.CODEC)
					.synced(BurnTime.CODEC, false)
					.build();

	private AllomancyDataMaps()
	{
	}

	public static int secondsPerNugget(Metals.MetalType metal)
	{
		Manifestation manifestation = Manifestations.ManifestationTypes.ALLOMANCY.getManifestation(metal.getID());
		BurnTime burnTime = manifestation == null ? null
		                                          : CosmereAPI.manifestationRegistry().wrapAsHolder(manifestation).getData(BURN_TIME);
		return burnTime != null ? burnTime.secondsPerNugget() : DEFAULT_SECONDS_PER_NUGGET;
	}
}
