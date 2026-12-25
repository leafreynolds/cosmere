package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.worldgen.horneater.HorneaterCalderas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

//the horneater peaks rise as separate calderas, warm floors and crater lakes inside high rims
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HorneaterCalderaGameTests
{
	private static final String OCEANS = "horneater_oceans";
	//directions round each caldera
	private static final int DIRS = 16;
	//crest search either side of the nominal rim
	private static final int CREST_SPAN = 16;
	private static final int CREST_STEP = 4;
	//cone sample past the rim, well out of the warm pocket
	private static final int CONE_OUT = 60;
	//saddle sample past the cone foot
	private static final int SADDLE_OUT = 80;
	//whole range one pixel per this many blocks, the pool closer
	private static final int RANGE_STEP = 28;
	private static final int POOL_STEP = 6;

	private record Measured(HorneaterCalderas.Caldera c, int rim, int floor, int bed, int saddle,
	                        int warmFloors, int coldCones)
	{
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			timeoutTicks = 1200)
	public static void horneaterPeaksRiseAsCalderas(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		LevelStem stem = RosharMapGameTests.loadStem(server, "roshar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("roshar should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor roshar = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());

		List<HorneaterCalderas.Caldera> all = HorneaterCalderas.all();
		HorneaterCalderas.Caldera pool = HorneaterCalderas.pool().orElse(null);
		helper.assertTrue(pool != null, "cultivation's pool should be one of the calderas");
		helper.assertTrue(all.size() >= 9, "the horneater peaks should rise as many calderas, got " + all.size());

		List<Measured> measured = Collections.synchronizedList(new ArrayList<>());
		all.parallelStream().forEach(c -> measured.add(measure(c, gen, random, roshar)));
		measured.sort((a, b) -> Integer.compare(all.indexOf(a.c), all.indexOf(b.c)));

		List<String> fails = new ArrayList<>();
		for (Measured m : measured)
		{
			HorneaterCalderas.Caldera c = m.c;
			int lakeY = (int) Math.floor(c.lakeY());
			CosmereAPI.logger.info("horneater caldera {},{}{} rim radius {} lake radius {}: rim {} floor {}"
							+ " lake {} bed {} saddle {} warm floors {}/{} cold cones {}/{}",
					c.x(), c.z(), c.pool() ? " (pool)" : "", (int) c.rimRadius(), (int) c.lakeRadius(),
					m.rim, m.floor, lakeY, m.bed, m.saddle, m.warmFloors, DIRS, m.coldCones, DIRS);
			String at = (c.pool() ? "the pool" : "caldera") + " at " + c.x() + "," + c.z();
			if (m.rim < m.floor + 30)
			{
				fails.add(at + " rim " + m.rim + " should stand 30 over its floor " + m.floor);
			}
			if (m.floor <= lakeY)
			{
				fails.add(at + " floor " + m.floor + " should sit over its lake level " + lakeY);
			}
			if (m.bed >= m.floor || m.bed >= lakeY)
			{
				fails.add(at + " lake bed " + m.bed + " should sink under the floor " + m.floor
						+ " and the water " + lakeY);
			}
			if (m.warmFloors < DIRS)
			{
				fails.add(at + " floor should be " + OCEANS + " all round, " + m.warmFloors + "/" + DIRS);
			}
			if (m.coldCones < DIRS)
			{
				fails.add(at + " cone should stay cold all round, " + m.coldCones + "/" + DIRS);
			}
			if (!c.pool() && pool != null
					&& (c.rimRadius() >= pool.rimRadius() || c.lakeRadius() >= pool.lakeRadius()))
			{
				fails.add(at + " should be smaller than the pool");
			}
		}
		//each stands as its own peak, the natural range between can still throw up the odd crag
		int over = median(measured.stream().map(m -> m.rim - m.saddle).toList());
		CosmereAPI.logger.info("horneater calderas: {}, rims stand a median {} over the saddles", all.size(), over);
		if (over < 60)
		{
			fails.add("rims should stand well over the saddles between, median only " + over);
		}
		Holder<Biome> oceans =server.registryAccess().registryOrThrow(Registries.BIOME)
				.getHolderOrThrow(ResourceKey.create(Registries.BIOME, Surgebinding.rl(OCEANS)));
		boolean fills = oceans.value().getGenerationSettings().features()
				.get(GenerationStep.Decoration.LAKES.ordinal()).stream()
				.anyMatch(f -> f.is(Surgebinding.rl("horneater_lake")));
		if (!fills)
		{
			fails.add("the warm caldera biome should fill its lakes");
		}
		if (RosharMapGameTests.PREVIEWS)
		{
			int[] box = range(all);
			int step = Math.max(RANGE_STEP, Math.max(box[2] - box[0], box[3] - box[1]) / 384 + 1);
			RosharMapGameTests.writeRelief("roshar_horneater_relief", (box[0] + box[2]) / 2,
					(box[1] + box[3]) / 2, step, roshar, gen, random);
			if (pool != null)
			{
				RosharMapGameTests.writeRelief("roshar_horneater_pool_relief", pool.x(), pool.z(), POOL_STEP,
						roshar, gen, random);
			}
		}
		helper.assertTrue(fails.isEmpty(), String.join("; ", fails));
		helper.succeed();
	}

	private static Measured measure(HorneaterCalderas.Caldera c, NoiseBasedChunkGenerator gen, RandomState random,
	                                LevelHeightAccessor roshar)
	{
		List<Integer> rims = new ArrayList<>();
		List<Integer> floors = new ArrayList<>();
		List<Integer> beds = new ArrayList<>();
		List<Integer> saddles = new ArrayList<>();
		int warm = 0;
		int cold = 0;
		double floorAt = (c.lakeRadius() + c.wallFoot()) / 2;
		for (int i = 0; i < DIRS; i++)
		{
			double a = i * Math.PI * 2 / DIRS;
			int crest = Integer.MIN_VALUE;
			for (int r = -CREST_SPAN; r <= CREST_SPAN; r += CREST_STEP)
			{
				crest = Math.max(crest, surface(gen, random, roshar, c.at(a, c.rimRadius() + r)));
			}
			rims.add(crest);
			BlockPos f = c.at(a, floorAt);
			int floorY = floor(gen, random, roshar, f);
			floors.add(floorY);
			beds.add(floor(gen, random, roshar, c.at(a, c.lakeRadius() * 0.3)));
			saddles.add(surface(gen, random, roshar, c.at(a, c.outerRadius() + SADDLE_OUT)));
			if (biome(gen, random, f.getX(), floorY, f.getZ()).equals(OCEANS))
			{
				warm++;
			}
			BlockPos cone = c.at(a, c.rimRadius() + CONE_OUT);
			int coneY = surface(gen, random, roshar, cone);
			if (!biome(gen, random, cone.getX(), coneY, cone.getZ()).equals(OCEANS))
			{
				cold++;
			}
		}
		beds.add(floor(gen, random, roshar, c.centre()));
		return new Measured(c, median(rims), median(floors), median(beds), median(saddles), warm, cold);
	}

	private static int surface(NoiseBasedChunkGenerator gen, RandomState random, LevelHeightAccessor roshar,
	                           BlockPos p)
	{
		return gen.getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
	}

	private static int floor(NoiseBasedChunkGenerator gen, RandomState random, LevelHeightAccessor roshar,
	                         BlockPos p)
	{
		return gen.getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, roshar, random);
	}

	private static String biome(NoiseBasedChunkGenerator gen, RandomState random, int x, int y, int z)
	{
		return gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y),
						QuartPos.fromBlock(z), random.sampler())
				.unwrapKey().map(k -> k.location().getPath()).orElse("unknown");
	}

	private static int median(List<Integer> values)
	{
		List<Integer> sorted = values.stream().sorted().toList();
		return sorted.get(sorted.size() / 2);
	}

	//box round every cone
	private static int[] range(List<HorneaterCalderas.Caldera> all)
	{
		int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
		for (HorneaterCalderas.Caldera c : all)
		{
			int reach = (int) c.outerRadius();
			box[0] = Math.min(box[0], c.x() - reach);
			box[1] = Math.min(box[1], c.z() - reach);
			box[2] = Math.max(box[2], c.x() + reach);
			box[3] = Math.max(box[3], c.z() + reach);
		}
		return box;
	}
}
