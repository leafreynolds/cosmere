/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.BiomeDeferredRegister;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.biome.OverworldBiomes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.List;
import java.util.stream.Stream;

public class SurgebindingBiomes
{
	public static final BiomeDeferredRegister BIOMES = new BiomeDeferredRegister(Surgebinding.MODID);

	//public static final BiomeRegistryObject<Biome> ROSHAR_BIOME = BIOMES.register("roshar_biome", OverworldBiomes::stonyPeaks);


	public static final ResourceKey<Biome> ROSHAR_BIOME_KEY = ResourceKey.create(Registries.BIOME, Surgebinding.rl("roshar_biome"));
	//roshar map biomes by country
	public static final List<ResourceKey<Biome>> ROSHAR_MAP_BIOMES = Stream.of(
					"ocean", "reshi_sea", "shore", "river",
					"purelake", "purelake_islands",
					"shinovar", "shinovar_plains", "shinovar_orchards", "shinovar_highlands",
					"misted_foothills", "misted_mountains", "misted_summits",
					"iri", "iri_hills", "iri_peaks",
					"babatharnam", "babatharnam_jungle", "babatharnam_highlands",
					"reshi_isles", "reshi_jungle", "reshi_highlands", "reshi_shore",
					"makabak", "makabak_scrub", "makabak_mesa",
					"urithiru_slopes", "urithiru_peaks", "urithiru_summit",
					"jah_keved", "jah_keved_forest", "jah_keved_hills",
					"herdaz", "herdaz_hills", "herdaz_crags",
					"horneater_foothills", "horneater_peaks", "horneater_summits", "horneater_oceans",
					"alethkar", "alethkar_hills", "alethkar_crags",
					"unclaimed_lowlands", "unclaimed_hills", "unclaimed_crags",
					"shattered_plains", "shattered_chasms", "warcamp_forest",
					"frostlands", "frostlands_crags", "frostlands_shore", "frostlands_river",
					"thaylenah", "thaylenah_highlands",
					"aimia", "aimia_highlands",
					"sea_of_spears",
					"sunmaker_mountains", "sunmaker_peaks",
					"kharbranth", "kharbranth_heights")
			.map(name -> ResourceKey.create(Registries.BIOME, Surgebinding.rl(name)))
			.toList();

	public static final List<ResourceKey<Biome>> SHADESMAR_BIOMES = Stream.of(
					"shadesmar_obsidian_plains", "shadesmar_bead_sea")
			.map(name -> ResourceKey.create(Registries.BIOME, Surgebinding.rl(name)))
			.toList();

	public static final ResourceKey<NoiseGeneratorSettings> ROSHAR_NOISE_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, Surgebinding.rl("roshar_biome"));


	public static void bootstrapBiomes(BootstrapContext<Biome> context)
	{
		HolderGetter<ConfiguredWorldCarver<?>> carverGetter = context.lookup(Registries.CONFIGURED_CARVER);
		HolderGetter<PlacedFeature> placedFeatureGetter = context.lookup(Registries.PLACED_FEATURE);

		register(context, ROSHAR_BIOME_KEY, OverworldBiomes.stonyPeaks(placedFeatureGetter, carverGetter));
	}

	private static void register(BootstrapContext<Biome> context, ResourceKey<Biome> key, Biome biome)
	{
		context.register(key, biome);
	}
}
