package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.client.mists.MistVolumeFills;
import leaf.cosmere.allomancy.client.mists.RingVolume;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.mists.Openness;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

//cpu fills only
@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class MistVolumeGameTests
{
	private static final int PILLAR = 20;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void opennessFillMatchesPointQuery(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();

		//roofed room, doorway, outside ledge
		for (int x = 0; x < 7; x++)
		{
			for (int z = 0; z < 7; z++)
			{
				helper.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
				boolean rim = x == 0 || x == 6 || z == 0 || z == 6;
				boolean door = x == 3 && z == 0;
				if (rim && !door)
				{
					helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
				}
			}
		}
		helper.setBlock(new BlockPos(2, 3, -1), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 3, -1), Blocks.STONE);

		//box extends past the room
		BlockPos rel = new BlockPos(-3, 1, -3);
		int sx = 13;
		int sy = 6;
		int sz = 13;
		BlockPos min = helper.absolutePos(rel);
		byte[] out = new byte[sx * sy * sz];
		MistVolumeFills.fillOpenness(level, MistVolumeFills.skyHeight(level), min, sx, sy, sz, out);

		List<BlockPos> picks = new ArrayList<>();
		//partial values near the doorway
		picks.add(new BlockPos(3, 2, 0));
		picks.add(new BlockPos(3, 2, 1));
		picks.add(new BlockPos(3, 2, 2));
		picks.add(new BlockPos(3, 2, -1));
		Random random = new Random(7L);
		for (int i = 0; i < 50; i++)
		{
			picks.add(rel.offset(random.nextInt(sx), random.nextInt(sy), random.nextInt(sz)));
		}

		int partial = 0;
		for (BlockPos pick : picks)
		{
			BlockPos abs = helper.absolutePos(pick);
			float expected = Openness.at(level, abs);
			int i = Openness.index(
					abs.getX() - min.getX(), abs.getY() - min.getY(), abs.getZ() - min.getZ(), sx, sy);
			float got = MistVolumeFills.opennessValue(out[i]);
			helper.assertTrue(Math.abs(got - expected) <= 1F / 255F,
					"at " + pick + " fill gave " + got + " but point query gave " + expected);
			if (expected > 0F && expected < 1F)
			{
				partial++;
			}
		}
		helper.assertTrue(partial > 0, "no partial openness among the picks");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void regionalGroundIsSmooth(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		int margin = MistVolumeFills.REGION_MARGIN;
		int inner = 33;
		int raw = inner + margin * 2;
		BlockPos centre = helper.absolutePos(new BlockPos(3, 0, 3));
		int minX = centre.getX() - inner / 2 - margin;
		int minZ = centre.getZ() - inner / 2 - margin;
		int fallback = level.getMinBuildHeight();

		int[] skyBefore = new int[raw * raw];
		float[] before = new float[inner * inner];
		MistVolumeFills.fillOpenSky(level, minX, minZ, raw, raw, skyBefore);
		MistVolumeFills.fillRegionalGround(skyBefore, raw, raw, fallback, before);

		try
		{
			pillar(helper, true);
			int[] skyAfter = new int[raw * raw];
			float[] after = new float[inner * inner];
			MistVolumeFills.fillOpenSky(level, minX, minZ, raw, raw, skyAfter);
			MistVolumeFills.fillRegionalGround(skyAfter, raw, raw, fallback, after);

			int pillarIndex = (inner / 2 + margin) * raw + inner / 2 + margin;
			//check the absolute pillar top
			int top = helper.absolutePos(new BlockPos(3, 2 + PILLAR, 3)).getY();
			int scanned = skyAfter[pillarIndex];
			int server = Openness.skyHeightAt(level, centre.getX(), centre.getZ());
			helper.assertTrue(scanned == top && scanned == server,
					"open-sky map read " + scanned + " over the pillar, top " + top + " heightmap " + server);

			float rise = 0F;
			for (int i = 0; i < after.length; i++)
			{
				rise = Math.max(rise, after[i] - before[i]);
			}
			helper.assertTrue(rise > 0F && rise < 3F, "regional ground rose " + rise);
		}
		finally
		{
			pillar(helper, false);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void blockLightFillReadsTorch(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 2, 3), Blocks.TORCH);

		BlockPos torch = helper.absolutePos(new BlockPos(3, 2, 3));
		BlockPos min = torch.offset(-4, -1, -4);
		RingVolume ring = new RingVolume(16, 4, 16);

		//wait for the light engine
		helper.succeedWhen(() ->
		{
			ring.forget();
			ring.moveTo(min.getX(), min.getY(), min.getZ(), (x0, y0, z0, x1, y1, z1) ->
					MistVolumeFills.fillBlockLight(level.getLightEngine(), ring, x0, y0, z0, x1, y1, z1));
			int at = MistVolumeFills.lightLevel(ring.get(torch.getX(), torch.getY(), torch.getZ()));
			int away = MistVolumeFills.lightLevel(ring.get(torch.getX() + 3, torch.getY(), torch.getZ()));
			helper.assertTrue(at == 14, "torch cell read " + at);
			helper.assertTrue(away > 0 && away < at, "three cells away read " + away);
		});
	}

	//stone column from the floor up
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void farColumnMatchesHeightmap(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		for (int y = 1; y < 6; y++)
		{
			helper.setBlock(new BlockPos(2, y, 2), Blocks.STONE);
		}
		//canopy over the column is skipped
		for (int y = 8; y < 10; y++)
		{
			helper.setBlock(new BlockPos(2, y, 2), Blocks.OAK_LEAVES);
		}
		BlockPos top = helper.absolutePos(new BlockPos(2, 0, 2));
		int expected = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, top.getX(), top.getZ());
		int got = MistVolumeFills.farColumn(level, top.getX(), top.getZ());
		helper.assertTrue(got == expected, "far column gave " + got + " but heightmap gave " + expected);
		int near = Openness.scanSkyHeightAt(level, top.getX(), top.getZ());
		helper.assertTrue(got == near, "far column gave " + got + " but near scan gave " + near);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void farGroundFillsUnloadedCells(GameTestHelper helper)
	{
		int size = 8;
		int[] raw = new int[size * size];
		Arrays.fill(raw, 64);
		raw[3 * size + 3] = Openness.UNLOADED;
		raw[5 * size + 5] = 80;
		float[] out = new float[size * size * 3];
		MistVolumeFills.fillFarGround(raw, size, 1, -1F, out, new float[size * size], new int[size * size]);

		int hole = 3 * size + 3;
		helper.assertTrue(out[hole * 3] == 64F, "unloaded cell gave " + out[hole * 3]);
		helper.assertTrue(out[hole * 3 + 1] == 64F, "unloaded regional gave " + out[hole * 3 + 1]);
		helper.assertTrue(out[hole * 3 + 2] == 8F / 9F, "hole share gave " + out[hole * 3 + 2]);
		helper.assertTrue(out[2] == 1F, "corner share gave " + out[2]);
		int peak = 5 * size + 5;
		helper.assertTrue(out[peak * 3] == 80F, "peak height gave " + out[peak * 3]);
		float regional = out[peak * 3 + 1];
		helper.assertTrue(regional > 64F && regional < 80F, "peak regional gave " + regional);

		Arrays.fill(raw, Openness.UNLOADED);
		MistVolumeFills.fillFarGround(raw, size, 1, 70F, out, new float[size * size], new int[size * size]);
		helper.assertTrue(out[0] == 70F && out[1] == 70F && out[2] == 0F,
				"empty map gave " + out[0] + ", " + out[1] + ", " + out[2]);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void openSeedSplitsAtSkyLine(GameTestHelper helper)
	{
		int sx = 4;
		int sy = 8;
		int sz = 4;
		Openness.SkyHeight sky = (x, z) -> x == 1 ? Openness.UNLOADED : 3;
		byte[] out = new byte[sx * sy * sz];
		Arrays.fill(out, (byte) 7);
		MistVolumeFills.fillOpenSeed(sky, BlockPos.ZERO, sx, sy, sz, 0, 0, 0, sx, 6, sz, out);

		helper.assertTrue(out[Openness.index(0, 2, 0, sx, sy)] == 0, "below sky line not closed");
		helper.assertTrue(out[Openness.index(0, 3, 0, sx, sy)] == (byte) 255, "at sky line not open");
		helper.assertTrue(out[Openness.index(1, 5, 0, sx, sy)] == 0, "unloaded column not closed");
		helper.assertTrue(out[Openness.index(0, 6, 0, sx, sy)] == 7, "wrote past the range");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void farHolesFillBetweenLoadedLand(GameTestHelper helper)
	{
		int size = 10;
		int[] raw = new int[size * size];
		Arrays.fill(raw, Openness.UNLOADED);
		//loaded columns 0 and 4, open past 4 on the right
		for (int z = 0; z < size; z++)
		{
			raw[z * size] = 60;
			raw[z * size + 4] = 80;
		}
		float[] out = new float[size * size * 3];
		MistVolumeFills.fillFarGround(raw, size, 1, 70F, out, new float[size * size], new int[size * size]);
		MistVolumeFills.fillFarHoles(raw, size, 8, out);

		int mid = 5 * size + 2;
		helper.assertTrue(out[mid * 3] == 70F, "hole height gave " + out[mid * 3]);
		helper.assertTrue(out[mid * 3 + 2] == 1F, "hole share gave " + out[mid * 3 + 2]);
		int edge = 5 * size + 7;
		helper.assertTrue(out[edge * 3 + 2] == 0F, "open edge share gave " + out[edge * 3 + 2]);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void ringIndexWrapsNegative(GameTestHelper helper)
	{
		RingVolume ring = new RingVolume(16, 8, 16);
		ring.moveTo(-20, -5, -33, (x0, y0, z0, x1, y1, z1) -> {});
		helper.assertTrue(ring.index(-20, -5, -33) == ring.index(-4, 3, -17), "position and position plus size differ");
		boolean[] seen = new boolean[ring.data.length];
		for (int z = -33; z < -17; z++)
		{
			for (int y = -5; y < 3; y++)
			{
				for (int x = -20; x < -4; x++)
				{
					int i = ring.index(x, y, z);
					helper.assertTrue(!seen[i], "two blocks share slot " + i);
					seen[i] = true;
				}
			}
		}
		helper.assertTrue(ring.ringX() == 12 && ring.ringY() == 3 && ring.ringZ() == 15,
				"ring origin gave " + ring.ringX() + " " + ring.ringY() + " " + ring.ringZ());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void ringMovesMatchFreshFill(GameTestHelper helper)
	{
		RingVolume.Cell truth = (x, y, z) -> (byte) (x * 31 + y * 17 + z * 7);
		RingVolume ring = new RingVolume(32, 16, 32);
		RingVolume.Box fill = (x0, y0, z0, x1, y1, z1) -> ring.fill(x0, y0, z0, x1, y1, z1, truth);
		int[][] moves = {
				{-40, -8, -40}, {-24, -8, -40}, {-24, -8, -72}, {-24, 8, -72},
				{-40, -8, -72}, {-40, -8, -56}, {200, 40, -300}, {184, 40, -284}
		};
		for (int[] m : moves)
		{
			ring.moveTo(m[0], m[1], m[2], fill);
			for (int z = m[2]; z < m[2] + 32; z++)
			{
				for (int y = m[1]; y < m[1] + 16; y++)
				{
					for (int x = m[0]; x < m[0] + 32; x++)
					{
						if (ring.get(x, y, z) != truth.at(x, y, z))
						{
							helper.fail("stale block at " + x + " " + y + " " + z + " after move to " + m[0] + " " + m[1] + " " + m[2]);
							return;
						}
					}
				}
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void ringSlotBoxesCoverWrappedRegion(GameTestHelper helper)
	{
		RingVolume ring = new RingVolume(16, 8, 16);
		ring.moveTo(-6, 0, 10, (x0, y0, z0, x1, y1, z1) -> {});
		int[] count = new int[ring.data.length];
		//slab crossing the slot seam on x and z
		ring.slotBoxes(-6, 2, 10, 6, 8, 22, (x0, y0, z0, x1, y1, z1) ->
		{
			for (int z = z0; z < z1; z++)
			{
				for (int y = y0; y < y1; y++)
				{
					for (int x = x0; x < x1; x++)
					{
						count[Openness.index(x, y, z, 16, 8)]++;
					}
				}
			}
		});
		for (int z = 10; z < 22; z++)
		{
			for (int y = 0; y < 8; y++)
			{
				for (int x = -6; x < 6; x++)
				{
					int want = y >= 2 ? 1 : 0;
					int got = count[ring.index(x, y, z)];
					helper.assertTrue(got == want, "slot for " + x + " " + y + " " + z + " covered " + got + " times");
				}
			}
		}
		helper.succeed();
	}

	private static void pillar(GameTestHelper helper, boolean place)
	{
		for (int y = 2; y < 2 + PILLAR; y++)
		{
			helper.setBlock(new BlockPos(3, y, 3), place ? Blocks.STONE : Blocks.AIR);
		}
	}
}
