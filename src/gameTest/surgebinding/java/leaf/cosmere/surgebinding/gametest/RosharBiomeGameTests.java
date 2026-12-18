package leaf.cosmere.surgebinding.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.Reader;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//roshar biome climate, spawns, features and ground match the books
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class RosharBiomeGameTests
{
	private static final BlockPos SEA = new BlockPos(0, 64, 0);
	//plateau sits at y 250, its peaks climb past this
	private static final int URITHIRU_SNOW_LINE = 280;

	private static Biome biome(GameTestHelper helper, String name)
	{
		Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
		return biomes.getOrThrow(ResourceKey.create(Registries.BIOME, Surgebinding.rl(name)));
	}

	private static Set<String> features(Biome biome)
	{
		Set<String> out = new HashSet<>();
		biome.getGenerationSettings().features().forEach(step -> step.stream()
				.map(Holder::unwrapKey)
				.forEach(k -> k.ifPresent(key -> out.add(key.location().toString()))));
		return out;
	}

	private static boolean spawns(Biome biome, MobCategory category, EntityType<?> type)
	{
		return biome.getMobSettings().getMobs(category).unwrap().stream()
				.map(MobSpawnSettings.SpawnerData.class::cast)
				.anyMatch(s -> s.type == type);
	}

	private static float downfall(Biome biome)
	{
		return biome.getModifiedClimateSettings().downfall();
	}

	private static int green(Biome biome)
	{
		int rgb = biome.getSpecialEffects().getGrassColorOverride().orElse(0);
		return ((rgb >> 8) & 0xFF) - ((rgb >> 16) & 0xFF);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void noSurfaceLavaOnRoshar(GameTestHelper helper)
	{
		for (ResourceKey<Biome> key : SurgebindingBiomes.ROSHAR_MAP_BIOMES)
		{
			Set<String> f = features(biome(helper, key.location().getPath()));
			helper.assertFalse(f.contains("minecraft:lake_lava_surface"),
					key.location() + " should have no surface lava lakes");
		}
		for (String n : List.of("urithiru_slopes", "urithiru_peaks", "urithiru_summit"))
		{
			helper.assertFalse(features(biome(helper, n)).contains("minecraft:spring_lava"),
					n + " should have no lava springs");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void climateMatchesTheBooks(GameTestHelper helper)
	{
		Biome alethkar = biome(helper, "alethkar");
		//the plains are frostlands, colder than alethkar, still rain not snow
		for (String n : List.of("shattered_plains", "shattered_chasms", "warcamp_forest"))
		{
			Biome b = biome(helper, n);
			helper.assertTrue(b.getBaseTemperature() < alethkar.getBaseTemperature(), n + " should be colder");
			helper.assertTrue(b.warmEnoughToRain(SEA.above(40)), n + " should rain, not snow");
		}
		helper.assertTrue(downfall(biome(helper, "shattered_plains")) > downfall(biome(helper, "alethkar")),
				"the plains should be moister than the west");

		//the frostlands are cold ground, no snowfield, ice spikes or spruce
		Biome frost = biome(helper, "frostlands");
		helper.assertTrue(frost.warmEnoughToRain(SEA), "frostlands lowlands should not snow over");
		helper.assertTrue(frost.getBaseTemperature() < alethkar.getBaseTemperature(), "frostlands colder");
		Set<String> ff = features(frost);
		for (String bad : List.of("minecraft:ice_spike", "minecraft:ice_patch", "minecraft:trees_snowy"))
		{
			helper.assertFalse(ff.contains(bad), "frostlands should not place " + bad);
		}

		//makabak takes the weeping, warm but cooler than iri
		Biome iri = biome(helper, "iri");
		for (String n : List.of("makabak", "makabak_scrub", "makabak_mesa"))
		{
			Biome b = biome(helper, n);
			helper.assertTrue(b.hasPrecipitation(), n + " should get the weeping");
			helper.assertTrue(b.getBaseTemperature() < iri.getBaseTemperature(), n + " should be cooler than iri");
			helper.assertTrue(b.getBaseTemperature() > alethkar.getBaseTemperature(), n + " should be warm");
			Set<String> f = features(b);
			helper.assertFalse(f.contains("minecraft:trees_savanna"), n + " should grow no acacia");
		}

		//iri is warm and lush, no snow on its peaks
		Biome peaks = biome(helper, "iri_peaks");
		helper.assertFalse(peaks.coldEnoughToSnow(SEA.atY(250)), "iri peaks should never snow");
		helper.assertTrue(downfall(iri) >= 0.8f, "iri should be rainy");
		helper.assertTrue(green(iri) > green(biome(helper, "jah_keved")), "iri grass should be lush");

		//thaylenah is cold, snow only up high
		helper.assertTrue(biome(helper, "thaylenah").warmEnoughToRain(SEA), "thaylen coast should not snow");
		helper.assertTrue(biome(helper, "thaylenah").getBaseTemperature() < 0.4f, "thaylenah should be cold");
		helper.assertTrue(biome(helper, "thaylenah_highlands").coldEnoughToSnow(SEA.atY(90)),
				"thaylen mountains should snow");

		//urithiru's plaza stays bare, snow only on the peaks above it
		for (String n : List.of("urithiru_slopes", "urithiru_peaks", "urithiru_summit"))
		{
			Biome b = biome(helper, n);
			helper.assertTrue(b.warmEnoughToRain(SEA.atY(262)), n + " plaza should not snow over");
			helper.assertTrue(b.coldEnoughToSnow(SEA.atY(300)), n + " peaks should snow");
		}

		//aimia is cold and barren, no snow attested
		for (String n : List.of("aimia", "aimia_highlands"))
		{
			Biome b = biome(helper, n);
			helper.assertTrue(b.getBaseTemperature() <= 0.3f, n + " should be cold");
			helper.assertTrue(b.warmEnoughToRain(SEA), n + " should not snow");
			Set<String> f = features(b);
			helper.assertFalse(f.contains("minecraft:patch_dead_bush") || f.contains("minecraft:forest_rock"),
					n + " should be barren");
		}

		//herdaz is greener than jah keved, short of shinovar
		Biome herdaz = biome(helper, "herdaz");
		helper.assertTrue(green(herdaz) > green(biome(helper, "jah_keved_forest")), "herdaz greener than jah keved");
		helper.assertTrue(green(herdaz) < green(biome(helper, "shinovar")), "herdaz less green than shinovar");
		helper.assertTrue(downfall(herdaz) > downfall(biome(helper, "jah_keved")), "herdaz wetter than jah keved");
		for (String n : List.of("herdaz", "herdaz_hills", "herdaz_crags", "misted_foothills"))
		{
			Set<String> f = features(biome(helper, n));
			helper.assertFalse(f.contains("minecraft:trees_windswept_hills") || f.contains("minecraft:patch_dead_bush"),
					n + " should grow no earth spruce or dead bush");
		}

		//the horneater peaks cast a rain shadow west over jah keved
		helper.assertTrue(downfall(biome(helper, "jah_keved_hills")) < downfall(alethkar),
				"jah keved by the peaks should be drier than alethkar");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void rosharLifeSpawns(GameTestHelper helper)
	{
		helper.assertTrue(spawns(biome(helper, "horneater_foothills"), MobCategory.CREATURE,
				helper.getLevel().registryAccess().registryOrThrow(Registries.ENTITY_TYPE)
						.get(Surgebinding.rl("chull"))), "chulls should breed on the horneater slopes");
		for (String n : List.of("purelake", "purelake_islands", "reshi_sea", "ocean"))
		{
			helper.assertFalse(biome(helper, n).getMobSettings().getMobs(MobCategory.WATER_AMBIENT).isEmpty(),
					n + " should have fish");
		}
		helper.assertTrue(spawns(biome(helper, "shinovar_highlands"), MobCategory.CREATURE, EntityType.GOAT),
				"shin highlands should have goats");
		for (String n : List.of("shinovar", "shinovar_plains", "shinovar_orchards", "shinovar_highlands"))
		{
			helper.assertFalse(spawns(biome(helper, n), MobCategory.CREATURE, EntityType.PIG),
					n + " should have no pigs");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chasmsHoldStagnantPools(GameTestHelper helper)
	{
		Registry<PlacedFeature> placed = helper.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
		helper.assertTrue(placed.containsKey(Surgebinding.rl("chasm_pool")), "chasm pool should be registered");
		Set<String> f = features(biome(helper, "shattered_chasms"));
		helper.assertTrue(f.contains("surgebinding:chasm_pool"), "chasm floors should get pools");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void groundMatchesTheBooks(GameTestHelper helper)
	{
		JsonObject roshar = json(helper, "worldgen/noise_settings/roshar_biome.json");
		//warm iri peaks carry no snow
		helper.assertFalse(blocksFor(roshar, "iri_peaks").contains("minecraft:snow_block"), "iri peaks snow");
		//aimia highlands are barren
		Set<String> aimia = blocksFor(roshar, "aimia_highlands");
		helper.assertFalse(aimia.contains("minecraft:grass_block"), "aimia highlands should grow no grass");
		//frostlands ground is cold rock, gravel and snow, never soil
		Set<String> frost = blocksFor(roshar, "frostlands");
		helper.assertTrue(frost.contains("minecraft:snow_block") && frost.contains("minecraft:gravel"),
				"frostlands should be cold ground, got " + frost);
		for (String soil : List.of("minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt"))
		{
			helper.assertFalse(frost.contains(soil), "frostlands ground should hold no " + soil);
		}
		//ore dirt blobs break through frostlands slopes
		for (String n : List.of("frostlands", "frostlands_crags", "frostlands_shore", "frostlands_river"))
		{
			helper.assertFalse(features(biome(helper, n)).contains("minecraft:ore_dirt"), n + " should place no dirt");
		}
		//purelake bed is rock ridges
		helper.assertTrue(blocksFor(roshar, "purelake").contains("minecraft:stone"), "purelake bed should be rock");
		//bare unclaimed ground is brown stone
		for (String n : List.of("unclaimed_hills", "unclaimed_lowlands"))
		{
			helper.assertTrue(blocksFor(roshar, n).contains("minecraft:brown_terracotta"), n + " bare ground brown");
		}
		helper.assertTrue(!blocksFor(roshar, "warcamp_forest").isEmpty(), "warcamp forest needs a surface rule");
		//urithiru's plaza and plateau are bare stone, snow only up on the peaks
		for (String n : List.of("urithiru_slopes", "urithiru_peaks", "urithiru_summit"))
		{
			JsonObject rule = ruleFor(roshar.get("surface_rule"), "surgebinding:" + n);
			helper.assertTrue(rule != null, n + " needs a surface rule");
			helper.assertFalse(snowBelow(rule.get("then_run"), URITHIRU_SNOW_LINE), n + " snows on the plaza");
		}
		//shadesmar ground is plain glassy obsidian
		JsonObject shadesmar = json(helper, "worldgen/noise_settings/shadesmar.json");
		Set<String> all = new HashSet<>();
		collect(shadesmar.get("surface_rule"), all);
		helper.assertFalse(all.contains("minecraft:crying_obsidian"), "shadesmar should not weep");
		helper.succeed();
	}

	private static JsonObject json(GameTestHelper helper, String path)
	{
		ResourceLocation rl = Surgebinding.rl(path);
		try (Reader reader = helper.getLevel().getServer().getResourceManager().getResourceOrThrow(rl).openAsReader())
		{
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not read " + rl, e);
		}
	}

	//first surface rule that names the biome, the one that wins
	private static JsonObject ruleFor(JsonElement e, String biome)
	{
		if (e.isJsonArray())
		{
			for (JsonElement c : e.getAsJsonArray())
			{
				JsonObject found = ruleFor(c, biome);
				if (found != null)
				{
					return found;
				}
			}
			return null;
		}
		if (!e.isJsonObject())
		{
			return null;
		}
		JsonObject o = e.getAsJsonObject();
		JsonElement test = o.get("if_true");
		if (test != null && test.isJsonObject() && test.getAsJsonObject().has("biome_is"))
		{
			for (JsonElement b : test.getAsJsonObject().getAsJsonArray("biome_is"))
			{
				if (b.getAsString().equals(biome))
				{
					return o;
				}
			}
			return null;
		}
		for (var en : o.entrySet())
		{
			JsonObject found = ruleFor(en.getValue(), biome);
			if (found != null)
			{
				return found;
			}
		}
		return null;
	}

	//true if snow can be placed without a y_above gate at or over the line
	private static boolean snowBelow(JsonElement e, int line)
	{
		if (e.isJsonArray())
		{
			for (JsonElement c : e.getAsJsonArray())
			{
				if (snowBelow(c, line))
				{
					return true;
				}
			}
			return false;
		}
		if (!e.isJsonObject())
		{
			return false;
		}
		JsonObject o = e.getAsJsonObject();
		JsonElement test = o.get("if_true");
		if (test != null && test.isJsonObject()
				&& "minecraft:y_above".equals(test.getAsJsonObject().get("type").getAsString())
				&& test.getAsJsonObject().getAsJsonObject("anchor").has("absolute")
				&& test.getAsJsonObject().getAsJsonObject("anchor").get("absolute").getAsInt() >= line)
		{
			return false;
		}
		if (o.has("result_state")
				&& "minecraft:snow_block".equals(o.getAsJsonObject("result_state").get("Name").getAsString()))
		{
			return true;
		}
		for (var en : o.entrySet())
		{
			if (snowBelow(en.getValue(), line))
			{
				return true;
			}
		}
		return false;
	}

	//every block the surface rule can place for one biome
	private static Set<String> blocksFor(JsonObject settings, String biome)
	{
		Set<String> out = new HashSet<>();
		find(settings.get("surface_rule"), "surgebinding:" + biome, out);
		return out;
	}

	private static void find(JsonElement e, String biome, Set<String> out)
	{
		if (e.isJsonArray())
		{
			e.getAsJsonArray().forEach(c -> find(c, biome, out));
			return;
		}
		if (!e.isJsonObject())
		{
			return;
		}
		JsonObject o = e.getAsJsonObject();
		JsonElement test = o.get("if_true");
		if (test != null && test.isJsonObject() && test.getAsJsonObject().has("biome_is"))
		{
			JsonArray list = test.getAsJsonObject().getAsJsonArray("biome_is");
			for (JsonElement b : list)
			{
				if (b.getAsString().equals(biome))
				{
					collect(o.get("then_run"), out);
				}
			}
			return;
		}
		o.entrySet().forEach(en -> find(en.getValue(), biome, out));
	}

	private static void collect(JsonElement e, Set<String> out)
	{
		if (e.isJsonArray())
		{
			e.getAsJsonArray().forEach(c -> collect(c, out));
		}
		else if (e.isJsonObject())
		{
			JsonObject o = e.getAsJsonObject();
			if (o.has("result_state"))
			{
				out.add(o.getAsJsonObject("result_state").get("Name").getAsString());
			}
			o.entrySet().forEach(en -> collect(en.getValue(), out));
		}
	}
}
