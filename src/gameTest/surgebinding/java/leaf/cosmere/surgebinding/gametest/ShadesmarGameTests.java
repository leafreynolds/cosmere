package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.ShadesmarStorm;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.ShadesmarFloraFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//shadesmar has its own black sky, sees roshar's storms overhead and grows sparse glass
//sky drawing itself is playtested
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class ShadesmarGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shadesmarDrawsItsOwnSky(GameTestHelper helper)
	{
		final DimensionType type = helper.getLevel().registryAccess().registryOrThrow(Registries.DIMENSION_TYPE)
				.getOrThrow(SurgebindingDimensions.SHADESMAR_DIM_TYPE);
		helper.assertValueEqual(type.effectsLocation(), Surgebinding.rl("shadesmar"), "shadesmar sky effects");
		helper.assertTrue(type.fixedTime().isPresent(), "the shadesmar sun never moves");
		helper.assertFalse(type.hasSkyLight(), "the sun lights the land, not the sky");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void onlyOneShadesmarLoads(GameTestHelper helper)
	{
		final MinecraftServer server = helper.getLevel().getServer();
		final ResourceLocation old = ResourceLocation.fromNamespaceAndPath("cosmere", "shadesmar");
		helper.assertTrue(server.getResourceManager()
						.getResource(ResourceLocation.fromNamespaceAndPath("cosmere", "dimension/shadesmar.json")).isEmpty(),
				"the old cosmere shadesmar dimension is still shipped");
		helper.assertFalse(server.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE)
				.containsKey(ResourceLocation.fromNamespaceAndPath("cosmere", "shadesmar_type")), "old dimension type");
		helper.assertFalse(server.registryAccess().registryOrThrow(Registries.BIOME)
				.containsKey(ResourceLocation.fromNamespaceAndPath("cosmere", "shadesmar_biome")), "old biome");
		helper.assertFalse(server.registryAccess().registryOrThrow(Registries.NOISE_SETTINGS)
				.containsKey(ResourceLocation.fromNamespaceAndPath("cosmere", "shadesmar_biome")), "old noise settings");
		helper.assertTrue(!old.equals(SurgebindingDimensions.SHADESMAR_DIM_KEY.location()), "shadesmar is surgebinding's");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void highstormShowsInShadesmarSky(GameTestHelper helper)
	{
		final HighstormSchedule schedule = new HighstormSchedule(3, HighstormSettings.DEFAULT);
		double day = 120;
		double[] span = schedule.span(day);
		while (span == null || span[1] - span[0] < 100)
		{
			day += 0.01;
			span = schedule.span(day);
			helper.assertTrue(day < 220, "no storm found to test against");
		}
		final double middle = (span[0] + span[1]) / 2;
		helper.assertValueEqual(ShadesmarStorm.shimmer(schedule, day, middle), 1f, "storm overhead");
		helper.assertValueEqual(ShadesmarStorm.shimmer(schedule, day, span[0] - ShadesmarStorm.LEAD - 1), 0f,
				"well ahead of the wall");
		helper.assertValueEqual(ShadesmarStorm.shimmer(schedule, day, span[1] + ShadesmarStorm.TRAIL + 1), 0f,
				"well behind the riddens");
		final float building = ShadesmarStorm.shimmer(schedule, day, span[0] - ShadesmarStorm.LEAD / 2);
		helper.assertTrue(building > 0 && building < 1, "glow builds ahead of the wall, was " + building);
		helper.assertValueEqual(ShadesmarStorm.shimmer(null, day, middle), 0f, "unsynced client");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void glassForestsGrowWhereTheBooksPutThem(GameTestHelper helper)
	{
		final RosharMap map = RosharMap.get();
		final BlockPos thaylen = map.physicalSites().get("thaylen_city");
		final BlockPos integrity = map.cognitiveSites().get("lasting_integrity");
		final BlockPos nameless = map.cognitiveSites().get("nameless");
		helper.assertTrue(thaylen != null && integrity != null && nameless != null, "named places are missing");

		final double open = ShadesmarFloraFeature.density(-44000, -30000);
		helper.assertTrue(open > 0 && open < 0.5, "open obsidian should be sparse, was " + open);
		final double nearThaylen = ShadesmarFloraFeature.density(thaylen.getX(), thaylen.getZ());
		helper.assertTrue(nearThaylen > 2, "forest by thaylen's gate, was " + nearThaylen);
		final double south = ShadesmarFloraFeature.density(integrity.getX(), integrity.getZ() + 900);
		final double north = ShadesmarFloraFeature.density(integrity.getX(), integrity.getZ() - 900);
		helper.assertTrue(south > 2 && south > north, "glass forest south of lasting integrity, "
				+ south + " vs north " + north);
		final double bare = ShadesmarFloraFeature.density(nameless.getX(), nameless.getZ());
		helper.assertTrue(bare > 0 && bare < open, "nameless's field is near barren, was " + bare);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void glassPlantsTakeOnlyBareObsidian(GameTestHelper helper)
	{
		final RandomSource rng = RandomSource.create(7);
		final BlockPos onObsidian = helper.absolutePos(new BlockPos(1, 2, 1));
		final BlockPos onStone = helper.absolutePos(new BlockPos(5, 2, 5));
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.OBSIDIAN);
		helper.setBlock(new BlockPos(5, 1, 5), Blocks.STONE);

		helper.assertFalse(ShadesmarFloraFeature.grow(helper.getLevel(), rng, onStone, ShadesmarFloraFeature.Kind.SHRUB),
				"glass grew on stone");
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, 2, 5));

		helper.assertTrue(ShadesmarFloraFeature.grow(helper.getLevel(), rng, onObsidian, ShadesmarFloraFeature.Kind.SHRUB),
				"no shrub on obsidian");
		helper.assertFalse(helper.getLevel().isEmptyBlock(onObsidian), "shrub left nothing behind");
		helper.assertFalse(ShadesmarFloraFeature.grow(helper.getLevel(), rng, onObsidian, ShadesmarFloraFeature.Kind.CRYSTAL),
				"a plant grew into another");
		helper.succeed();
	}
}
