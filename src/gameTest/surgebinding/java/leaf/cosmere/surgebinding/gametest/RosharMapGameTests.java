/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import leaf.cosmere.surgebinding.common.worldgen.KharbranthCleft;
import leaf.cosmere.surgebinding.common.worldgen.KholinarHill;
import leaf.cosmere.surgebinding.common.worldgen.ThaylenLait;
import leaf.cosmere.surgebinding.common.worldgen.RosharBiomeSource;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.RosharRegion;
import leaf.cosmere.surgebinding.common.worldgen.horneater.HorneaterCalderas;
import leaf.cosmere.surgebinding.common.worldgen.ShatteredPattern;
import leaf.cosmere.surgebinding.common.worldgen.UrithiruPlateau;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.IntStream;

//the roshar dimension should land each country where the map puts it, with several biomes inside
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class RosharMapGameTests
{
	private static final int PREVIEW_STEP = 192;
	//slow map pictures, -Proshar_previews
	public static final boolean PREVIEWS = Boolean.getBoolean("cosmere.rosharPreviews");
	private static final int HEIGHT_SAMPLES = 60;

	private record Probe(int x, int z, String region)
	{
	}

	//points well inside each country on regions.png, clear of rivers
	private static final Probe[] PROBES = {
			new Probe(-26688, -3807, "shinovar"),
			new Probe(-13088, 3289, "makabak"),
			new Probe(25760, 2263, "alethkar"),
			new Probe(26496, 17426, "frostlands"),
			new Probe(32768, 13837, "shattered_plains"),
			new Probe(14464, -3699, "jah_keved"),
			new Probe(-272, -1936, "purelake"),
			new Probe(-39344, 2160, "aimia"),
			new Probe(5120, -12224, "reshi_sea"),
			new Probe(120000, 0, "ocean"),
			new Probe(-21744, -4778, "misted_mountains"),
			new Probe(7216, 3824, "makabak_peaks"),
			new Probe(-3376, 1296, "yulay"),
			new Probe(5584, -1945, "tu_bayla"),
			new Probe(-5497, -11583, "reshi_isles"),
			new Probe(35648, 6148, "unclaimed_hills"),
			new Probe(24787, -9297, "herdaz"),
			new Probe(25072, 7408, "sea_of_spears"),
			new Probe(24400, 2544, "sunmaker_mountains"),
			new Probe(12608, 13703, "kharbranth"),
			new Probe(11968, 19152, "thaylenah"),
			//north of longbrow's straits is frostlands, not thaylen land
			new Probe(15600, 15600, "frostlands"),
	};

	//countries big enough that their bands must all show up
	private static final String[] BANDED = {"alethkar", "makabak", "horneater_peaks", "shinovar"};

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void regionsLandWhereTheMapSays(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		//the gametest server skips mod dimensions, so decode roshar's dimension json ourselves
		LevelStem stem = loadStem(server, "roshar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("roshar should use a noise generator");
		}
		if (!(gen.getBiomeSource() instanceof RosharBiomeSource source))
		{
			throw new IllegalStateException("roshar should use the roshar map biome source");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor roshar = LevelHeightAccessor.create(settings.noiseSettings().minY(), settings.noiseSettings().height());

		Map<String, List<Integer>> heights = new ConcurrentHashMap<>();
		Map<String, Map<String, Integer>> biomesByRegion = new ConcurrentHashMap<>();
		writePreview(roshar, gen, random, heights, biomesByRegion);

		for (Probe probe : PROBES)
		{
			String got = biomeName(gen, random, probe.x, probe.z);
			List<String> allowed = source.biomesIn(probe.region).stream()
					.map(b -> b.unwrapKey().map(k -> k.location().getPath()).orElse("unknown"))
					.toList();
			helper.assertTrue(allowed.contains(got),
					"expected one of " + allowed + " at " + probe.x + "," + probe.z + " but got " + got);
		}

		int sea = gen.getSeaLevel();
		RosharMap map = RosharMap.get();
		heights.forEach((region, ys) -> CosmereAPI.logger.info("roshar height {}: p10 {} median {} p90 {} max {} below sea {}%",
				region, percentile(ys, 0.1), percentile(ys, 0.5), percentile(ys, 0.9), percentile(ys, 1.0),
				ys.stream().filter(y -> y < sea).count() * 100 / ys.size()));
		biomesByRegion.forEach((region, counts) -> CosmereAPI.logger.info("roshar biomes {}: {}", region, counts));
		//the lumber forest north of the warcamps is its own biome
		helper.assertTrue(source.biomesIn("warcamp_forest").stream()
						.anyMatch(b -> b.is(Surgebinding.rl("warcamp_forest"))),
				"the warcamp forest region should use the warcamp forest biome");
		//tai-na carapace is mostly forest and jungle
		helper.assertTrue(share(biomesByRegion, "reshi_isles", "reshi_jungle") > 0.5,
				"the reshi isles should be mostly jungle, saw " + biomesByRegion.get("reshi_isles"));
		//tashikk and emul grasslands
		helper.assertTrue(share(biomesByRegion, "makabak", "makabak_scrub") > 0.2,
				"makabak should have wide grassy stretches, saw " + biomesByRegion.get("makabak"));
		//few islands break the purelake surface
		helper.assertTrue(share(biomesByRegion, "purelake", "purelake_islands") < 0.15,
				"the purelake should be mostly open water, saw " + biomesByRegion.get("purelake"));
		for (String region : BANDED)
		{
			Map<String, Integer> counts = biomesByRegion.getOrDefault(region, Map.of());
			//the bands, a river crossing the region is up to the river map
			List<String> bands = source.biomesIn(region).stream()
					.map(b -> b.unwrapKey().map(k -> k.location().getPath()).orElse("unknown"))
					.filter(n -> !n.equals("river"))
					.toList();
			helper.assertTrue(counts.keySet().containsAll(bands),
					region + " should show all its biomes, saw " + counts);
		}
		//urithiru's plateau must come out flat at its target height
		//the router wraps functions on decode, so walk it for the plateau
		List<UrithiruPlateau> found = new ArrayList<>();
		settings.noiseRouter().finalDensity().mapAll(f ->
		{
			if (f instanceof UrithiruPlateau p)
			{
				found.add(p);
			}
			return f;
		});
		helper.assertTrue(!found.isEmpty(), "roshar terrain should include the urithiru plateau");
		UrithiruPlateau plateau = found.get(0);
		BlockPos site = map.urithiruSite();
		//the plaza is centred on the oathgate ring, the tower stands at its back edge
		BlockPos plaza = OathgateSites.ringCentre();
		List<Integer> plateauYs = new ArrayList<>();
		plateauYs.add(gen.getBaseHeight(site.getX(), site.getZ(), Heightmap.Types.WORLD_SURFACE_WG,
				roshar, random));
		for (int[] off : new int[][]{{0, 0}, {120, 0}, {-120, 0}, {0, 120}, {0, -120}})
		{
			plateauYs.add(gen.getBaseHeight(plaza.getX() + off[0], plaza.getZ() + off[1],
					Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
		}
		int low = Collections.min(plateauYs);
		int high = Collections.max(plateauYs);
		CosmereAPI.logger.info("roshar urithiru plateau heights {}", plateauYs);
		//vanilla's 3d noise and its density bias lift the surface a few blocks, flatness is what matters
		helper.assertTrue(high - low <= 4, "urithiru plateau should be flat, heights were " + plateauYs);
		helper.assertTrue(Math.abs(low - plateau.targetY()) <= 8,
				"urithiru plateau should sit near " + plateau.targetY() + ", heights were " + plateauYs);
		CosmereAPI.logger.info("roshar urithiru plateau at {} y {}", site, plateau.targetY());
		//flat out past the oathgate ring, behind the tower the slopes start soon after it
		//allow a few cave holes
		List<Integer> discYs = Collections.synchronizedList(new ArrayList<>());
		List<int[]> discOffsets = new ArrayList<>();
		double backX = site.getX() - plaza.getX();
		double backZ = site.getZ() - plaza.getZ();
		for (int dx = -480; dx <= 480; dx += 40)
		{
			for (int dz = -480; dz <= 480; dz += 40)
			{
				boolean behind = dx * backX + dz * backZ > 0;
				int reach = behind ? 300 : 485;
				if (dx * dx + dz * dz <= reach * reach)
				{
					discOffsets.add(new int[]{dx, dz});
				}
			}
		}
		discOffsets.parallelStream().forEach(off -> discYs.add(gen.getBaseHeight(plaza.getX() + off[0],
				plaza.getZ() + off[1], Heightmap.Types.WORLD_SURFACE_WG, roshar, random)));
		long flat = discYs.stream().filter(y -> Math.abs(y - plateau.targetY()) <= 6).count();
		CosmereAPI.logger.info("roshar urithiru disc: {} of {} flat, min {} max {}", flat, discYs.size(),
				Collections.min(discYs), Collections.max(discYs));
		helper.assertTrue(flat * 100 >= discYs.size() * 95L,
				"urithiru plateau should be flat out to the oathgate ring, only " + flat + " of "
						+ discYs.size() + " samples were near " + plateau.targetY());
		//room above the plateau for the canon tower
		var type = server.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE)
				.getOrThrow(SurgebindingDimensions.ROSHAR_DIM_TYPE);
		int top = type.minY() + type.height();
		helper.assertTrue(top - plateau.targetY() >= 820,
				"roshar should leave room for an 820 block tower above the plateau, top " + top);
		//the tower's half disc in front of its mountain stays clear
		List<Integer> towerYs = Collections.synchronizedList(new ArrayList<>());
		double front = Math.atan2(plaza.getZ() - site.getZ(), plaza.getX() - site.getX());
		IntStream.rangeClosed(-9, 9).parallel().forEach(i ->
		{
			double a = front + Math.toRadians(i * 10);
			for (int r = 0; r <= OathgateSites.TOWER_FRONT; r += 65)
			{
				towerYs.add(gen.getBaseHeight(site.getX() + (int) Math.round(Math.cos(a) * r),
						site.getZ() + (int) Math.round(Math.sin(a) * r), Heightmap.Types.WORLD_SURFACE_WG,
						roshar, random));
			}
		});
		long towerFlat = towerYs.stream().filter(y -> Math.abs(y - plateau.targetY()) <= 6).count();
		helper.assertTrue(towerFlat * 100 >= towerYs.size() * 95L,
				"urithiru's tower footprint should be flat plateau, only " + towerFlat + " of "
						+ towerYs.size() + " samples were near " + plateau.targetY());
		//how the plateau stands against the mountains around it
		for (int[] ring : PREVIEWS ? new int[][]{{850, 1500}, {1500, 2500}, {2500, 5000}} : new int[0][])
		{
			List<Integer> ys = Collections.synchronizedList(new ArrayList<>());
			IntStream.range(0, 720).parallel().forEach(i ->
			{
				double angle = i * Math.PI * 2 / 720 * 7.3;
				double r = ring[0] + (ring[1] - ring[0]) * ((i * 0.618034) % 1.0);
				int x = site.getX() + (int) (Math.cos(angle) * r);
				int z = site.getZ() + (int) (Math.sin(angle) * r);
				ys.add(gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
			});
			CosmereAPI.logger.info("roshar around urithiru {}-{}: median {} p90 {} p99 {} max {}, above plateau {}%",
					ring[0], ring[1], percentile(ys, 0.5), percentile(ys, 0.9), percentile(ys, 0.99),
					percentile(ys, 1.0), ys.stream().filter(y -> y > plateau.targetY()).count() * 100 / ys.size());
		}
		BlockPos narak = map.narakSite();
		if (PREVIEWS)
		{
			writeRelief("roshar_urithiru_relief", site.getX(), site.getZ(), RELIEF_STEP, roshar, gen, random);
			//close enough to see the plateau edge and rim, one pixel per 4 blocks
			writeRelief("roshar_plateau_relief", site.getX(), site.getZ(), 4, roshar, gen, random);
			writeRelief("roshar_shattered_relief", narak.getX(), narak.getZ(), 8, roshar, gen, random);
			writeRelief("roshar_shattered_relief_whole", narak.getX(), narak.getZ(), 24, roshar, gen, random);
			writeShatteredPattern(map, narak);
		}
		CosmereAPI.logger.info("roshar narak at {}", narak);

		//chasm floors vary and stay dry
		List<int[]> chasmCols = new ArrayList<>();
		for (int dx = -4000; dx <= 4000 && chasmCols.size() < 240; dx += 53)
		{
			for (int dz = -4000; dz <= 4000 && chasmCols.size() < 240; dz += 97)
			{
				if (ShatteredPattern.chasmDepth(narak.getX() + dx, narak.getZ() + dz) > 8)
				{
					chasmCols.add(new int[]{narak.getX() + dx, narak.getZ() + dz});
				}
			}
		}
		List<Integer> chasmYs = Collections.synchronizedList(new ArrayList<>());
		chasmCols.parallelStream().forEach(c -> chasmYs.add(gen.getBaseHeight(c[0], c[1],
				Heightmap.Types.OCEAN_FLOOR_WG, roshar, random)));
		List<Integer> sortedChasm = chasmYs.stream().sorted().toList();
		int chasmMin = sortedChasm.get(sortedChasm.size() / 20);
		int chasmMax = sortedChasm.get(sortedChasm.size() * 19 / 20);
		CosmereAPI.logger.info("roshar chasm floors: {} samples, p5 {} median {} p95 {}", sortedChasm.size(),
				chasmMin, sortedChasm.get(sortedChasm.size() / 2), chasmMax);
		helper.assertTrue(chasmMax - chasmMin >= 10,
				"chasm floors should vary in depth, p5 " + chasmMin + " p95 " + chasmMax);
		helper.assertTrue(chasmMin > gen.getSeaLevel(), "chasm floors should stay above the sea, p5 " + chasmMin);

		//plateau tops have no small pits
		int pits = 0;
		int tops = 0;
		//patches in the middles of plateaus away from narak
		List<int[]> middles = new ArrayList<>();
		for (int dx = -2000; dx <= 2000 && middles.size() < 3; dx += 70)
		{
			for (int dz = -1000; dz <= 1000 && middles.size() < 3; dz += 70)
			{
				int cx = narak.getX() + dx;
				int cz = narak.getZ() + dz;
				if (ShatteredPattern.chasmDepth(cx, cz) < -45 && ShatteredPattern.fromNarak(cx, cz) > 300)
				{
					middles.add(new int[]{cx, cz});
				}
			}
		}
		//plateau tops roll freely instead of snapping to the 8 block noise cells
		AtomicInteger topSamples = new AtomicInteger();
		AtomicInteger onCorners = new AtomicInteger();
		IntStream.range(0, 3000).parallel().forEach(k ->
		{
			int x = narak.getX() - 1500 + (int) (k * 0.618034 % 1.0 * 3000);
			int z = narak.getZ() - 1500 + (int) (k * 0.754878 % 1.0 * 3000);
			if (ShatteredPattern.chasmDepth(x, z) < -16 && ShatteredPattern.fromNarak(x, z) > 200)
			{
				topSamples.incrementAndGet();
				if (gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, roshar, random) % 8 == 0)
				{
					onCorners.incrementAndGet();
				}
			}
		});
		CosmereAPI.logger.info("roshar plateau tops on cell corners: {} of {}", onCorners, topSamples);
		//an even spread puts one in eight on a corner, snapping put over half there
		helper.assertTrue(onCorners.get() * 4 < topSamples.get(),
				"plateau tops should not snap to noise cells, " + onCorners + " of " + topSamples + " on corners");
		helper.assertTrue(middles.size() == 3,"should find three plateau middles, found " + middles.size());
		for (int[] middle : middles)
		{
			int n = 32;
			int px = middle[0] - n / 2;
			int pz = middle[1] - n / 2;
			int[] patchYs = new int[n * n];
			IntStream.range(0, n * n).parallel().forEach(i -> patchYs[i] = gen.getBaseHeight(px + i % n,
					pz + i / n, Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
			for (int i = 3; i < n - 3; i++)
			{
				for (int j = 3; j < n - 3; j++)
				{
					if (ShatteredPattern.chasmDepth(px + i, pz + j) > -16)
					{
						continue;
					}
					tops++;
					int h = patchYs[i + j * n];
					int around = Math.min(Math.min(patchYs[i - 3 + j * n], patchYs[i + 3 + j * n]),
							Math.min(patchYs[i + (j - 3) * n], patchYs[i + (j + 3) * n]));
					if (h <= around - 2)
					{
						pits++;
					}
				}
			}
		}
		CosmereAPI.logger.info("roshar plateau pits: {} of {} plateau columns", pits, tops);
		//no plateau slivers in the worn half, chasm on every side within 3 blocks
		long slivers = IntStream.range(0, 1200 * 1200).parallel().filter(i ->
		{
			int x = narak.getX() - 600 + (i % 1200) * 3;
			int z = narak.getZ() - 1800 + (i / 1200) * 3;
			//the worn east's pillars stand thin on purpose
			return ShatteredPattern.chasmDepth(x, z) <= 0 && ShatteredPattern.pillar(x, z) > 20
					&& ShatteredPattern.chasmDepth(x - 3, z) > 0 && ShatteredPattern.chasmDepth(x + 3, z) > 0
					&& ShatteredPattern.chasmDepth(x, z - 3) > 0 && ShatteredPattern.chasmDepth(x, z + 3) > 0;
		}).count();
		CosmereAPI.logger.info("roshar plateau slivers: {}", slivers);
		//was 96 before slivers crumbled, a few shallow specks remain
		helper.assertTrue(slivers <= 12, "plateaus should have few slivers to stand as pillars, found " + slivers);
		helper.assertTrue(pits * 1000 <= tops, "plateau tops should have no small pits, " + pits + " of " + tops);

		//the tower, one huge plateau with a chasm all round and its southeast point raised high
		BlockPos tower = map.towerSite();
		helper.assertTrue(tower != null, "roshar sites should name the tower");
		helper.assertTrue(tower.getX() < map.narakSite().getX() - 1000,
				"the prime map stops short of narak, so the tower stands west of it");
		helper.assertTrue(ShatteredPattern.chasmDepth(tower.getX(), tower.getZ()) < -30,
				"the tower site should sit well inside its plateau");
		for (int a = 0; a < 72; a++)
		{
			double ang = Math.toRadians(a * 5);
			boolean moat = false;
			for (int r = 0; r < 480 && !moat; r += 2)
			{
				moat = ShatteredPattern.inChasm(tower.getX() + (int) (Math.cos(ang) * r),
						tower.getZ() + (int) (Math.sin(ang) * r));
			}
			helper.assertTrue(moat, "the tower should be ringed by chasm, open at " + a * 5 + " degrees");
		}
		long towerArea = IntStream.range(0, 120 * 120).filter(i ->
				ShatteredPattern.towerEdge(tower.getX() - 480 + (i % 120) * 8,
						tower.getZ() - 480 + (i / 120) * 8) < 0).count() * 64;
		CosmereAPI.logger.info("roshar tower plateau area {}", towerArea);
		//a crackle plateau is about 140 by 140
		helper.assertTrue(towerArea > 5 * 140 * 140, "the tower should dwarf other plateaus, area " + towerArea);
		int towerPoint = gen.getBaseHeight(tower.getX() + 190, tower.getZ() + 130,
				Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
		int towerBack = gen.getBaseHeight(tower.getX() - 120, tower.getZ() - 200,
				Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
		CosmereAPI.logger.info("roshar tower point y {} back y {}", towerPoint, towerBack);
		helper.assertTrue(towerPoint >= towerBack + 35,
				"the tower's southeast corner should rise high, point " + towerPoint + " back " + towerBack);

		//narak, the city plateau with the spire, and the oathgate's own round plateau southwest of it
		BlockPos gate = map.narakGateSite();
		helper.assertTrue(gate.getX() < narak.getX() && gate.getZ() > narak.getZ(),
				"narak's oathgate should stand southwest of the city");
		helper.assertTrue(ShatteredPattern.chasmDepth(narak.getX() + 100, narak.getZ()) < -30,
				"narak's city plateau should be broad");
		helper.assertTrue(ShatteredPattern.chasmDepth(gate.getX(), gate.getZ()) < -30,
				"the oathgate should sit well inside its plateau");
		for (int a = 0; a < 72; a++)
		{
			double ang = Math.toRadians(a * 5);
			boolean moat = false;
			for (int r = 0; r < 100 && !moat; r++)
			{
				moat = ShatteredPattern.inChasm(gate.getX() + (int) (Math.cos(ang) * r),
						gate.getZ() + (int) (Math.sin(ang) * r));
			}
			helper.assertTrue(moat, "the oathgate plateau should be ringed by chasm, open at " + a * 5 + " degrees");
		}
		int spireTop = gen.getBaseHeight(narak.getX(), narak.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar,
				random);
		int city = gen.getBaseHeight(narak.getX() + 60, narak.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar,
				random);
		CosmereAPI.logger.info("roshar narak spire top y {} city y {}", spireTop, city);
		helper.assertTrue(spireTop >= city + 45, "narak's spire should stand tall, top " + spireTop + " city " + city);
		//the plains grow a little past their share of the official map, short of the east coast
		int radius = map.shatteredRadius();
		helper.assertTrue(radius > 3800 && radius < 4200, "the plains should reach about 4000 from narak, got " + radius);

		//the crackle turns four times round narak, rotational, not mirrored
		long turned = 0;
		long mirrored = 0;
		int checked = 0;
		for (int k = 0; k < 4000; k++)
		{
			int dx = (int) ((k * 0.618034 % 1.0 - 0.5) * radius * 1.6);
			int dz = (int) ((k * 0.754878 % 1.0 - 0.5) * radius * 1.6);
			if (Math.hypot(dx, dz) < 300)
			{
				continue;
			}
			checked++;
			long id = ShatteredPattern.crackleId(narak.getX() + dx, narak.getZ() + dz);
			//a quarter turn takes x z to -z x
			if (id == ShatteredPattern.crackleId(narak.getX() - dz, narak.getZ() + dx))
			{
				turned++;
			}
			if (id == ShatteredPattern.crackleId(narak.getX() + dx, narak.getZ() - dz))
			{
				mirrored++;
			}
		}
		CosmereAPI.logger.info("roshar plains turned {} mirrored {} of {}", turned, mirrored, checked);
		helper.assertTrue(turned == checked,
				"the plains should repeat each quarter turn, " + turned + " of " + checked);
		helper.assertTrue(mirrored * 5 < checked, "the plains should not mirror, " + mirrored + " of " + checked);

		//ten warcamp craters on the west rim, flat floors, walls standing on the far side and worn open toward narak
		List<BlockPos> camps = map.warcamps();
		helper.assertTrue(camps.size() == 10, "there should be ten warcamps, found " + camps.size());
		for (int i = 0; i < camps.size(); i++)
		{
			BlockPos camp = camps.get(i);
			helper.assertTrue(i == 0 || camp.getZ() > camps.get(i - 1).getZ(), "warcamps should run north to south");
			double out = Math.hypot(camp.getX() - narak.getX(), camp.getZ() - narak.getZ());
			helper.assertTrue(camp.getX() < narak.getX() - radius / 2 && out > radius && out < radius + 300,
					"warcamp " + i + " should sit on the west rim, " + (int) out + " from narak");
			helper.assertTrue(ShatteredPattern.chasmDepth(camp.getX(), camp.getZ()) < -100,
					"warcamp " + i + " should have no chasm in its crater");
			//the whole basin and wall stay plains, no frostlands creeping in over the west half
			for (int a = 0; a < 16; a++)
			{
				for (int r : new int[]{100, 180, 240})
				{
					int bx = camp.getX() + (int) (Math.cos(a * Math.PI / 8) * r);
					int bz = camp.getZ() + (int) (Math.sin(a * Math.PI / 8) * r);
					String biome = biomeName(gen, random, bx, bz);
					//past the wall on the open side the plains crackle and its chasms begin
					helper.assertTrue(biome.startsWith("shattered_"), "warcamp " + i + " should be plains at "
							+ bx + "," + bz + ", got " + biome);
				}
			}
			double tx = narak.getX() - camp.getX();
			double tz = narak.getZ() - camp.getZ();
			double len = Math.hypot(tx, tz);
			int floorY = gen.getBaseHeight(camp.getX(), camp.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
			int far = gen.getBaseHeight(camp.getX() - (int) (tx / len * 203), camp.getZ() - (int) (tz / len * 203),
					Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
			int near = gen.getBaseHeight(camp.getX() + (int) (tx / len * 203), camp.getZ() + (int) (tz / len * 203),
					Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
			CosmereAPI.logger.info("roshar warcamp {} floor y {} far wall y {} near side y {}", i, floorY, far, near);
			helper.assertTrue(far >= floorY + 10, "warcamp " + i + "'s far wall should stand, floor " + floorY + " wall " + far);
			helper.assertTrue(near <= floorY + 8, "warcamp " + i + "'s wall should be worn open toward the plains, floor "
					+ floorY + " near " + near);
		}

		//the four crescents on the diagonals run looser than the plateaus just inside them
		for (int q = 0; q < 4; q++)
		{
			double ang = Math.PI / 4 + q * Math.PI / 2;
			int inBand = 0;
			int inside = 0;
			int samples = 0;
			double cx = Math.cos(ang) * radius * 1.07;
			double cz = Math.sin(ang) * radius * 1.07;
			for (int k = -40; k <= 40; k++)
			{
				//round the crescent's narak side, and the same points 160 blocks nearer narak
				double t = ang + Math.PI + Math.toRadians(k * 1.25);
				double px = cx + Math.cos(t) * radius * 0.107;
				double pz = cz + Math.sin(t) * radius * 0.107;
				double pr = Math.hypot(px, pz);
				if (ShatteredPattern.inChasm(narak.getX() + (int) px, narak.getZ() + (int) pz))
				{
					inBand++;
				}
				if (ShatteredPattern.inChasm(narak.getX() + (int) (px - px / pr * 160),
						narak.getZ() + (int) (pz - pz / pr * 160)))
				{
					inside++;
				}
				samples++;
			}
			CosmereAPI.logger.info("roshar crescent {} chasm {} of {}, inside {}", q, inBand, samples, inside);
			//the eastern pair sit in the storm worn half, where everything round them is loose too
			boolean east = Math.cos(ang) > 0;
			helper.assertTrue(inBand > inside + (east ? 0 : samples / 5), "crescent " + q
					+ " should be looser than inside it, band " + inBand + " inside " + inside + " of " + samples);
		}

		//every named roshar site from sites.json must stand on dry land
		map.physicalSites().forEach((name, p) ->
		{
			int y = gen.getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, roshar, random);
			CosmereAPI.logger.info("roshar site {} at {},{} y {} biome {}", name, p.getX(), p.getZ(), y,
					biomeName(gen, random, p.getX(), p.getZ()));
			//the pool is a crater lake, HorneaterCalderaGameTests checks its basin
			helper.assertTrue(y >= sea || name.equals(HorneaterCalderas.POOL),
					"roshar site " + name + " should be on land, floor was y " + y);
			String biome = biomeName(gen, random, p.getX(), p.getZ());
			helper.assertTrue(name.equals(HorneaterCalderas.POOL) || !biome.equals("ocean") && !biome.equals("shore"),
					"roshar site " + name + " should stand inland of the shore, biome was " + biome);
		});
		//rivers run below sea level so they fill with water
		int riverSamples = biomesByRegion.values().stream().mapToInt(m -> m.getOrDefault("river", 0)).sum();
		helper.assertTrue(riverSamples > 0, "roshar should have rivers");
		List<Integer> riverYs = Collections.synchronizedList(new ArrayList<>());
		IntStream.range(0, 4000).parallel().forEach(i ->
		{
			int x = (int) ((i * 0.618034 % 1.0 - 0.5) * map.width() * RosharMap.BLOCKS_PER_PIXEL);
			int z = (int) ((i * 0.754878 % 1.0 - 0.5) * map.height() * RosharMap.BLOCKS_PER_PIXEL);
			if (map.river(x, z) > 0.95 && !map.regionAt(x, z).isWater())
			{
				riverYs.add(gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
			}
		});
		CosmereAPI.logger.info("roshar river surface samples {}: median {} p90 {}", riverYs.size(),
				percentile(riverYs, 0.5), percentile(riverYs, 0.9));
		helper.assertTrue(!riverYs.isEmpty() && percentile(riverYs, 0.5) <= sea,
				"river courses should hold water at sea level, median surface was "
						+ (riverYs.isEmpty() ? "none" : percentile(riverYs, 0.5)));

		//painted sea stays under water, reef shallows included, unless land is painted close by
		AtomicInteger seaSamples = new AtomicInteger();
		List<String> dry = Collections.synchronizedList(new ArrayList<>());
		IntStream.range(0, 20000).parallel().forEach(i ->
		{
			int x = (int) ((i * 0.618034 % 1.0 - 0.5) * map.width() * RosharMap.BLOCKS_PER_PIXEL);
			int z = (int) ((i * 0.754878 % 1.0 - 0.5) * map.height() * RosharMap.BLOCKS_PER_PIXEL);
			for (int dx = -96; dx <= 96; dx += 48)
			{
				for (int dz = -96; dz <= 96; dz += 48)
				{
					if (!map.regionAt(x + dx, z + dz).isWater())
					{
						return;
					}
				}
			}
			seaSamples.incrementAndGet();
			if (gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random) >= sea)
			{
				dry.add(x + "," + z);
			}
		});
		CosmereAPI.logger.info("roshar open sea samples {}, dry {}", seaSamples.get(), dry.size());
		helper.assertTrue(dry.size() * 200 < seaSamples.get(), "painted sea rose above water at "
				+ dry.size() + " of " + seaSamples.get() + " samples, e.g. " + dry.stream().limit(5).toList());

		int inland = percentile(heights.get("alethkar"), 0.5);
		int ocean = percentile(heights.get("ocean"), 0.5);
		helper.assertTrue(inland > sea, "alethkar should sit above sea level, median was " + inland);
		helper.assertTrue(ocean < sea - 10, "open ocean should be deep, median floor was " + ocean);

		helper.succeed();
	}

	//the west of the map as the books lay it out, read straight off the map so it runs fast
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void westernRosharFollowsTheBooks(GameTestHelper helper)
	{
		RosharMap map = RosharMap.get();
		Map<String, BlockPos> sites = map.physicalSites();
		int step = 64;

		//the misted mountains keep shinovar from bordering any other land
		List<String> touching = new ArrayList<>();
		for (int x = -32000; x <= -17000; x += step)
		{
			for (int z = -18000; z <= 6000; z += step)
			{
				if (map.regionAt(x, z) != RosharRegion.SHINOVAR)
				{
					continue;
				}
				for (int[] d : new int[][]{{step, 0}, {-step, 0}, {0, step}, {0, -step}})
				{
					RosharRegion next = map.regionAt(x + d[0], z + d[1]);
					if (next != RosharRegion.SHINOVAR && next != RosharRegion.MISTED_MOUNTAINS && !next.isWater())
					{
						touching.add(x + "," + z + " " + next.getName());
					}
				}
			}
		}
		helper.assertTrue(touching.isEmpty(), "shinovar should only meet the misted mountains or water, touched "
				+ touching.size() + " e.g. " + touching.stream().limit(5).toList());

		//one purelake, by babatharnam, nothing of it in the far west
		for (int x = -48000; x <= -12000; x += 256)
		{
			for (int z = -32000; z <= 32000; z += 256)
			{
				helper.assertTrue(map.regionAt(x, z) != RosharRegion.PURELAKE,
						"the purelake should not reach the far west, found at " + x + "," + z);
			}
		}

		//rall elorim at iri's north tip, a range behind it, the sea just north
		BlockPos rall = sites.get("rall_elorim");
		helper.assertTrue(map.regionAt(rall.getX(), rall.getZ()) == RosharRegion.IRI, "rall elorim should be in iri");
		helper.assertTrue(waterWithin(map, rall, 0, -1, 1200) != null, "rall elorim should be near the north coast");
		double ridge = map.erosion(-16560, -13968);
		helper.assertTrue(ridge < -0.2, "rall elorim should end a range of hills, erosion was " + ridge);

		//kurth on the west side of its own island, reshi sea between it and rira
		BlockPos kurth = sites.get("kurth");
		helper.assertTrue(!map.regionAt(kurth.getX(), kurth.getZ()).isWater(), "kurth should be on land");
		helper.assertTrue(waterWithin(map, kurth, -1, 0, 1000) == RosharRegion.RESHI_SEA,
				"kurth should have the reshi sea just west");
		for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
		{
			helper.assertTrue(waterWithin(map, kurth, d[0], d[1], 1500) != null,
					"kurth's island should have sea on every side, open at " + d[0] + "," + d[1]);
		}

		//akinah on its own small island at the north end of the chain
		BlockPos akinah = sites.get("akinah");
		helper.assertTrue(map.regionAt(akinah.getX(), akinah.getZ()) == RosharRegion.AIMIA, "akinah should be in aimia");
		for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
		{
			helper.assertTrue(waterWithin(map, akinah, d[0], d[1], 700) != null,
					"akinah should stand on a small island, open at " + d[0] + "," + d[1]);
		}

		//panatham in babatharnam, not far west of the purelake
		BlockPos panatham = sites.get("panatham");
		helper.assertTrue(map.regionAt(panatham.getX(), panatham.getZ()) == RosharRegion.BABATHARNAM,
				"panatham should be in babatharnam");
		boolean lake = false;
		for (int d = 0; d <= 4000 && !lake; d += 32)
		{
			lake = map.regionAt(panatham.getX() + d, panatham.getZ()) == RosharRegion.PURELAKE;
		}
		helper.assertTrue(lake, "panatham should lie within 4000 blocks west of the purelake");

		//the shin gate stands on soil, clear of the range's crem
		BlockPos shin = sites.get("shin_kak_nish");
		for (int a = 0; a < 8; a++)
		{
			int x = shin.getX() + (int) (Math.cos(a * Math.PI / 4) * 400);
			int z = shin.getZ() + (int) (Math.sin(a * Math.PI / 4) * 400);
			helper.assertTrue(map.regionAt(x, z) == RosharRegion.SHINOVAR,
					"shin kak nish's gate should stand well inside shinovar, not at " + x + "," + z);
		}

		//tu fallia is makabaki, no jah keved slivers inside it
		helper.assertTrue(map.regionAt(4784, 7632) == RosharRegion.MAKABAK, "tu fallia should be makabak");
		helper.assertTrue(map.regionAt(3920, 9548) == RosharRegion.MAKABAK, "tu fallia should be makabak");

		//the isles sit in the warm reshi sea, not ringed by cold ocean
		helper.assertTrue(map.regionAt(9360, -18448) == RosharRegion.RESHI_SEA,
				"water inside the reshi isles should be reshi sea");

		//mountains frame azir on the north with a wide pass due north of azimir
		helper.assertTrue(map.mountain(7216, 3824) > 0.5, "the range east of urithiru should be mountains");
		helper.assertTrue(map.mountain(-11216, -462) == 0, "the pass north of azimir should stay open");
		helper.succeed();
	}

	//alethkar, herdaz, jah keved and kharbranth as the books lay them out, read straight off the map
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void easternRosharFollowsTheBooks(GameTestHelper helper)
	{
		RosharMap map = RosharMap.get();
		Map<String, BlockPos> sites = map.physicalSites();
		Map<String, BlockPos> cognitive = map.cognitiveSites();

		//a veden strip runs between the peaks and the alethi border
		List<String> bare = new ArrayList<>();
		for (int z = -3000; z <= 7000; z += 256)
		{
			int east = Integer.MIN_VALUE;
			for (int x = 17000; x < 24000; x += 32)
			{
				if (map.regionAt(x, z) == RosharRegion.HORNEATER_PEAKS)
				{
					east = x;
				}
			}
			if (east != Integer.MIN_VALUE && map.regionAt(east + 32, z) != RosharRegion.JAH_KEVED)
			{
				bare.add(east + "," + z + " " + map.regionAt(east + 32, z).getName());
			}
		}
		helper.assertTrue(bare.isEmpty(), "the peaks should have jah keved east of them, not " + bare);

		//kholinar stands off the tributary, between its branches
		BlockPos kholinar = sites.get("kholinar");
		helper.assertTrue(map.river(kholinar.getX(), kholinar.getZ()) < 0.15,
				"kholinar should stand above the river valley, river was "
						+ map.river(kholinar.getX(), kholinar.getZ()));
		helper.assertTrue(riverWithin(map, kholinar, 400), "kholinar should be near the windrunner's tributary");

		//the sea of spears, rathalas on its shore and celebrant in it
		BlockPos rathalas = sites.get("rathalas");
		helper.assertTrue(map.regionAt(rathalas.getX(), rathalas.getZ()) == RosharRegion.ALETHKAR,
				"rathalas should stand on alethi ground");
		helper.assertTrue(regionWithin(map, rathalas, RosharRegion.SEA_OF_SPEARS, 300),
				"rathalas should sit on the sea of spears' shore");
		BlockPos celebrant = cognitive.get("celebrant");
		helper.assertTrue(map.regionAt(celebrant.getX(), celebrant.getZ()) == RosharRegion.SEA_OF_SPEARS,
				"celebrant should stand where the sea of spears is in roshar");

		//the sunmakers lie between kholinar and rathalas, their east tip stops just short of the line
		boolean range = false;
		for (int t = 0; t <= 64 && !range; t++)
		{
			for (int dx = -1600; dx <= 1600 && !range; dx += 160)
			{
				int x = kholinar.getX() + (rathalas.getX() - kholinar.getX()) * t / 64 + dx;
				int z = kholinar.getZ() + (rathalas.getZ() - kholinar.getZ()) * t / 64;
				range = map.regionAt(x, z) == RosharRegion.SUNMAKER_MOUNTAINS && map.mountain(x, z) > 0.5;
			}
		}
		helper.assertTrue(range, "the sunmaker mountains should lie between kholinar and rathalas");
		helper.assertTrue(map.mountain(22864, 2128) > 0.5, "the sunmakers should reach west toward jah keved");

		//riino's lighthouse is in shadesmar
		helper.assertTrue(!sites.containsKey("riinos_lighthouse") && cognitive.containsKey("riinos_lighthouse"),
				"riino's lighthouse should be a shadesmar site");

		//alethkar's rivers belong to alethkar, some rise in the sunmakers or the hills
		List<String> foreign = new ArrayList<>();
		for (int x = 24000; x <= 33000; x += 64)
		{
			for (int z = -6560; z <= 2720; z += 64)
			{
				RosharRegion here = map.regionAt(x, z);
				if (map.river(x, z) > 0.95 && here != RosharRegion.ALETHKAR
						&& here != RosharRegion.SUNMAKER_MOUNTAINS && here != RosharRegion.UNCLAIMED_HILLS)
				{
					foreign.add(x + "," + z + " " + here.getName());
				}
			}
		}
		helper.assertTrue(foreign.isEmpty(), "alethi river courses should be alethkar, found "
				+ foreign.size() + " e.g. " + foreign.stream().limit(5).toList());

		//the windrunner rises in the unclaimed hills
		helper.assertTrue(map.regionAt(29508, 6696) == RosharRegion.UNCLAIMED_HILLS && map.river(29508, 6696) > 0.9,
				"the windrunner's head should be in the unclaimed hills");
		BlockPos shulin = sites.get("shulin");
		helper.assertTrue(shulin != null && map.regionAt(shulin.getX(), shulin.getZ()) == RosharRegion.ALETHKAR,
				"shulin should be an alethi town by the hills");
		//no sea level ponds in the unclaimed hills
		for (int[] p : new int[][]{{39616, -1945}, {38016, -1918}, {44032, -1271}, {41152, 2938}, {41824, 5177}})
		{
			helper.assertTrue(map.river(p[0], p[1]) < 0.15, "unclaimed hills pond at " + p[0] + "," + p[1]);
		}

		//herdaz's river runs in one channel from its head to the reshi sea
		helper.assertTrue(riverReachesSea(map, RosharRegion.HERDAZ, 20541, -6432, 7000),
				"the herdaz river should run unbroken to the sea");
		//the long arcs north of herdaz are the reshi isles, broken by sea channels
		for (int[] p : new int[][]{{17904, -16432}, {18288, -16336}})
		{
			boolean isle = false;
			for (int dx = -256; dx <= 256 && !isle; dx += 64)
			{
				for (int dz = -256; dz <= 256 && !isle; dz += 64)
				{
					isle = map.regionAt(p[0] + dx, p[1] + dz) == RosharRegion.RESHI_ISLES;
				}
			}
			helper.assertTrue(isle && map.regionAt(p[0], p[1]) != RosharRegion.HERDAZ,
					"the arc at " + p[0] + "," + p[1] + " should be reshi isles");
		}

		//vedenar on the tarat sea with its river to the west
		BlockPos vedenar = sites.get("vedenar");
		helper.assertTrue(waterWithin(map, vedenar, 0, 1, 400) == RosharRegion.OCEAN,
				"vedenar should face the tarat sea to its south");
		boolean westRiver = false;
		for (int d = 0; d <= 800 && !westRiver; d += 16)
		{
			westRiver = map.river(vedenar.getX() - d, vedenar.getZ()) > 0.9;
		}
		helper.assertTrue(westRiver, "vedenar's river should flow to its west");

		//kharbranth on its own land, facing west, a ridge behind it to the east
		BlockPos kharbranth = sites.get("kharbranth");
		helper.assertTrue(map.regionAt(kharbranth.getX(), kharbranth.getZ()) == RosharRegion.KHARBRANTH,
				"kharbranth should stand on kharbranth's own land");
		helper.assertTrue(waterWithin(map, kharbranth, -1, 0, 250) != null,
				"kharbranth should face the sea to its west");
		helper.assertTrue(waterWithin(map, kharbranth, 1, 0, 600) == null,
				"kharbranth should have its mountain to the east, not open water");
		double city = map.erosion(kharbranth.getX(), kharbranth.getZ());
		double ridge = map.erosion(kharbranth.getX() + 350, kharbranth.getZ());
		helper.assertTrue(ridge < city - 0.15, "kharbranth's ridge should rise east of the city, erosion "
				+ city + " then " + ridge);
		BlockPos fidelity = cognitive.get("unyielding_fidelity");
		helper.assertTrue(fidelity != null && fidelity.distManhattan(kharbranth) < 1000,
				"unyielding fidelity should stand near kharbranth in shadesmar");

		//urithiru in the western part of its range
		BlockPos tower = map.urithiruSite();
		int west = 0;
		int east = 0;
		for (int d = 32; d <= 6000; d += 32)
		{
			west += map.regionAt(tower.getX() - d, tower.getZ()) == RosharRegion.URITHIRU ? 1 : 0;
			east += map.regionAt(tower.getX() + d, tower.getZ()) == RosharRegion.URITHIRU ? 1 : 0;
		}
		helper.assertTrue(east > west * 1.3, "urithiru should sit in the range's west, " + west + " west " + east + " east");
		helper.succeed();
	}

	private static boolean riverWithin(RosharMap map, BlockPos from, int reach)
	{
		for (int dx = -reach; dx <= reach; dx += 16)
		{
			for (int dz = -reach; dz <= reach; dz += 16)
			{
				if (map.river(from.getX() + dx, from.getZ() + dz) > 0.9)
				{
					return true;
				}
			}
		}
		return false;
	}

	private static boolean regionWithin(RosharMap map, BlockPos from, RosharRegion target, int reach)
	{
		for (int dx = -reach; dx <= reach; dx += 16)
		{
			for (int dz = -reach; dz <= reach; dz += 16)
			{
				if (map.regionAt(from.getX() + dx, from.getZ() + dz) == target)
				{
					return true;
				}
			}
		}
		return false;
	}

	//flood along one country's channel from near a river head until it meets painted water
	private static boolean riverReachesSea(RosharMap map, RosharRegion country, int headX, int headZ, int reach)
	{
		return riverReaches(map, country, headX, headZ, reach, RosharRegion::isWater);
	}

	//null country follows the channel across borders
	private static boolean riverReaches(RosharMap map, RosharRegion country, int headX, int headZ, int reach,
			Predicate<RosharRegion> target)
	{
		int step = 32;
		int n = reach * 2 / step + 1;
		boolean[] seen = new boolean[n * n];
		ArrayDeque<int[]> open = new ArrayDeque<>();
		for (int i = 0; i < n * n; i++)
		{
			int x = headX - reach + i % n * step;
			int z = headZ - reach + i / n * step;
			if (Math.hypot(x - headX, z - headZ) < 300 && map.river(x, z) > 0.9)
			{
				seen[i] = true;
				open.add(new int[]{i % n, i / n});
			}
		}
		while (!open.isEmpty())
		{
			int[] c = open.poll();
			for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
			{
				int cx = c[0] + d[0];
				int cz = c[1] + d[1];
				if (cx < 0 || cz < 0 || cx >= n || cz >= n || seen[cz * n + cx])
				{
					continue;
				}
				int x = headX - reach + cx * step;
				int z = headZ - reach + cz * step;
				RosharRegion here = map.regionAt(x, z);
				if (target.test(here))
				{
					return true;
				}
				if (map.river(x, z) > 0.9 && !here.isWater() && (country == null || here == country))
				{
					seen[cz * n + cx] = true;
					open.add(new int[]{cx, cz});
				}
			}
		}
		return false;
	}

	//thaylenah, the frostlands coast and the southern rivers as the books lay them out
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void southernRosharFollowsTheBooks(GameTestHelper helper)
	{
		RosharMap map = RosharMap.get();
		Map<String, BlockPos> sites = map.physicalSites();
		Map<String, BlockPos> cognitive = map.cognitiveSites();

		//longbrow's straits cut thaylenah off from the frostlands
		int step = 32;
		int minX = -2000;
		int minZ = 16000;
		int w = 24000 / step;
		int h = 11000 / step;
		int[] island = new int[w * h];
		List<Integer> sizes = new ArrayList<>();
		BlockPos city = sites.get("thaylen_city");
		int cityIsland;
		List<String> joined = new ArrayList<>();
		for (int start = 0; start < w * h; start++)
		{
			if (island[start] != 0 || map.regionAt(minX + start % w * step, minZ + start / w * step)
					!= RosharRegion.THAYLENAH)
			{
				continue;
			}
			int id = sizes.size() + 1;
			int size = 0;
			ArrayDeque<Integer> open = new ArrayDeque<>();
			open.add(start);
			island[start] = id;
			while (!open.isEmpty())
			{
				int c = open.poll();
				size++;
				int cx = c % w;
				int cz = c / w;
				for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
				{
					int nx = cx + d[0];
					int nz = cz + d[1];
					if (nx < 0 || nz < 0 || nx >= w || nz >= h || island[nz * w + nx] != 0)
					{
						continue;
					}
					RosharRegion r = map.regionAt(minX + nx * step, minZ + nz * step);
					if (r == RosharRegion.THAYLENAH)
					{
						island[nz * w + nx] = id;
						open.add(nz * w + nx);
					}
					else if (!r.isWater() && joined.size() < 5)
					{
						joined.add((minX + nx * step) + "," + (minZ + nz * step) + " " + r.getName());
					}
				}
			}
			sizes.add(size);
		}
		helper.assertTrue(joined.isEmpty(), "thaylenah should touch no other land, found " + joined);
		cityIsland = islandNear(island, w, (city.getX() - minX) / step, (city.getZ() - minZ) / step);
		helper.assertTrue(cityIsland > 0, "thaylen city should stand on thaylenah");
		List<Integer> big = sizes.stream().filter(n -> n > 2000).sorted(Collections.reverseOrder()).toList();
		helper.assertTrue(!big.isEmpty() && sizes.get(cityIsland - 1).equals(big.get(0)),
				"thaylen city should be on thaylenah's largest island " + big);

		//klna on the same island's north shore, east of the city, facing the straits
		BlockPos klna = sites.get("klna");
		helper.assertTrue(klna != null && klna.getX() > city.getX() + 2000,
				"klna should stand east of thaylen city");
		int klnaIsland = islandNear(island, w, (klna.getX() - minX) / step, (klna.getZ() - minZ) / step);
		helper.assertTrue(klnaIsland == cityIsland, "klna should share thaylen city's island");
		helper.assertTrue(waterWithin(map, klna, 0, -1, 400) != null, "klna should face the straits to its north");

		//new natanan is the easternmost city, dawn's shadow looks to it as the nearest town past the plains
		BlockPos natanan = sites.get("new_natanan");
		helper.assertTrue(map.regionAt(natanan.getX(), natanan.getZ()) == RosharRegion.FROSTLANDS,
				"new natanan should stand on the frostlands peninsula");
		sites.forEach((name, p) -> helper.assertTrue(p.getX() <= natanan.getX(),
				name + " should not lie east of new natanan"));
		BlockPos dawn = sites.get("dawns_shadow");
		helper.assertTrue(dawn != null && map.regionAt(dawn.getX(), dawn.getZ()) == RosharRegion.UNCLAIMED_HILLS,
				"dawn's shadow should stand east of the unclaimed hills");
		helper.assertTrue(waterWithin(map, dawn, 1, 0, 600) == RosharRegion.OCEAN,
				"dawn's shadow should face the eastern sea");
		String nearest = sites.entrySet().stream()
				.filter(e -> !e.getKey().equals("dawns_shadow"))
				//the plains' war camps are not towns
				.filter(e -> !e.getKey().startsWith("warcamp_")
						&& !List.of("narak", "narak_oathgate", "the_tower").contains(e.getKey()))
				.min((a, b) -> Double.compare(a.getValue().distSqr(dawn), b.getValue().distSqr(dawn)))
				.map(Map.Entry::getKey).orElse("");
		helper.assertTrue(nearest.equals("new_natanan"), "new natanan should be dawn's shadow's nearest town, not "
				+ nearest);

		//the shallow crypts are a port on the frostlands' south coast, west of the plains
		BlockPos crypts = sites.get("shallow_crypts");
		helper.assertTrue(crypts != null && map.regionAt(crypts.getX(), crypts.getZ()) == RosharRegion.FROSTLANDS,
				"the shallow crypts should stand in the frostlands");
		helper.assertTrue(waterWithin(map, crypts, 0, 1, 600) == RosharRegion.OCEAN,
				"the shallow crypts should face the southern sea");
		helper.assertTrue(crypts.getX() < map.narakSite().getX(), "the shallow crypts should lie west of the plains");

		//the big river systems all find the sea
		Predicate<RosharRegion> sea = r -> r.water() == RosharRegion.Water.OCEAN
				|| r.water() == RosharRegion.Water.SEA;
		int[][] heads = {{26992, -950}, {-20294, -1648}, {20009, -910}, {18431, 3835}, {-21277, 469}};
		for (int[] head : heads)
		{
			helper.assertTrue(riverReaches(map, null, head[0], head[1], 10000, sea),
					"the river through " + head[0] + "," + head[1] + " should run unbroken to the sea");
		}

		//rivers, not straits: open channel a few hundred blocks wide at most
		List<Integer> runs = new ArrayList<>();
		for (int z = -28000; z <= 28000; z += 224)
		{
			int run = 0;
			for (int x = -48000; x <= 48000; x += step)
			{
				if (map.river(x, z) > 0.95 && !map.regionAt(x, z).isWater())
				{
					run += step;
				}
				else if (run > 0)
				{
					runs.add(run);
					run = 0;
				}
			}
		}
		Collections.sort(runs);
		int median = runs.get(runs.size() / 2);
		helper.assertTrue(median <= 224, "river channels should be narrow, median run " + median + " blocks");

		//shadesmar landmarks are filed in shadesmar
		for (String name : List.of("riinos_lighthouse", "unyielding_fidelity", "abiding_light",
				"cultivation_perpendicularity"))
		{
			helper.assertTrue(cognitive.containsKey(name), name + " should be a shadesmar site");
		}
		//abiding light at the head of the long peninsula toward lasting integrity
		BlockPos light = cognitive.get("abiding_light");
		helper.assertTrue(map.river(light.getX(), light.getZ()) > 0.9, "abiding light should stand on its peninsula");
		helper.succeed();
	}

	//island id at or beside a shore cell, the border warp can put a port's own cell in the sea
	private static int islandNear(int[] island, int w, int cx, int cz)
	{
		for (int r = 0; r <= 8; r++)
		{
			for (int dz = -r; dz <= r; dz++)
			{
				for (int dx = -r; dx <= r; dx++)
				{
					int i = (cz + dz) * w + cx + dx;
					if (i >= 0 && i < island.length && island[i] != 0)
					{
						return island[i];
					}
				}
			}
		}
		return 0;
	}

	//first water region walking from a site, null if none within reach
	private static RosharRegion waterWithin(RosharMap map, BlockPos from, int dx, int dz, int reach)
	{
		for (int d = 0; d <= reach; d += 16)
		{
			RosharRegion r = map.regionAt(from.getX() + dx * d, from.getZ() + dz * d);
			if (r.isWater())
			{
				return r;
			}
		}
		return null;
	}

	//shadesmar is roshar's subastral, so its sea must sit on roshar's land and its land on roshar's sea
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shadesmarMirrorsRoshar(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		LevelStem stem = loadStem(server, "shadesmar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("shadesmar should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor shadesmar = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());
		int sea = gen.getSeaLevel();

		//alethkar's heartland is bead sea, roshar's open ocean is solid ground
		int[][] seaProbes = {{25760, 2263}, {-13088, 3289}, {-26688, -3807}};
		for (int[] probe : seaProbes)
		{
			String biome = biomeName(gen, random, probe[0], probe[1]);
			int y = gen.getBaseHeight(probe[0], probe[1], Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
			helper.assertTrue(biome.equals("shadesmar_bead_sea") && y < sea,
					"roshar land at " + probe[0] + "," + probe[1] + " should be bead sea, got " + biome + " at y " + y);
		}
		int[][] landProbes = {{120000, 0}, {0, 40000}, {-60000, 0}};
		for (int[] probe : landProbes)
		{
			String biome = biomeName(gen, random, probe[0], probe[1]);
			int y = gen.getBaseHeight(probe[0], probe[1], Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
			helper.assertTrue(biome.equals("shadesmar_obsidian_plains") && y >= sea,
					"roshar ocean at " + probe[0] + "," + probe[1] + " should be shadesmar land, got " + biome + " at y " + y);
		}

		//the purelake stands as a mountain range in shadesmar
		int lakeY = gen.getBaseHeight(-272, -1936, Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
		String lakeBiome = biomeName(gen, random, -272, -1936);
		CosmereAPI.logger.info("shadesmar purelake y {} biome {}", lakeY, lakeBiome);
		helper.assertTrue(lakeBiome.equals("shadesmar_obsidian_plains") && lakeY >= sea + 25,
				"the purelake should be shadesmar mountains, got " + lakeBiome + " at y " + lakeY);
		//the horneater lakes come from their calderas, not the map, and still stand as land
		HorneaterCalderas.Caldera pool = HorneaterCalderas.pool().orElseThrow();
		int poolY = gen.getBaseHeight(pool.x(), pool.z(), Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
		helper.assertTrue(poolY >= sea, "the pool's lake should be shadesmar land, floor was y " + poolY);
		//a step in roshar is a step in shadesmar
		var types = server.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE);
		helper.assertTrue(DimensionType.getTeleportationScale(types.get(Surgebinding.rl("roshar_type")),
						types.get(Surgebinding.rl("shadesmar_type"))) == 1,
				"roshar and shadesmar should share one scale");

		RosharMap map = RosharMap.get();
		//spren cities sit on the land strips that roshar's rivers make in shadesmar
		map.cognitiveSites().forEach((name, p) ->
		{
			int y = gen.getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
			CosmereAPI.logger.info("shadesmar site {} at {},{} y {} biome {}", name, p.getX(), p.getZ(), y,
					biomeName(gen, random, p.getX(), p.getZ()));
			//nohadon's stairways and cultivation's pillar rise out of the beads, the rest stand on land
			if (!name.equals("nohadons_stairways") && !name.equals("cultivation_perpendicularity"))
			{
				helper.assertTrue(y >= sea, "shadesmar site " + name + " should be on land, floor was y " + y);
			}
		});
		//kholinar's and vedenar's gates open onto the beads, the river strips lie off them
		for (String city : List.of("kholinar", "vedenar"))
		{
			BlockPos p = map.physicalSites().get(city);
			int y = gen.getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
			helper.assertTrue(y < sea, city + "'s gate should stand over the beads in shadesmar, floor was y " + y);
		}
		if (!PREVIEWS)
		{
			helper.succeed();
			return;
		}
		int w = map.width() * RosharMap.BLOCKS_PER_PIXEL / PREVIEW_STEP;
		int h = map.height() * RosharMap.BLOCKS_PER_PIXEL / PREVIEW_STEP;
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		IntStream.range(0, h).parallel().forEach(pz ->
		{
			for (int px = 0; px < w; px++)
			{
				int x = (px - w / 2) * PREVIEW_STEP;
				int z = (pz - h / 2) * PREVIEW_STEP;
				int y = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, shadesmar, random);
				img.setRGB(px, pz, shade(biomeName(gen, random, x, z), y, sea));
			}
		});
		try
		{
			ImageIO.write(img, "png", new File("debug/shadesmar_preview.png"));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not write shadesmar preview", e);
		}
		helper.succeed();
	}

	//terrain shapes from the books, chasm depth, worn pillars, the tower's mountain, the coasts and the purelake
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void rosharTerrainFollowsTheBooks(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		LevelStem stem = loadStem(server, "roshar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("roshar should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor roshar = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());
		RosharMap map = RosharMap.get();
		int sea = gen.getSeaLevel();
		BlockPos narak = map.narakSite();
		int radius = map.shatteredRadius();
		//every shape is logged before any fails, so one run shows them all
		List<String> fails = new ArrayList<>();
		BiConsumer<Boolean, String> check = (ok, why) ->
		{
			if (!ok)
			{
				fails.add(why);
			}
		};

		//chasms in the unworn west run fifty to a hundred fifty feet deep
		List<Integer> tops = Collections.synchronizedList(new ArrayList<>());
		List<Integer> floors = Collections.synchronizedList(new ArrayList<>());
		IntStream.range(0, 6000).parallel().forEach(k ->
		{
			int x = narak.getX() - radius + (int) (k * 0.618034 % 1.0 * radius * 0.8);
			int z = narak.getZ() + (int) ((k * 0.754878 % 1.0 - 0.5) * radius);
			if (ShatteredPattern.fromCrater(x, z) < 300 || ShatteredPattern.towerEdge(x, z) < 200)
			{
				return;
			}
			double depth = ShatteredPattern.chasmDepth(x, z);
			if (depth < -16 && depth > -1000)
			{
				tops.add(gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
			}
			else if (depth > 12)
			{
				floors.add(gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random));
			}
		});
		int drop = percentile(tops, 0.5) - percentile(floors, 0.5);
		CosmereAPI.logger.info("roshar chasm drop {}: tops p10 {} median {} p90 {}, floors median {}",
				drop, percentile(tops, 0.1), percentile(tops, 0.5), percentile(tops, 0.9),
				percentile(floors, 0.5));
		check.accept(drop >= 15 && drop <= 46,
				"chasms should run about 15 to 46 blocks deep, median drop was " + drop);

		//the storm worn east is mostly spindly pillars rising off the chasm floor
		int patchX = narak.getX() + (int) (radius * 0.8);
		int patchZ = narak.getZ() - 240;
		List<int[]> pillars = Collections.synchronizedList(new ArrayList<>());
		IntStream.range(0, 400).parallel().forEach(cell ->
		{
			int x0 = Math.floorDiv(patchX, 24) * 24 + (cell % 20) * 24;
			int z0 = Math.floorDiv(patchZ, 24) * 24 + (cell / 20) * 24;
			int[] best = null;
			double bestPillar = 0;
			for (int i = 0; i < 24 * 24; i++)
			{
				int x = x0 + i % 24;
				int z = z0 + i / 24;
				double pillar = ShatteredPattern.pillar(x, z);
				if (pillar < bestPillar && ShatteredPattern.chasmDepth(x, z) <= 0)
				{
					bestPillar = pillar;
					best = new int[]{x, z};
				}
			}
			if (best != null)
			{
				pillars.add(best);
			}
		});
		List<Integer> rises = Collections.synchronizedList(new ArrayList<>());
		pillars.stream().limit(12).parallel().forEach(p ->
		{
			int top = gen.getBaseHeight(p[0], p[1], Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
			for (int a = 0; a < 16; a++)
			{
				int x = p[0] + (int) (Math.cos(a * Math.PI / 8) * 11);
				int z = p[1] + (int) (Math.sin(a * Math.PI / 8) * 11);
				if (ShatteredPattern.chasmDepth(x, z) > 6)
				{
					rises.add(top - gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random));
					return;
				}
			}
		});
		CosmereAPI.logger.info("roshar worn east pillars {} in 400 squares, rises {}", pillars.size(), rises);
		check.accept(pillars.size() >= 15,
				"the worn east should stand full of pillars, found " + pillars.size());
		check.accept(!rises.isEmpty() && percentile(rises, 0.5) >= 15,
				"pillars should rise from the chasm floor, rises " + rises);

		//the tower leans on peaks behind it, the plaza ends in a drop out front
		BlockPos tower = map.urithiruSite();
		BlockPos plaza = OathgateSites.ringCentre();
		double back = Math.atan2(tower.getZ() - plaza.getZ(), tower.getX() - plaza.getX());
		int target = 250;
		List<Integer> behind = Collections.synchronizedList(new ArrayList<>());
		List<Integer> front = Collections.synchronizedList(new ArrayList<>());
		IntStream.rangeClosed(-8, 8).parallel().forEach(i ->
		{
			double a = back + Math.toRadians(i * 5);
			behind.add(gen.getBaseHeight(plaza.getX() + (int) (Math.cos(a) * 495),
					plaza.getZ() + (int) (Math.sin(a) * 495), Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
			double f = a + Math.PI;
			front.add(gen.getBaseHeight(plaza.getX() + (int) (Math.cos(f) * 700),
					plaza.getZ() + (int) (Math.sin(f) * 700), Heightmap.Types.WORLD_SURFACE_WG, roshar, random));
		});
		CosmereAPI.logger.info("roshar urithiru behind the tower {} in front {}", behind, front);
		check.accept(percentile(behind, 1.0) >= target + 30,
				"peaks should rise behind the tower, heights " + behind);
		check.accept(percentile(front, 0.5) <= target - 20,
				"the plateau should fall away in front of the tower, heights " + front);

		//the purelake is mid calf, six feet at its deepest
		List<Integer> lakeDepths = Collections.synchronizedList(new ArrayList<>());
		IntStream.range(0, 120 * 70).parallel().forEach(i ->
		{
			int x = -27000 + (i % 120) * 256;
			int z = -18700 + (i / 120) * 256;
			if (map.lake(x, z) >= 0.99)
			{
				lakeDepths.add(sea - gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random));
			}
		});
		long dry = lakeDepths.stream().filter(d -> d <= 0).count();
		CosmereAPI.logger.info("roshar purelake depth {} samples: p10 {} median {} p90 {} max {}, dry {}",
				lakeDepths.size(), percentile(lakeDepths, 0.1), percentile(lakeDepths, 0.5),
				percentile(lakeDepths, 0.9), percentile(lakeDepths, 1.0), dry);
		check.accept(lakeDepths.size() > 50, "should find the purelake, " + lakeDepths.size() + " samples");
		check.accept(percentile(lakeDepths, 0.5) >= 1 && percentile(lakeDepths, 0.5) <= 2,
				"the purelake should be about a block deep, median " + percentile(lakeDepths, 0.5));
		check.accept(percentile(lakeDepths, 0.9) <= 3 && percentile(lakeDepths, 1.0) <= 5,
				"the purelake should never run deep, depths " + lakeDepths.stream().sorted().toList());
		check.accept(dry * 10 <= lakeDepths.size(), "the open purelake should stay under water, dry " + dry);

		//country coasts, freshwater lake shores and a broken up reshi isles
		Map<String, Map<String, Integer>> coasts = new ConcurrentHashMap<>();
		List<String> seaOnLake = Collections.synchronizedList(new ArrayList<>());
		Map<String, List<Integer>> heights = new ConcurrentHashMap<>();
		int cols = map.width() * RosharMap.BLOCKS_PER_PIXEL / 128;
		int rows = map.height() * RosharMap.BLOCKS_PER_PIXEL / 128;
		IntStream.range(0, cols * rows).parallel().forEach(i ->
		{
			int x = (i % cols - cols / 2) * 128;
			int z = (i / cols - rows / 2) * 128;
			RosharRegion region = map.regionAt(x, z);
			if (region.isWater())
			{
				return;
			}
			String biome = biomeName(gen, random, x, z);
			coasts.computeIfAbsent(region.getName(), k -> new ConcurrentHashMap<>())
					.merge(biome, 1, Integer::sum);
			if (map.lake(x, z) > 0.3 && (biome.equals("ocean") || biome.equals("shore")))
			{
				seaOnLake.add(x + "," + z + " " + biome);
			}
			if (region == RosharRegion.THAYLENAH && i % 4 == 0)
			{
				heights.computeIfAbsent("thaylenah", k -> Collections.synchronizedList(new ArrayList<>()))
						.add(gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random));
			}
			if (region == RosharRegion.SHINOVAR)
			{
				boolean coast = false;
				boolean inland = true;
				for (int d = 0; d < 4; d++)
				{
					int ox = d == 0 ? 1 : d == 1 ? -1 : 0;
					int oz = d == 2 ? 1 : d == 3 ? -1 : 0;
					RosharRegion near = map.regionAt(x + ox * 160, z + oz * 160);
					RosharRegion far = map.regionAt(x + ox * 1600, z + oz * 1600);
					coast |= near == RosharRegion.OCEAN || near == RosharRegion.RESHI_SEA;
					inland &= !far.isWater();
				}
				//inland cells far outnumber the coast, a median needs only a share of them
				String key = coast ? "shinovar_coast" : inland && i % 8 == 0 ? "shinovar_inland" : null;
				if (key != null)
				{
					heights.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<>()))
							.add(gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random));
				}
			}
		});
		coasts.forEach((region, counts) -> CosmereAPI.logger.info("roshar land biomes {}: {}", region, counts));
		heights.forEach((key, ys) -> CosmereAPI.logger.info("roshar height {}: p10 {} median {} p90 {} of {}",
				key, percentile(ys, 0.1), percentile(ys, 0.5), percentile(ys, 0.9), ys.size()));
		check.accept(seaOnLake.isEmpty(), "the purelake shore should not take sea biomes, " + seaOnLake);
		Map<String, Integer> frost = coasts.getOrDefault("frostlands", Map.of());
		check.accept(!frost.containsKey("river") && !frost.containsKey("shore")
						&& frost.containsKey("frostlands_river"),
				"the frostlands should keep cold rivers and shores, saw " + frost);
		Map<String, Integer> isles = coasts.getOrDefault("reshi_isles", Map.of());
		check.accept(!isles.containsKey("shore") && !isles.containsKey("ocean"),
				"the reshi isles should keep hot shores and the reshi sea, saw " + isles);
		check.accept(percentile(heights.get("thaylenah"), 0.5) >= 40,
				"thaylenah should be mountainous, heights " + percentile(heights.get("thaylenah"), 0.5));
		check.accept(percentile(heights.get("shinovar_coast"), 0.5)
						>= percentile(heights.get("shinovar_inland"), 0.5) + 20,
				"shinovar's coast should be a mountain range, coast "
						+ percentile(heights.get("shinovar_coast"), 0.5)
						+ " inland " + percentile(heights.get("shinovar_inland"), 0.5));

		//the north rim isles are many islands with sea between, not one landmass
		int gw = (10368 + 8352) / 64;
		int gh = (22240 - 18336) / 64;
		boolean[] land = new boolean[gw * gh];
		int landCount = 0;
		int seaCount = 0;
		for (int i = 0; i < land.length; i++)
		{
			RosharRegion region = map.regionAt(-8352 + (i % gw) * 64, -22240 + (i / gw) * 64);
			land[i] = region == RosharRegion.RESHI_ISLES;
			landCount += land[i] ? 1 : 0;
			seaCount += region == RosharRegion.RESHI_SEA ? 1 : 0;
		}
		int islands = 0;
		for (int i = 0; i < land.length; i++)
		{
			if (!land[i])
			{
				continue;
			}
			islands++;
			List<Integer> stack = new ArrayList<>(List.of(i));
			land[i] = false;
			while (!stack.isEmpty())
			{
				int j = stack.remove(stack.size() - 1);
				int jx = j % gw;
				int jz = j / gw;
				for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
				{
					int nx = jx + o[0];
					int nz = jz + o[1];
					if (nx >= 0 && nz >= 0 && nx < gw && nz < gh && land[nz * gw + nx])
					{
						land[nz * gw + nx] = false;
						stack.add(nz * gw + nx);
					}
				}
			}
		}
		CosmereAPI.logger.info("roshar reshi isles north rim: {} islands, land {} reshi sea {}",
				islands, landCount, seaCount);
		check.accept(islands >= 12,
				"the reshi isles should be an archipelago, found " + islands + " islands");
		check.accept(seaCount * 4 >= landCount, "sea channels should run between the isles, land "
				+ landCount + " sea " + seaCount);
		helper.assertTrue(fails.isEmpty(), String.join("; ", fails));
		helper.succeed();
	}

	//kharbranth climbs the sides of a wedge cleft cut west into its mountain, sheltered from the storms
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void kharbranthStandsInItsCleft(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		LevelStem stem = loadStem(server, "roshar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("roshar should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor roshar = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());
		RosharMap map = RosharMap.get();
		int sea = gen.getSeaLevel();
		BlockPos site = map.physicalSites().get("kharbranth");
		BlockPos mouth = KharbranthCleft.mouth();
		BlockPos centre = KharbranthCleft.centre();
		double[] out = KharbranthCleft.seaward();
		List<String> fails = new ArrayList<>();
		BiConsumer<Boolean, String> check = (ok, why) ->
		{
			if (!ok)
			{
				fails.add(why);
			}
		};
		//t blocks inland along the axis, n blocks across it
		CleftHeight top = (t, n) -> gen.getBaseHeight(
				mouth.getX() + (int) Math.round(-out[0] * t - out[1] * n),
				mouth.getZ() + (int) Math.round(-out[1] * t + out[0] * n),
				Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
		CleftHeight floor = (t, n) -> gen.getBaseHeight(
				mouth.getX() + (int) Math.round(-out[0] * t - out[1] * n),
				mouth.getZ() + (int) Math.round(-out[1] * t + out[0] * n),
				Heightmap.Types.OCEAN_FLOOR_WG, roshar, random);

		double mid = KharbranthCleft.LENGTH / 2;
		int midFloor = floor.at(mid, 0);
		double wallOff = KharbranthCleft.halfWidth(mid) + 30;
		int wallA = top.at(mid, wallOff);
		int wallB = top.at(mid, -wallOff);
		int mouthFloor = floor.at(10, 0);
		double centreT = -((centre.getX() - mouth.getX()) * out[0] + (centre.getZ() - mouth.getZ()) * out[1]);
		int mountainA = top.at(centreT, 200);
		int mountainB = top.at(centreT, -200);
		int siteFloor = gen.getBaseHeight(site.getX(), site.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, roshar, random);
		CosmereAPI.logger.info("roshar kharbranth cleft: seaward {},{} mouth {} {}, walls at mid {} and {}"
						+ " over floor {}, mouth floor {}, mountain {} and {}, site floor {}",
				String.format("%.2f", out[0]), String.format("%.2f", out[1]), mouth.getX(), mouth.getZ(),
				wallA, wallB, midFloor, mouthFloor, mountainA, mountainB, siteFloor);

		check.accept(Math.min(wallA, wallB) >= midFloor + 50, "the cleft walls should stand fifty over its floor"
				+ " at mid depth, walls " + wallA + " and " + wallB + " floor " + midFloor);
		check.accept(Math.max(mountainA, mountainB) >= sea + 80, "kharbranth's mountain should rise eighty over"
				+ " the sea, heights " + mountainA + " and " + mountainB);
		check.accept(Math.abs(mouthFloor - sea) <= 8, "the cleft mouth should open at sea level, floor "
				+ mouthFloor);
		check.accept(!map.regionAt(site.getX(), site.getZ()).isWater() && siteFloor >= sea,
				"kharbranth should still stand on land, floor " + siteFloor);
		helper.assertTrue(fails.isEmpty(), String.join("; ", fails));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void thaylenCitySitsInItsLait(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		LevelStem stem = loadStem(server, "roshar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("roshar should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor roshar = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());
		RosharMap map = RosharMap.get();
		int sea = gen.getSeaLevel();
		BlockPos site = map.physicalSites().get("thaylen_city");
		BlockPos mouth = ThaylenLait.mouth();
		double[] out = ThaylenLait.seaward();
		List<String> fails = new ArrayList<>();
		BiConsumer<Boolean, String> check = (ok, why) ->
		{
			if (!ok)
			{
				fails.add(why);
			}
		};
		//t blocks inland along the axis, n blocks across it
		CleftHeight top = (t, n) -> gen.getBaseHeight(
				mouth.getX() + (int) Math.round(-out[0] * t - out[1] * n),
				mouth.getZ() + (int) Math.round(-out[1] * t + out[0] * n),
				Heightmap.Types.WORLD_SURFACE_WG, roshar, random);

		double depth = ThaylenLait.BOWL_DEPTH;
		double half = ThaylenLait.BOWL_HALF;
		int low = top.at(depth * 0.2, 0);
		int high = top.at(depth * 0.9, 0);
		int back = top.at(depth * 1.3, 0);
		int sideA = top.at(depth * 0.6, half * 1.3);
		int sideB = top.at(depth * 0.6, -half * 1.3);
		int siteGround = gen.getBaseHeight(site.getX(), site.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
		CosmereAPI.logger.info("roshar thaylen lait: seaward {},{} mouth {} {}, wards {} to {}, back wall {},"
						+ " side walls {} and {}, site ground {}",
				String.format("%.2f", out[0]), String.format("%.2f", out[1]), mouth.getX(), mouth.getZ(),
				low, high, back, sideA, sideB, siteGround);

		check.accept(high >= low + 20, "the wards should climb inland, low " + low + " high " + high);
		check.accept(back >= high + 40, "the mountain wall should rise forty over the top ward, wall " + back
				+ " ward " + high);
		check.accept(Math.min(sideA, sideB) >= sea + 60, "the lait's side walls should stand sixty over the sea,"
				+ " walls " + sideA + " and " + sideB);
		check.accept(!map.regionAt(site.getX(), site.getZ()).isWater() && siteGround >= sea,
				"thaylen city should still stand on land, ground " + siteGround);
		helper.assertTrue(fails.isEmpty(), String.join("; ", fails));
		helper.succeed();
	}

	//kholinar stands on rolling high ground among the windblades, the palace on its highest hill
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void kholinarStandsOnRollingHighGround(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		LevelStem stem = loadStem(server, "roshar");
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException("roshar should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings,
				server.registryAccess().lookupOrThrow(Registries.NOISE), helper.getLevel().getSeed());
		LevelHeightAccessor roshar = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());
		RosharMap map = RosharMap.get();
		int sea = gen.getSeaLevel();
		BlockPos site = map.physicalSites().get("kholinar");
		BlockPos hill = KholinarHill.hill();
		BlockPos centre = KholinarHill.centre();
		List<String> fails = new ArrayList<>();
		BiConsumer<Boolean, String> check = (ok, why) ->
		{
			if (!ok)
			{
				fails.add(why);
			}
		};
		int siteY = gen.getBaseHeight(site.getX(), site.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
		int hillY = gen.getBaseHeight(hill.getX(), hill.getZ(), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
		//the rim of the rise against the land well past it, direction by direction
		List<Integer> rims = new ArrayList<>();
		List<Integer> eases = new ArrayList<>();
		for (int i = 0; i < 16; i++)
		{
			double a = i * Math.PI / 8;
			int rim = gen.getBaseHeight(centre.getX() + (int) (Math.cos(a) * 500),
					centre.getZ() + (int) (Math.sin(a) * 500), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
			int past = gen.getBaseHeight(centre.getX() + (int) (Math.cos(a) * 650),
					centre.getZ() + (int) (Math.sin(a) * 650), Heightmap.Types.WORLD_SURFACE_WG, roshar, random);
			rims.add(rim);
			eases.add(Math.abs(rim - past));
		}
		//river channels through the rise still run under the sea line
		List<Integer> channel = new ArrayList<>();
		int reach = (int) KholinarHill.RISE_INNER;
		for (int dx = -reach; dx <= reach; dx += 8)
		{
			for (int dz = -reach; dz <= reach; dz += 8)
			{
				int x = centre.getX() + dx;
				int z = centre.getZ() + dz;
				if (dx * dx + dz * dz <= reach * reach && map.river(x, z) > 0.97)
				{
					channel.add(gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random));
				}
			}
		}
		int ease = percentile(eases, 0.5);
		CosmereAPI.logger.info("roshar kholinar: hillward {},{} site ground {}, palace hill {}, rim median {}"
						+ " eases {} from the land past it, {} river channel samples median floor {}",
				KholinarHill.hillward()[0], KholinarHill.hillward()[1], siteY, hillY, percentile(rims, 0.5), ease,
				channel.size(), channel.isEmpty() ? "none" : percentile(channel, 0.5));

		check.accept(siteY >= sea + 25, "kholinar should stand on high ground, site ground " + siteY);
		check.accept(hillY >= siteY + 15, "the palace hill should rise over the city, hill " + hillY
				+ " site " + siteY);
		check.accept(ease <= 20, "the rise should ease back to the land round it, rim and beyond differ by "
				+ eases);
		check.accept(channel.isEmpty() || percentile(channel, 0.5) <= sea,
				"rivers should still cut through kholinar's rise, channel floors " + channel);
		helper.assertTrue(fails.isEmpty(), String.join("; ", fails));
		helper.succeed();
	}

	@FunctionalInterface
	private interface CleftHeight
	{
		int at(double t, double n);
	}

	//one biome's share of a region's own biomes, rivers and coasts left out
	private static double share(Map<String, Map<String, Integer>> byRegion, String region, String biome)
	{
		Map<String, Integer> counts = byRegion.getOrDefault(region, Map.of());
		int all = counts.entrySet().stream()
				.filter(e -> !List.of("ocean", "shore", "river").contains(e.getKey())
						&& !e.getKey().endsWith("_shore") && !e.getKey().endsWith("_river") && !e.getKey().endsWith("_sea"))
				.mapToInt(Map.Entry::getValue).sum();
		return all == 0 ? 0 : counts.getOrDefault(biome, 0) / (double) all;
	}

	public static LevelStem loadStem(MinecraftServer server, String dimension)
	{
		ResourceLocation path = Surgebinding.rl("dimension/" + dimension + ".json");
		try (Reader reader = server.getResourceManager().getResourceOrThrow(path).openAsReader())
		{
			JsonElement json = JsonParser.parseReader(reader);
			return LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), json)
					.getOrThrow(error -> new IllegalStateException("bad roshar dimension: " + error));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not read " + path, e);
		}
	}

	private static String biomeName(ChunkGenerator gen, RandomState random, int x, int z)
	{
		Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(
				QuartPos.fromBlock(x), QuartPos.fromBlock(64), QuartPos.fromBlock(z), random.sampler());
		return biome.unwrapKey().map(k -> k.location().getPath()).orElse("unknown");
	}

	//hillshaded close-up of real terrain, for judging mountain shapes
	private static final int RELIEF_SIZE = 384;
	private static final int RELIEF_STEP = 16;

	//the whole chasm pattern from above, plateaus light and chasms dark, 8 blocks a pixel
	private static void writeShatteredPattern(RosharMap map, BlockPos narak)
	{
		int step = 8;
		int w = 1600;
		int h = 1400;
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		IntStream.range(0, h).parallel().forEach(pz ->
		{
			for (int px = 0; px < w; px++)
			{
				int x = narak.getX() + (px - w / 2) * step;
				int z = narak.getZ() + (pz - h / 2) * step;
				double d = ShatteredPattern.chasmDepth(x, z);
				int rgb = d <= -1000 ? 0x404850 : d > 0 ? 0x2A2420 : 0xC8BCA8;
				img.setRGB(px, pz, rgb);
			}
		});
		try
		{
			ImageIO.write(img, "png", new File("debug/roshar_shattered_pattern.png"));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not write shattered pattern", e);
		}
	}

	public static void writeRelief(String name, int cx, int cz, int step,
	                                LevelHeightAccessor roshar, ChunkGenerator gen, RandomState random)
	{
		int[] ys = new int[RELIEF_SIZE * RELIEF_SIZE];
		IntStream.range(0, RELIEF_SIZE).parallel().forEach(pz ->
		{
			for (int px = 0; px < RELIEF_SIZE; px++)
			{
				int x = cx + (px - RELIEF_SIZE / 2) * step;
				int z = cz + (pz - RELIEF_SIZE / 2) * step;
				ys[pz * RELIEF_SIZE + px] = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, roshar, random);
			}
		});
		int sea = gen.getSeaLevel();
		BufferedImage img = new BufferedImage(RELIEF_SIZE, RELIEF_SIZE, BufferedImage.TYPE_INT_RGB);
		for (int pz = 0; pz < RELIEF_SIZE; pz++)
		{
			for (int px = 0; px < RELIEF_SIZE; px++)
			{
				int y = ys[pz * RELIEF_SIZE + px];
				int west = ys[pz * RELIEF_SIZE + Math.max(px - 1, 0)];
				int north = ys[Math.max(pz - 1, 0) * RELIEF_SIZE + px];
				//light from the north west
				float shade = Mth.clamp(1f + ((y - west) + (y - north)) / (float) step, 0.35f, 1.6f);
				float t = Mth.clamp((y - sea) / 300f, 0f, 1f);
				int r, g, b;
				if (y < sea)
				{
					r = 40;
					g = 70;
					b = 150;
				}
				else if (y > 230)
				{
					r = 235;
					g = 235;
					b = 240;
				}
				else
				{
					r = (int) Mth.lerp(t, 110, 150);
					g = (int) Mth.lerp(t, 140, 140);
					b = (int) Mth.lerp(t, 80, 140);
				}
				img.setRGB(px, pz, (Math.min(255, (int) (r * shade)) << 16)
						| (Math.min(255, (int) (g * shade)) << 8) | Math.min(255, (int) (b * shade)));
			}
		}
		try
		{
			ImageIO.write(img, "png", new File("debug/" + name + ".png"));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not write " + name, e);
		}
	}

	//top-down render of the real generator output, for eyeballing against the map
	private static int percentile(List<Integer> values, double p)
	{
		//no samples reads as far out of range, so the check fails with a message
		if (values == null || values.isEmpty())
		{
			return Integer.MIN_VALUE / 2;
		}
		List<Integer> sorted = values.stream().sorted().toList();
		return sorted.get((int) Math.min(sorted.size() - 1, sorted.size() * p));
	}

	private static void writePreview(LevelHeightAccessor roshar, ChunkGenerator gen, RandomState random,
	                                 Map<String, List<Integer>> heights, Map<String, Map<String, Integer>> biomesByRegion)
	{
		RosharMap map = RosharMap.get();
		int w = map.width() * RosharMap.BLOCKS_PER_PIXEL / PREVIEW_STEP;
		int h = map.height() * RosharMap.BLOCKS_PER_PIXEL / PREVIEW_STEP;
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		int sea = gen.getSeaLevel();

		RosharRegion[] cells = new RosharRegion[w * h];
		String[] biomes = new String[w * h];
		IntStream.range(0, h).parallel().forEach(pz ->
		{
			for (int px = 0; px < w; px++)
			{
				int x = (px - w / 2) * PREVIEW_STEP;
				int z = (pz - h / 2) * PREVIEW_STEP;
				int i = pz * w + px;
				biomes[i] = biomeName(gen, random, x, z);
				cells[i] = map.regionAt(x, z);
				biomesByRegion.computeIfAbsent(cells[i].getName(), k -> new ConcurrentHashMap<>())
						.merge(biomes[i], 1, Integer::sum);
			}
		});

		//every nth cell of a region, so its heights cover the whole country, not the rows a thread reached first
		int[] counts = new int[RosharRegion.values().length];
		for (RosharRegion cell : cells)
		{
			counts[cell.ordinal()]++;
		}
		int[] seen = new int[counts.length];
		List<Integer> picked = new ArrayList<>();
		for (int i = 0; i < cells.length; i++)
		{
			int o = cells[i].ordinal();
			int stride = PREVIEWS ? 1 : Math.max(1, counts[o] / HEIGHT_SAMPLES);
			if (seen[o]++ % stride == 0)
			{
				picked.add(i);
			}
		}
		picked.parallelStream().forEach(i ->
		{
			int px = i % w;
			int pz = i / w;
			int y = gen.getBaseHeight((px - w / 2) * PREVIEW_STEP, (pz - h / 2) * PREVIEW_STEP,
					Heightmap.Types.OCEAN_FLOOR_WG, roshar, random);
			heights.computeIfAbsent(cells[i].getName(), k -> Collections.synchronizedList(new ArrayList<>())).add(y);
			img.setRGB(px, pz, shade(biomes[i], y, sea));
		});

		if (!PREVIEWS)
		{
			return;
		}
		try
		{
			File out = new File("debug/roshar_preview.png");
			out.getParentFile().mkdirs();
			ImageIO.write(img, "png", out);
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not write roshar preview", e);
		}
	}

	private static final Map<String, Integer> COLOURS = Map.ofEntries(
			Map.entry("ocean", 0x1E3C8C),
			Map.entry("reshi_sea", 0x2E7FD0),
			Map.entry("shore", 0xE0D6A0),
			Map.entry("reshi_shore", 0xE8D890),
			Map.entry("frostlands_shore", 0xC8D0C8),
			Map.entry("frostlands_river", 0x6A9AD0),
			Map.entry("river", 0x3A78E0),
			Map.entry("purelake", 0x5ED0EA),
			Map.entry("purelake_islands", 0x4CB070),
			Map.entry("shinovar", 0x3CB043),
			Map.entry("shinovar_plains", 0x8CD66A),
			Map.entry("shinovar_orchards", 0x2E9A36),
			Map.entry("shinovar_highlands", 0x6CC070),
			Map.entry("misted_foothills", 0xA0A078),
			Map.entry("misted_mountains", 0x8A8A8A),
			Map.entry("misted_summits", 0xE0E8F0),
			Map.entry("iri", 0x9CCB5E),
			Map.entry("iri_hills", 0x86B04E),
			Map.entry("iri_peaks", 0x8A8A8A),
			Map.entry("babatharnam", 0x1F8F4A),
			Map.entry("babatharnam_jungle", 0x14743A),
			Map.entry("babatharnam_highlands", 0x4AA070),
			Map.entry("reshi_isles", 0x1F8F4A),
			Map.entry("reshi_jungle", 0x14743A),
			Map.entry("reshi_highlands", 0x4AA070),
			Map.entry("makabak", 0xD8894A),
			Map.entry("makabak_scrub", 0xC8A050),
			Map.entry("makabak_mesa", 0xB86030),
			Map.entry("urithiru_slopes", 0x8A8A8A),
			Map.entry("urithiru_peaks", 0xE0E8F0),
			Map.entry("urithiru_summit", 0xF4F4FA),
			Map.entry("jah_keved", 0x76AE52),
			Map.entry("jah_keved_forest", 0x5A9440),
			Map.entry("jah_keved_hills", 0x90A868),
			Map.entry("herdaz", 0x8CBC78),
			Map.entry("herdaz_hills", 0x90A868),
			Map.entry("herdaz_crags", 0xA0A078),
			Map.entry("horneater_foothills", 0xA0A078),
			Map.entry("horneater_peaks", 0x8A8A8A),
			Map.entry("horneater_summits", 0xE0E8F0),
			Map.entry("alethkar", 0xB3A65E),
			Map.entry("alethkar_hills", 0x9C9050),
			Map.entry("alethkar_crags", 0x7C7458),
			Map.entry("unclaimed_lowlands", 0x9C9050),
			Map.entry("unclaimed_hills", 0x8F7B52),
			Map.entry("unclaimed_crags", 0x7C7458),
			Map.entry("shattered_plains", 0xBF6F5A),
			Map.entry("shattered_chasms", 0x6E4A3C),
			Map.entry("warcamp_forest", 0x5A6E3C),
			Map.entry("frostlands", 0xD2E4E4),
			Map.entry("frostlands_crags", 0xA8B8C0),
			Map.entry("thaylenah", 0x5E9090),
			Map.entry("thaylenah_highlands", 0x4C7070),
			Map.entry("aimia", 0x7C5E86),
			Map.entry("aimia_highlands", 0x5E4466),
			Map.entry("sea_of_spears", 0x3C8CB4),
			Map.entry("sunmaker_mountains", 0x7A6E5A),
			Map.entry("sunmaker_peaks", 0xE8ECF0),
			Map.entry("kharbranth", 0x88A890),
			Map.entry("kharbranth_heights", 0x6E8070),
			Map.entry("shadesmar_obsidian_plains", 0x3A3050),
			Map.entry("shadesmar_bead_sea", 0x7A5FD8)
	);

	private static int shade(String biome, int y, int sea)
	{
		int rgb = COLOURS.getOrDefault(biome, 0xFF00FF);
		//darker underwater with depth, brighter with altitude on land
		float f = y < sea
		          ? 0.55f + 0.45f * Math.max(0f, 1f - (sea - y) / 40f)
		          : 0.75f + 0.5f * Math.min(1f, (y - sea) / 120f);
		int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * f));
		int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * f));
		int b = Math.min(255, (int) ((rgb & 0xFF) * f));
		return (r << 16) | (g << 8) | b;
	}
}
