package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.mists.MistField;
import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.mists.Openness;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class MistFieldGameTests
{
	private static final long MIDNIGHT = 18000L;
	private static final int PILLAR = 84;

	@FunctionalInterface
	private interface MistyBody
	{
		void run(ServerLevel level, IScadrial scadrial);
	}

	//restore time, override and switch
	private static void misty(GameTestHelper helper, MistyBody body)
	{
		ServerLevel level = helper.getLevel();
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		helper.assertTrue(scadrial != null, "overworld has no scadrial state");

		long oldTime = level.getDayTime();
		MistOverride oldOverride = scadrial.override();
		boolean oldSwitch = AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.get();
		try
		{
			level.setDayTime(MIDNIGHT);
			scadrial.setOverride(MistOverride.ON);
			AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.set(true);
			body.run(level, scadrial);
		}
		finally
		{
			AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.set(oldSwitch);
			scadrial.setOverride(oldOverride);
			level.setDayTime(oldTime);
		}
		helper.succeed();
	}

	private static int ground(ServerLevel level, BlockPos abs)
	{
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, abs.getX(), abs.getZ());
	}

	//column to point above its ground
	private static Vec3 above(GameTestHelper helper, int x, int z, double lift)
	{
		BlockPos abs = helper.absolutePos(new BlockPos(x, 0, z));
		return new Vec3(abs.getX() + 0.5D, ground(helper.getLevel(), abs) + lift, abs.getZ() + 0.5D);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void roofIsClear(GameTestHelper helper)
	{
		misty(helper, (level, scadrial) ->
		{
			//roofed 7x7, centre 4 steps in
			for (int x = 0; x < 7; x++)
			{
				for (int z = 0; z < 7; z++)
				{
					helper.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
				}
			}
			BlockPos centre = helper.absolutePos(new BlockPos(3, 2, 3));
			float d = MistField.densityAt(level, Vec3.atCenterOf(centre));
			helper.assertTrue(d == 0F, "roofed centre gave " + d);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void doorwayIsPartial(GameTestHelper helper)
	{
		misty(helper, (level, scadrial) ->
		{
			//roofed room, gap at x 3 z 0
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
			Vec3 inside = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 2, 1)));
			Vec3 outside = above(helper, 3, -2, 0.5D);
			float in = MistField.densityAt(level, inside);
			float out = MistField.densityAt(level, outside);
			helper.assertTrue(in > 0F && in < out, "inside " + in + " vs outside " + out);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void openAirIsFull(GameTestHelper helper)
	{
		misty(helper, (level, scadrial) ->
		{
			float d = MistField.densityAt(level, above(helper, 3, 3, 1.6D));
			helper.assertTrue(d > 0.5F, "open air gave " + d);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void hilltopAboveTopIsThin(GameTestHelper helper)
	{
		misty(helper, (level, scadrial) ->
		{
			try
			{
				pillar(helper, true);
				float floor = MistField.densityAt(level, above(helper, 0, 0, 1.6D));
				float top = MistField.densityAt(level, above(helper, 3, 3, 0.1D));
				helper.assertTrue(floor > 0F, "floor gave " + floor);
				helper.assertTrue(top < 0.1F * floor, "pillar top " + top + " vs floor " + floor);
			}
			finally
			{
				pillar(helper, false);
			}
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void duskIsLowAtEyes(GameTestHelper helper)
	{
		misty(helper, (level, scadrial) ->
		{
			ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 3));
			float night = MistField.densityAtEyes(stand);
			level.setDayTime(12700L);
			float dusk = MistField.densityAtEyes(stand);
			stand.discard();
			helper.assertTrue(dusk < night, "dusk " + dusk + " vs night " + night);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void switchOffIgnoresHeight(GameTestHelper helper)
	{
		misty(helper, (level, scadrial) ->
		{
			try
			{
				pillar(helper, true);
				AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.set(false);
				float top = MistField.densityAt(level, above(helper, 3, 3, 0.1D));
				helper.assertTrue(top == scadrial.strengthNow(),
						"pillar top " + top + " vs strength " + scadrial.strengthNow());
			}
			finally
			{
				pillar(helper, false);
			}
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void unloadedIsZero(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		BlockPos far = new BlockPos(2_000_000, 64, 2_000_000);
		int cx = far.getX() >> 4;
		int cz = far.getZ() >> 4;
		helper.assertTrue(level.getChunkSource().getChunkNow(cx, cz) == null, "far chunk was already loaded");

		float open = Openness.at(level, far);
		helper.assertTrue(open == 0F, "unloaded gave " + open);
		helper.assertTrue(level.getChunkSource().getChunkNow(cx, cz) == null, "openness loaded the chunk");
		helper.succeed();
	}

	//stone column from the floor up
	private static void pillar(GameTestHelper helper, boolean place)
	{
		for (int y = 2; y < 2 + PILLAR; y++)
		{
			helper.setBlock(new BlockPos(3, y, 3), place ? Blocks.STONE : Blocks.AIR);
		}
	}
}
