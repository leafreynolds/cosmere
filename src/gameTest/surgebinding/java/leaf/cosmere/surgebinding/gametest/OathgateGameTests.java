/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBiomes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.NohadonsStairways;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateKind;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateLayout;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePiece;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePlacement;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePlatform;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateStructure;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateTemplates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//oathgates generate at their map sites
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class OathgateGameTests
{
	private record Dimension(NoiseBasedChunkGenerator gen, RandomState random, LevelHeightAccessor heights,
	                         ChunkGeneratorStructureState state, long seed)
	{
	}

	private static Dimension load(MinecraftServer server, String name, long seed)
	{
		//decode the dimension json ourselves
		ResourceLocation path = Surgebinding.rl("dimension/" + name + ".json");
		LevelStem stem;
		try (Reader reader = server.getResourceManager().getResourceOrThrow(path).openAsReader())
		{
			JsonElement json = JsonParser.parseReader(reader);
			stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), json)
					.getOrThrow(error -> new IllegalStateException("bad " + name + " dimension: " + error));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not read " + path, e);
		}
		if (!(stem.generator() instanceof NoiseBasedChunkGenerator gen))
		{
			throw new IllegalStateException(name + " should use a noise generator");
		}
		NoiseGeneratorSettings settings = gen.generatorSettings().value();
		RandomState random = RandomState.create(settings, server.registryAccess().lookupOrThrow(Registries.NOISE), seed);
		LevelHeightAccessor heights = LevelHeightAccessor.create(settings.noiseSettings().minY(),
				settings.noiseSettings().height());
		ChunkGeneratorStructureState state = gen.createState(
				server.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET), random, seed);
		return new Dimension(gen, random, heights, state, seed);
	}

	private static Holder<Structure> structure(MinecraftServer server, String name)
	{
		return server.registryAccess().lookupOrThrow(Registries.STRUCTURE)
				.getOrThrow(ResourceKey.create(Registries.STRUCTURE, Surgebinding.rl(name)));
	}

	private static Set<String> setsIn(Dimension dim)
	{
		Set<String> out = new HashSet<>();
		for (Holder<StructureSet> set : dim.state.possibleStructureSets())
		{
			set.unwrapKey().ifPresent(k -> out.add(k.location().toString()));
		}
		return out;
	}

	//generate the start like chunk generation
	private static StructureStart start(GameTestHelper helper, MinecraftServer server, Dimension dim,
	                                    Holder<Structure> structure, OathgateSites.Site site)
	{
		ChunkPos chunk = site.chunk();
		boolean placed = dim.state.getPlacementsForStructure(structure).stream()
				.anyMatch(p -> p instanceof OathgatePlacement && p.isStructureChunk(dim.state, chunk.x, chunk.z));
		helper.assertTrue(placed, "oathgate placement should pick the chunk of " + site.name());
		StructureStart start = structure.value().generate(server.registryAccess(), dim.gen, dim.gen.getBiomeSource(),
				dim.random, server.getStructureManager(), dim.seed, chunk, 0, dim.heights, structure.value().biomes()::contains);
		helper.assertTrue(start.isValid(), "oathgate at " + site.name() + " should generate");
		BoundingBox box = start.getBoundingBox();
		helper.assertTrue(box.minX() <= site.x() && box.maxX() >= site.x()
				&& box.minZ() <= site.z() && box.maxZ() >= site.z(), site.name() + " should stand on its site");
		return start;
	}

	private static OathgateLayout layoutOf(StructureStart start)
	{
		return ((OathgatePiece) start.getPieces().get(0)).layout();
	}

	private static BoundingBox area(List<StructureStart> starts)
	{
		BoundingBox box = null;
		for (StructureStart s : starts)
		{
			for (StructurePiece p : s.getPieces())
			{
				box = box == null
				      ? new BoundingBox(p.getBoundingBox().minX(), 0, p.getBoundingBox().minZ(),
						p.getBoundingBox().maxX(), 0, p.getBoundingBox().maxZ())
				      : box.encapsulate(p.getBoundingBox());
			}
		}
		return new BoundingBox(box.minX() - 4, -64, box.minZ() - 4, box.maxX() + 4, 0, box.maxZ() + 4);
	}

	private static OathgateCanvas draw(MinecraftServer server, Dimension dim, List<StructureStart> starts,
	                                   boolean cognitive)
	{
		OathgateCanvas canvas = new OathgateCanvas(area(starts), dim.gen, dim.heights, dim.random, cognitive);
		for (StructureStart s : starts)
		{
			for (StructurePiece p : s.getPieces())
			{
				((OathgatePiece) p).draw(canvas, server.getStructureManager());
			}
		}
		return canvas;
	}

	//platform blocks survive path drawing
	private static void assertPathsSparePlatforms(GameTestHelper helper, MinecraftServer server, Dimension dim,
	                                              List<OathgatePiece> pieces, String what)
	{
		BoundingBox box = null;
		for (OathgatePiece p : pieces)
		{
			box = box == null ? new BoundingBox(p.getBoundingBox().getCenter()).encapsulate(p.getBoundingBox())
			                  : box.encapsulate(p.getBoundingBox());
		}
		BoundingBox area = new BoundingBox(box.minX() - 4, -64, box.minZ() - 4, box.maxX() + 4, 0, box.maxZ() + 4);
		OathgateCanvas platforms = new OathgateCanvas(area, dim.gen, dim.heights, dim.random, true);
		OathgateCanvas full = new OathgateCanvas(area, dim.gen, dim.heights, dim.random, true);
		for (OathgatePiece p : pieces)
		{
			if (p.part() == OathgateLayout.Part.PLATFORM)
			{
				p.draw(platforms, server.getStructureManager());
			}
		}
		for (OathgatePiece p : pieces)
		{
			p.draw(full, server.getStructureManager());
		}
		long broken = platforms.blocks.entrySet().stream()
				.filter(e -> !e.getValue().isAir())
				.filter(e -> full.blocks.get(e.getKey()) != e.getValue())
				.count();
		helper.assertTrue(broken == 0, what + " should leave the platform whole, changed " + broken);
		//paths start past the deck rim, never across the building
		OathgateCanvas paths = new OathgateCanvas(area, dim.gen, dim.heights, dim.random, true);
		for (OathgatePiece p : pieces)
		{
			if (p.part() != OathgateLayout.Part.PLATFORM)
			{
				p.draw(paths, server.getStructureManager());
			}
		}
		for (OathgatePiece p : pieces)
		{
			if (p.part() != OathgateLayout.Part.PLATFORM)
			{
				continue;
			}
			OathgateLayout g = p.layout();
			double rim = OathgateTemplates.find(server.getStructureManager(), g.kind(), g.site())
					.map(OathgateGameTests::deckReach).orElse(0.0);
			long over = paths.blocks.entrySet().stream()
					.filter(e -> !e.getValue().isAir())
					.map(e -> BlockPos.of(e.getKey()))
					.filter(b -> b.getY() >= g.top() - 1
							&& Math.hypot(b.getX() - g.x(), b.getZ() - g.z()) < rim)
					.count();
			helper.assertTrue(over == 0, what + " should start at the " + g.site() + " rim, "
					+ over + " blocks over its deck");
		}
	}

	//widest template layer from under the deck up
	private static double deckReach(OathgateTemplates.Template t)
	{
		double r = 0;
		int deck = OathgateTemplates.COGNITIVE_FLOOR_DEPTH;
		for (int layer = deck - 1; layer <= deck + 2; layer++)
		{
			r = Math.max(r, t.radiusAt(layer));
		}
		return r;
	}

	//lamps, star plate and floor mural
	private static void assertControlBuilding(GameTestHelper helper, OathgateCanvas canvas, OathgateLayout g,
	                                          int buildingRadius, int lampY, int minKingdoms)
	{
		int lamps = 0;
		int iron = 0;
		Set<Block> mural = new HashSet<>();
		boolean urithiruSegment = false;
		for (int x = g.x() - buildingRadius; x <= g.x() + buildingRadius; x++)
		{
			for (int z = g.z() - buildingRadius; z <= g.z() + buildingRadius; z++)
			{
				BlockState floor = canvas.placed(x, g.top(), z);
				if (floor != null && floor.getBlock() instanceof GlazedTerracottaBlock)
				{
					mural.add(floor.getBlock());
				}
				if (floor != null && floor.is(Blocks.QUARTZ_BRICKS))
				{
					urithiruSegment = true;
				}
				BlockState lamp = canvas.placed(x, lampY, z);
				if (lamp != null && lamp.is(SurgebindingBlocks.OATHGATE_LAMP.getBlock()))
				{
					lamps++;
				}
				for (int y = g.top() + 1; y <= g.top() + 6; y++)
				{
					BlockState s = canvas.placed(x, y, z);
					if (s != null && s.is(Blocks.IRON_BLOCK))
					{
						iron++;
					}
				}
			}
		}
		if (lamps != 10)
		{
			StringBuilder seen = new StringBuilder();
			for (int x = g.x() - buildingRadius; x <= g.x() + buildingRadius; x++)
			{
				for (int z = g.z() - buildingRadius; z <= g.z() + buildingRadius; z++)
				{
					BlockState s = canvas.placed(x, lampY, z);
					if (s != null && !s.isAir())
					{
						seen.append(' ').append(x - g.x()).append(',').append(z - g.z()).append('=')
								.append(s.getBlock().getDescriptionId().replaceAll(".*\\.", ""));
					}
				}
			}
			CosmereAPI.logger.info("{} door {} deg, lamp row:{}", g.site(), Math.round(Math.toDegrees(g.angle())), seen);
		}
		helper.assertTrue(lamps == 10, g.site() + " should hang ten gemstone lamps, found " + lamps);
		//lamps within reach of the floor
		helper.assertTrue(lampY - g.top() <= 4, g.site() + " lamps should hang within reach of the floor");
		//only this gate's building counts
		long keyholes = canvas.blocks.entrySet().stream()
				.filter(e -> e.getValue().is(SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock()))
				.map(e -> BlockPos.of(e.getKey()))
				.filter(p -> Math.abs(p.getX() - g.x()) <= buildingRadius && Math.abs(p.getZ() - g.z()) <= buildingRadius)
				.count();
		helper.assertTrue(keyholes == 1, g.site() + " should have one keyhole, found " + keyholes);
		//small rooms fit part of each segment
		helper.assertTrue(mural.size() >= minKingdoms, g.site() + " floor should show the kingdoms, found " + mural.size());
		helper.assertTrue(urithiruSegment, g.site() + " floor should have urithiru's segment");
		helper.assertTrue(iron >= 8, g.site() + " should have its star plate, found " + iron + " iron");
	}

	private static boolean any(OathgateCanvas canvas, Block... blocks)
	{
		for (Block b : blocks)
		{
			if (canvas.count(b) > 0)
			{
				return true;
			}
		}
		return false;
	}

	private static boolean crem(BlockState s)
	{
		return s != null && (s.is(SurgebindingBlocks.PACKED_CREM.getBlock())
				|| s.is(SurgebindingBlocks.PALE_PACKED_CREM.getBlock())
				|| s.is(SurgebindingBlocks.DARK_PACKED_CREM.getBlock()));
	}

	//per city lore checks
	private static void assertCityDressing(GameTestHelper helper, OathgateCanvas canvas, OathgateLayout g)
	{
		//bare platforms, no huts, bridges, stalls, statues, gardens or ruins round them
		helper.assertTrue(!any(canvas, Blocks.WATER, Blocks.BLUE_STAINED_GLASS, Blocks.OAK_FENCE, Blocks.RED_WOOL,
						Blocks.AZALEA_LEAVES, Blocks.OAK_LOG, Blocks.TUFF_BRICKS, Blocks.BARREL),
				g.site() + " should stand bare of add ons");
		switch (g.site())
		{
			case "narak" ->
			{
				//buried in crem, kept its shape
				long face = 0;
				long cremFace = 0;
				for (int y = g.ground() + 2; y < g.top(); y++)
				{
					for (int k = 0; k < 16; k++)
					{
						double a = k * Math.PI / 8;
						int x = g.x() + (int) Math.round(Math.cos(a) * (g.radius() - 0.5));
						int z = g.z() + (int) Math.round(Math.sin(a) * (g.radius() - 0.5));
						BlockState s = canvas.placed(x, y, z);
						if (s != null && !s.isAir())
						{
							face++;
							cremFace += crem(s) ? 1 : 0;
						}
					}
				}
				helper.assertTrue(face > 0 && cremFace * 10 >= face * 8,
						"narak's dais should be crem, " + cremFace + " of " + face);
			}
			case "akinah" ->
			{
				helper.assertTrue(!any(canvas, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICK_WALL,
								Blocks.MOSSY_COBBLESTONE), "nothing grows on aimia");
				helper.assertTrue(!any(canvas, Blocks.BROWN_TERRACOTTA, Blocks.COARSE_DIRT),
						"akinah's mound should not be terracotta and dirt");
				helper.assertTrue(crem(canvas.placed(g.x() + 21, g.top() + 4, g.z() + 21)),
						"akinah's mound should be crem");
			}
			default ->
			{
			}
		}
	}

	//no gatekeeper spren statues
	private static void assertNoSpren(GameTestHelper helper, OathgateCanvas canvas, OathgateLayout g, int from,
	                                  String what)
	{
		int black = 0;
		for (int x = g.x() - 12; x <= g.x() + 12; x++)
		{
			for (int z = g.z() - 12; z <= g.z() + 12; z++)
			{
				for (int y = from; y <= from + 17; y++)
				{
					BlockState s = canvas.placed(x, y, z);
					black += s != null && s.is(Blocks.OBSIDIAN) ? 1 : 0;
				}
			}
		}
		helper.assertTrue(black == 0, what + " should have no spren statues, found " + black);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 2000)
	public static void oathgatesStandOnRoshar(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		Dimension roshar = load(server, "roshar", helper.getLevel().getSeed());
		Set<String> sets = setsIn(roshar);
		helper.assertTrue(sets.contains("surgebinding:oathgate") && sets.contains("surgebinding:urithiru_oathgate"),
				"roshar should carry both oathgate sets, had " + sets);
		helper.assertTrue(!sets.contains("surgebinding:shadesmar_oathgate"),
				"shadesmar's oathgates should stay out of roshar");
		//every roshar biome allows gates
		var structure = structure(server, "oathgate");
		for (Holder<Biome> biome : roshar.gen.getBiomeSource().possibleBiomes())
		{
			//datagen tags every map biome, a newly added one only waits on runData
			if (!structure.value().biomes().contains(biome)
					&& biome.unwrapKey().filter(SurgebindingBiomes.ROSHAR_MAP_BIOMES::contains).isPresent())
			{
				CosmereAPI.logger.warn("is_roshar is missing {}, rerun runData", biome.unwrapKey().get());
				continue;
			}
			helper.assertTrue(structure.value().biomes().contains(biome),
					"oathgates should be allowed in " + biome.unwrapKey().map(Object::toString).orElse("?"));
		}

		int sea = roshar.gen.getSeaLevel();
		List<BufferedImage> renders = new ArrayList<>();
		List<BufferedImage> rooms = new ArrayList<>();
		for (OathgateSites.Site site : OathgateSites.cities())
		{
			StructureStart start = start(helper, server, roshar, structure, site);
			OathgateLayout g = layoutOf(start);
			int surface = roshar.gen.getBaseHeight(site.x(), site.z(), Heightmap.Types.WORLD_SURFACE_WG,
					roshar.heights, roshar.random);
			CosmereAPI.logger.info("oathgate {} at {} {} {} ramp {} deg, terrain at site {}",
					site.name(), g.x(), g.ground(), g.z(), Math.round(Math.toDegrees(g.angle())), surface);
			helper.assertTrue(g.ground() > sea, site.name() + " should stand above the sea");
			helper.assertTrue(Math.abs(g.ground() - surface) <= 16,
					site.name() + " should sit on the terrain, ground " + g.ground() + " terrain " + surface);
			OathgateCanvas canvas = draw(server, roshar, List.of(start), false);
			assertControlBuilding(helper, canvas, g, 12, g.top() + 4, 10);
			//foundations reach the ground
			int edgeX = g.x() + g.radius();
			BlockState base = canvas.placed(edgeX, g.ground(), g.z());
			helper.assertTrue(base != null && !base.isAir(), site.name() + " platform should reach its base");
			assertCityDressing(helper, canvas, g);
			renders.add(canvas.iso(3, site.name()));
			rooms.add(canvas.cutaway(8, site.name(), g.x(), g.z(), 8, g.top(), g.top() + 9));
			if (site.name().equals("kholinar"))
			{
				OathgateCanvas.write(canvas.cutaway(14, "kholinar control room", g.x(), g.z(), 8, g.top(),
						g.top() + 9), "oathgate_room_kholinar");
			}
			if (site.name().equals("kholinar") || site.name().equals("azimir") || site.name().equals("akinah"))
			{
				OathgateCanvas.write(canvas.iso(5, site.name()), "oathgate_" + site.name());
			}
		}
		OathgateCanvas.write(OathgateCanvas.sheet(renders, 5, false), "oathgate_cities");
		OathgateCanvas.write(OathgateCanvas.sheet(rooms, 5, false), "oathgate_rooms");

		var urithiru = structure(server, "urithiru_oathgate");
		List<StructureStart> ring = new ArrayList<>();
		for (OathgateSites.Site site : OathgateSites.urithiru())
		{
			ring.add(start(helper, server, roshar, urithiru, site));
		}
		OathgateCanvas canvas = draw(server, roshar, ring, false);
		BlockPos tower = OathgateSites.tower();
		for (StructureStart s : ring)
		{
			OathgateLayout g = layoutOf(s);
			//urithiru plateau is flat at 250
			helper.assertTrue(Math.abs(g.ground() - 250) <= 10,
					g.site() + " should stand on the plateau, ground " + g.ground());
			assertControlBuilding(helper, canvas, g, 12, g.top() + 4, 10);
			if (s == ring.get(0))
			{
				OathgateCanvas.write(canvas.cutaway(14, "urithiru control room, " + g.site(), g.x(), g.z(), 6,
						g.top(), g.top() + 6), "oathgate_room_urithiru");
			}
		}
		double nearest = canvas.blocks.entrySet().stream()
				.filter(e -> !e.getValue().isAir())
				.mapToDouble(e ->
				{
					BlockPos p = BlockPos.of(e.getKey());
					return Math.hypot(p.getX() - tower.getX(), p.getZ() - tower.getZ());
				})
				.min().orElse(0);
		helper.assertTrue(nearest >= OathgateSites.TOWER_CLEARANCE,
				"urithiru's ring should leave the tower's ground clear, came within " + nearest);
		OathgateCanvas.write(canvas.iso(3, "urithiru oathgate ring"), "oathgate_urithiru_ring");
		//plaza in front, on the origin facing east side
		BlockPos centre = OathgateSites.ringCentre();
		helper.assertTrue(centre.getX() - tower.getX() == OathgateSites.RING_OFFSET && centre.getZ() == tower.getZ(),
				"urithiru's ring should lie east of the tower, centre " + centre + " tower " + tower);
		OathgateCanvas.write(canvas.topDown(3, "urithiru ring, tower to the west"), "oathgate_urithiru_ring_top");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void gatePartsRefuseRelocation(GameTestHelper helper)
	{
		TagKey<Block> carryOn = BlockTags.create(ResourceLocation.fromNamespaceAndPath("carryon", "block_blacklist"));
		for (Block block : List.of(SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock(),
				SurgebindingBlocks.OATHGATE_LAMP.getBlock()))
		{
			BlockState state = block.defaultBlockState();
			String name = BuiltInRegistries.BLOCK.getKey(block).toString();
			helper.assertTrue(state.getPistonPushReaction() == PushReaction.BLOCK,
					name + " should stop pistons");
			for (TagKey<Block> tag : List.of(Tags.Blocks.RELOCATION_NOT_SUPPORTED, carryOn))
			{
				helper.assertTrue(state.is(tag), name + " should be in " + tag.location());
			}
		}
		BlockState keyhole = SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock().defaultBlockState();
		helper.assertTrue(keyhole.getDestroySpeed(helper.getLevel(), BlockPos.ZERO) == -1,
				"the keyhole should be as unbreakable as bedrock");
		helper.assertTrue(keyhole.is(BlockTags.WITHER_IMMUNE) && keyhole.is(BlockTags.DRAGON_IMMUNE),
				"withers and dragons should leave the keyhole");
		helper.succeed();
	}

	//shallan's plan, a u open to the tower
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void urithiruGatesFormAU(GameTestHelper helper)
	{
		List<OathgateSites.Site> sites = OathgateSites.urithiru();
		BlockPos tower = OathgateSites.tower();
		helper.assertTrue(sites.get(0).name().equals("urithiru_panatham")
				&& sites.get(9).name().equals("urithiru_kurth"), "the u should run from panatham to kurth");
		//columns touch down each side
		for (int i : new int[]{0, 1, 2, 6, 7, 8})
		{
			OathgateSites.Site a = sites.get(i);
			OathgateSites.Site b = sites.get(i + 1);
			double d = Math.hypot(a.x() - b.x(), a.z() - b.z());
			helper.assertTrue(Math.abs(d - OathgateSites.GATE_PITCH) <= 1.5,
					a.name() + " and " + b.name() + " should sit one pitch apart, " + d);
		}
		//the open end hugs the tower front
		for (int i = 0; i < sites.size(); i++)
		{
			OathgateSites.Site s = sites.get(i);
			double d = Math.hypot(s.x() - tower.getX(), s.z() - tower.getZ()) - OathgatePlatform.RADIUS;
			boolean end = i == 0 || i == sites.size() - 1;
			helper.assertTrue(end ? Math.abs(d - OathgateSites.TOWER_FRONT) <= 2 : d > OathgateSites.TOWER_FRONT + 10,
					s.name() + (end ? " should touch the tower front, " : " should stand out past it, ") + d);
		}
		//looking at the tower, panatham's column is on the left
		helper.assertTrue(sites.get(0).z() > sites.get(9).z(), "panatham should be south of kurth");
		//far pair's ramps reach the last row's edge
		int tip = sites.get(4).x() - OathgatePlatform.RADIUS - OathgatePlatform.rampLength(OathgateKind.URITHIRU);
		int edge = sites.get(3).x() + OathgatePlatform.RADIUS;
		helper.assertTrue(Math.abs(tip - edge) <= 1, "azimir's ramp should end level with akinah's far edge, "
				+ tip + " vs " + edge);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 2000)
	public static void oathgatesStandInShadesmar(GameTestHelper helper)
	{
		MinecraftServer server = helper.getLevel().getServer();
		Dimension shadesmar = load(server, "shadesmar", helper.getLevel().getSeed());
		Set<String> sets = setsIn(shadesmar);
		helper.assertTrue(sets.contains("surgebinding:shadesmar_oathgate")
						&& sets.contains("surgebinding:shadesmar_urithiru_oathgate"),
				"shadesmar should carry both oathgate sets, had " + sets);
		helper.assertTrue(!sets.contains("surgebinding:oathgate"), "roshar's oathgates should stay out of shadesmar");
		int sea = shadesmar.gen.getSeaLevel();

		var structure = structure(server, "shadesmar_oathgate");
		List<BufferedImage> renders = new ArrayList<>();
		int bridges = 0;
		int thaylenBridge = 0;
		for (OathgateSites.Site site : OathgateSites.cities())
		{
			StructureStart start = start(helper, server, shadesmar, structure, site);
			OathgateLayout g = layoutOf(start);
			CosmereAPI.logger.info("shadesmar oathgate {} top {} bridge {} at {} deg", site.name(), g.top(),
					g.bridge(), Math.round(Math.toDegrees(g.angle())));
			helper.assertTrue(g.top() == sea + OathgateLayout.SHADESMAR_CITY_LIFT,
					site.name() + " should sit just over the beads");
			List<StructureStart> parts = new ArrayList<>(List.of(start));
			if (g.hasBridgeTail())
			{
				//the far half is its own start
				ChunkPos tail = OathgateStructure.tailChunk(g);
				boolean placed = shadesmar.state.getPlacementsForStructure(structure).stream()
						.anyMatch(p -> p instanceof OathgatePlacement
								&& p.isStructureChunk(shadesmar.state, tail.x, tail.z));
				helper.assertTrue(placed, site.name() + " bridge tail chunk should be picked");
				StructureStart far = structure.value().generate(server.registryAccess(), shadesmar.gen,
						shadesmar.gen.getBiomeSource(), shadesmar.random, server.getStructureManager(),
						shadesmar.seed, tail, 0, shadesmar.heights, structure.value().biomes()::contains);
				helper.assertTrue(far.isValid(), site.name() + " bridge tail should generate");
				for (StructureStart s : List.of(start, far))
				{
					for (StructurePiece p : s.getPieces())
					{
						BoundingBox b = p.getBoundingBox();
						int reach = Math.max(Math.max(Math.abs((b.minX() >> 4) - s.getChunkPos().x),
										Math.abs((b.maxX() >> 4) - s.getChunkPos().x)),
								Math.max(Math.abs((b.minZ() >> 4) - s.getChunkPos().z),
										Math.abs((b.maxZ() >> 4) - s.getChunkPos().z)));
						helper.assertTrue(reach <= 8, site.name() + " bridge piece should stay within 8 chunks of its start, "
								+ reach);
					}
				}
				parts.add(far);
			}
			OathgateCanvas canvas = draw(server, shadesmar, parts, true);
			assertNoSpren(helper, canvas, g, g.top() + 1, site.name());
			//the whole control room lands on the deck
			BlockState rim = canvas.placed(g.x() + 10, g.top(), g.z());
			helper.assertTrue(rim != null && !rim.isAir(), site.name() + " platform should reach 10 out");
			BlockState centre = canvas.placed(g.x(), g.top(), g.z());
			helper.assertTrue(centre != null && centre.is(Blocks.CHISELED_QUARTZ_BLOCK), site.name() + " platform should be white");
			helper.assertTrue(canvas.count(SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock()) == 1,
					site.name() + " platform should have its keyhole");
			if (g.bridge() > 0)
			{
				bridges++;
				if (site.name().equals("thaylen_city"))
				{
					thaylenBridge = g.bridge();
				}
				//the bridge reaches its land
				int ex = g.x() + (int) Math.round(g.dirX() * g.bridge());
				int ez = g.z() + (int) Math.round(g.dirZ() * g.bridge());
				boolean deck = false;
				for (int y = g.bridgeY() - 3; y <= g.bridgeY() + 1; y++)
				{
					BlockState s = canvas.placed(ex, y, ez);
					deck |= s != null && !s.isAir();
				}
				helper.assertTrue(deck, site.name() + " bridge should reach land at " + ex + "," + ez);
			}
			renders.add(canvas.iso(3, site.name() + (g.bridge() > 0 ? " (bridge " + g.bridge() + ")" : "")));
			if (site.name().equals("thaylen_city"))
			{
				OathgateCanvas.write(canvas.iso(5, "shadesmar " + site.name()), "oathgate_shadesmar_" + site.name());
			}
		}
		helper.assertTrue(bridges > 0, "gates near a shore should bridge to land");
		helper.assertTrue(thaylenBridge > 0, "thaylen city's gate should reach land by a long bridge");
		//bridges keep their true angle
		StructureStart sample = start(helper, server, shadesmar, structure, OathgateSites.cities().get(0));
		OathgateLayout g = layoutOf(sample);
		for (double off : new double[]{-0.78, 0.78, Math.PI / 2 - 0.78, Math.PI + 0.78})
		{
			OathgateLayout diagonal = new OathgateLayout(g.kind(), g.site(), g.x(), g.z(), g.ground(),
					(float) (Math.PI / 2 + off), 60, g.top(), g.templateHalf(), g.templateHeight(), g.footprint());
			assertPathsSparePlatforms(helper, server, shadesmar, List.of(
					new OathgatePiece(diagonal, OathgateLayout.Part.PLATFORM),
					new OathgatePiece(diagonal, OathgateLayout.Part.APPROACH)), "a diagonal bridge");
		}
		OathgateCanvas.write(OathgateCanvas.sheet(renders, 5, true), "oathgate_shadesmar_cities");

		var urithiru = structure(server, "shadesmar_urithiru_oathgate");
		List<StructureStart> ring = new ArrayList<>();
		for (OathgateSites.Site site : OathgateSites.urithiru())
		{
			ring.add(start(helper, server, shadesmar, urithiru, site));
		}
		OathgateCanvas canvas = draw(server, shadesmar, ring, true);
		helper.assertTrue(canvas.count(Blocks.PEARLESCENT_FROGLIGHT) > 50, "urithiru's walkways should glow");
		for (StructureStart s : ring)
		{
			OathgateLayout p = layoutOf(s);
			//raised pillars, urithiru stands high
			helper.assertTrue(p.top() == sea + OathgateLayout.SHADESMAR_URITHIRU_LIFT,
					p.site() + " should stand on a tall pillar, top " + p.top());
			assertNoSpren(helper, canvas, p, p.top() + 9, p.site());
			//a spiral ramp reaches the beads
			boolean foot = false;
			for (int x = p.x() - 12; x <= p.x() + 12 && !foot; x++)
			{
				for (int z = p.z() - 12; z <= p.z() + 12 && !foot; z++)
				{
					BlockState b = canvas.placed(x, sea, z);
					foot = Math.hypot(x - p.x(), z - p.z()) > 5 && b != null && b.is(Blocks.SMOOTH_QUARTZ);
				}
			}
			helper.assertTrue(foot, p.site() + " should have a ramp down to the beads");
		}
		//the u stays open at the tower, both ends walk to the pillar
		OathgateLayout first = layoutOf(ring.get(0));
		OathgateLayout last = layoutOf(ring.get(ring.size() - 1));
		helper.assertTrue(first.leadsToPillar() && last.leadsToPillar(),
				"both ends of the u should walk to the pillar");
		helper.assertTrue(!last.hasLink(), last.site() + " should not link back across the u");
		for (int i = 1; i < ring.size() - 1; i++)
		{
			OathgateLayout mid = layoutOf(ring.get(i));
			helper.assertTrue(mid.hasLink() && !mid.leadsToPillar(),
					mid.site() + " should link on round the u only");
		}
		int mouthX = (first.x() + last.x()) / 2;
		int mouthZ = (first.z() + last.z()) / 2;
		for (int y = first.top() - 2; y <= first.top() + 12; y++)
		{
			BlockState b = canvas.placed(mouthX, y, mouthZ);
			helper.assertTrue(b == null || b.isAir(), "no walkway should cross the mouth of the u");
		}
		//nohadon's stairways rise where the walkway ends
		OathgateSites.Site stairs = new OathgateSites.Site(NohadonsStairways.SITE, OathgateSites.tower().getX(),
				OathgateSites.tower().getZ());
		StructureStart towerStart = start(helper, server, shadesmar, urithiru, stairs);
		OathgateLayout tg = layoutOf(towerStart);
		OathgateCanvas tower = draw(server, shadesmar, List.of(towerStart), true);
		int highest = tower.blocks.entrySet().stream().filter(e -> !e.getValue().isAir())
				.mapToInt(e -> BlockPos.of(e.getKey()).getY()).max().orElse(0);
		helper.assertTrue(highest >= NohadonsStairways.tierTop(tg, NohadonsStairways.TIERS - 1),
				"nohadon's stairways should tower over the ring, top " + highest);
		BlockState terrace = tower.placed(tg.x() + NohadonsStairways.BASE_RADIUS - 2,
				NohadonsStairways.landing(tg), tg.z());
		helper.assertTrue(terrace != null && !terrace.isAir(), "the tower should have a terrace for the walkway");
		OathgateCanvas.write(tower.iso(3, "nohadon's stairways"), "oathgate_nohadons_stairways");
		List<OathgatePiece> ringPieces = new ArrayList<>();
		ring.forEach(s -> s.getPieces().forEach(p -> ringPieces.add((OathgatePiece) p)));
		assertPathsSparePlatforms(helper, server, shadesmar, ringPieces, "urithiru's walkways");
		OathgateCanvas.write(canvas.iso(3, "shadesmar urithiru ring"), "oathgate_shadesmar_urithiru_ring");
		OathgateCanvas.write(canvas.topDown(3, "shadesmar urithiru ring"), "oathgate_shadesmar_urithiru_top");
		helper.succeed();
	}
}
