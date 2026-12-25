package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormExposure;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.StormShelter;
import leaf.cosmere.surgebinding.common.highstorm.StormSites;
import leaf.cosmere.surgebinding.common.network.packets.SyncHighstormMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.ByteBuffer;

//only solid cover to the east keeps the storm off
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HighstormExposureGameTests
{
	//alone in its batch so no neighbouring test blocks the rays
	private static final String BATCH = "highstorm_exposure";
	private static final int R = 2;

	//the eye sits at x 3 z 3, one and a half blocks up
	private static Vec3 eye(GameTestHelper helper)
	{
		return helper.absoluteVec(new Vec3(3.5, 2.6, 3.5));
	}

	private static void box(GameTestHelper helper, BlockState walls, BlockState roof)
	{
		for (int x = 3 - R; x <= 3 + R; x++)
		{
			for (int z = 3 - R; z <= 3 + R; z++)
			{
				for (int y = 1; y <= 4; y++)
				{
					final boolean edge = x == 3 - R || x == 3 + R || z == 3 - R || z == 3 + R;
					if (y == 4)
					{
						helper.setBlock(new BlockPos(x, y, z), roof);
					}
					else if (edge)
					{
						helper.setBlock(new BlockPos(x, y, z), walls);
					}
				}
			}
		}
	}

	//oak door in the east wall
	private static void door(GameTestHelper helper, boolean open)
	{
		final BlockState door = Blocks.OAK_DOOR.defaultBlockState()
				.setValue(DoorBlock.FACING, Direction.WEST)
				.setValue(DoorBlock.OPEN, open);
		helper.setBlock(new BlockPos(3 + R, 1, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		helper.setBlock(new BlockPos(3 + R, 2, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	private static void clear(GameTestHelper helper)
	{
		for (int x = 0; x <= 24; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				for (int y = 1; y <= 8; y++)
				{
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
	}

	private static void check(GameTestHelper helper, String name, boolean expected)
	{
		final ServerLevel level = helper.getLevel();
		helper.assertValueEqual(HighstormExposure.isExposed(level, eye(helper)), expected, name + " exposed");
		clear(helper);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = BATCH)
	public static void onlySolidCoverToTheEastShelters(GameTestHelper helper)
	{
		final BlockState stone = Blocks.STONE.defaultBlockState();
		final BlockState slab = Blocks.STONE_SLAB.defaultBlockState();

		clear(helper);
		check(helper, "open ground", true);

		box(helper, stone, stone);
		check(helper, "stone house", false);

		box(helper, stone, stone);
		door(helper, false);
		check(helper, "closed east door", false);

		box(helper, stone, stone);
		door(helper, true);
		check(helper, "open east door", true);

		//standing in the doorway against the panel
		box(helper, stone, stone);
		door(helper, false);
		helper.assertFalse(HighstormExposure.isExposed(helper.getLevel(),
				helper.absoluteVec(new Vec3(3 + R + 0.3, 2.6, 3.5))), "in the doorway exposed");
		clear(helper);

		box(helper, Blocks.IRON_BARS.defaultBlockState(), Blocks.IRON_BARS.defaultBlockState());
		check(helper, "iron bar cage", true);

		box(helper, Blocks.OAK_FENCE.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState());
		check(helper, "fence cage", true);

		final BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		box(helper, leaves, leaves);
		check(helper, "leaf canopy", true);

		//slab roof on corner posts
		box(helper, Blocks.AIR.defaultBlockState(), slab);
		for (int y = 1; y <= 3; y++)
		{
			helper.setBlock(new BlockPos(3 - R, y, 3 - R), stone);
			helper.setBlock(new BlockPos(3 + R, y, 3 - R), stone);
			helper.setBlock(new BlockPos(3 - R, y, 3 + R), stone);
			helper.setBlock(new BlockPos(3 + R, y, 3 + R), stone);
		}
		check(helper, "roof alone", true);

		//three high wall two blocks east
		for (int z = 0; z <= 6; z++)
		{
			for (int y = 1; y <= 3; y++)
			{
				helper.setBlock(new BlockPos(5, y, z), stone);
			}
		}
		check(helper, "east wall", false);

		//same wall to the west does nothing
		for (int z = 0; z <= 6; z++)
		{
			for (int y = 1; y <= 3; y++)
			{
				helper.setBlock(new BlockPos(1, y, z), stone);
			}
		}
		check(helper, "west wall", true);

		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void syncCarriesNoWorldSeed(GameTestHelper helper)
	{
		//gametest world seed is 0
		final long worldSeed = 0x1234_5678_9ABC_DEF1L;
		final long scheduleSeed = HighstormSchedule.scheduleSeed(worldSeed);
		helper.assertFalse(scheduleSeed == worldSeed, "schedule seed is the world seed");

		final ByteBuf buf = Unpooled.buffer();
		SyncHighstormMessage.STREAM_CODEC.encode(buf, new SyncHighstormMessage(scheduleSeed, HighstormSettings.DEFAULT, 2.5));
		final byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		final byte[] seedBytes = ByteBuffer.allocate(8).putLong(worldSeed).array();
		helper.assertFalse(contains(bytes, seedBytes), "world seed bytes in the sync packet");
		helper.succeed();
	}

	private static boolean contains(byte[] haystack, byte[] needle)
	{
		outer:
		for (int i = 0; i + needle.length <= haystack.length; i++)
		{
			for (int j = 0; j < needle.length; j++)
			{
				if (haystack[i + j] != needle[j])
				{
					continue outer;
				}
			}
			return true;
		}
		return false;
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stormHasACalmTop(GameTestHelper helper)
	{
		//test level stands in for roshar
		final IRoshar storm = new RosharCapability(helper.getLevel());
		final int top = storm.schedule().settings().topY();

		helper.assertFalse(storm.stormAt(new BlockPos(0, top + 50, 0)).inStorm(), "storm above the top");
		helper.assertTrue(storm.inCalmTop(new BlockPos(0, top - 10, 0)), "calm band below the top");
		helper.assertValueEqual(storm.intensity(new BlockPos(0, top - 10, 0)), 0.0, "intensity in the calm band");
		helper.assertFalse(storm.inCalmTop(new BlockPos(0, 100, 0)), "calm band near the ground");
		helper.succeed();
	}

	//urithiru's plateau stands above the storms, gems lowered over the rim still fill
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void urithiruStandsAboveTheStorm(GameTestHelper helper)
	{
		final IRoshar storm = new RosharCapability(helper.getLevel());
		final BlockPos site = StormSites.urithiru();
		helper.assertTrue(site != null, "urithiru site missing");
		final int top = storm.schedule().settings().topY();
		helper.assertTrue(top > 300, "test needs the default storm top, got " + top);
		final double now = storm.rosharDay();
		storm.shiftStorm(storm.schedule().nextArrival(now + 1, site.getX()).orElseThrow() - now + 0.0001);

		helper.assertTrue(storm.stormAt(site.atY(120)).inStorm(), "no storm below the plateau");
		helper.assertFalse(storm.stormAt(site.atY(255)).inStorm(), "storm on the plateau");
		helper.assertTrue(storm.inCalmTop(site.atY(225)), "no calm band under the rim");
		//elsewhere the top stays put
		final BlockPos far = new BlockPos(site.getX(), 255, site.getZ() + 3000);
		helper.assertTrue(storm.stormAt(far).inStorm(), "plateau top leaks to open country");
		helper.assertValueEqual(StormShelter.topAt(far.getX(), far.getZ(), top), top, "open country top");
		//no step anywhere between the plateau and open country
		int last = StormShelter.topAt(site.getX(), site.getZ(), top);
		for (int d = 1; d <= 1000; d++)
		{
			final int next = StormShelter.topAt(site.getX() + d, site.getZ(), top);
			helper.assertTrue(next >= last && next - last <= 2,
					"storm top jumps from " + last + " to " + next + " at " + d + " blocks out");
			last = next;
		}
		helper.succeed();
	}
}
