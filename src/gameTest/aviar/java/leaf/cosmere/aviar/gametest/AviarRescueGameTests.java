package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarRescue;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

//a knocked out aviar is pulled out of anything that could hurt it
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarRescueGameTests
{
	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void downedInLavaIsMoved(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		//walled in so the lava can't flow into the spot the bird is moved to
		for (int x = -1; x <= 1; x++)
		{
			for (int z = -1; z <= 1; z++)
			{
				final boolean centre = x == 0 && z == 0;
				helper.setBlock(POS.offset(x, 0, z), centre ? Blocks.LAVA : Blocks.STONE);
				helper.setBlock(POS.offset(x, 1, z), centre ? Blocks.LAVA : Blocks.STONE);
			}
		}
		bird.knockOut();

		helper.runAfterDelay(30, () ->
		{
			final boolean inLava = bird.isInLava();
			final boolean burning = bird.isOnFire();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertFalse(inLava, "bird still in lava");
			helper.assertFalse(burning, "bird still on fire");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void downedInWallIsMoved(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		helper.setBlock(POS, Blocks.STONE);
		helper.setBlock(POS.above(), Blocks.STONE);
		bird.knockOut();

		helper.runAfterDelay(30, () ->
		{
			final boolean inWall = bird.isInWall();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertFalse(inWall, "bird still inside a wall");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void belowWorldGoesToOwner(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();
		final var here = bird.position();
		bird.teleportTo(here.x, helper.getLevel().getMinBuildHeight() - 10, here.z);

		helper.runAfterDelay(30, () ->
		{
			final double distance = bird.distanceTo(owner);
			final boolean alive = bird.isAlive();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(alive, "bird was lost in the void");
			helper.assertTrue(distance <= 3, "bird was " + distance + " blocks from the owner");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 120)
	public static void healthyTamedInVoidIsRescued(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		final var here = bird.position();
		bird.teleportTo(here.x, helper.getLevel().getMinBuildHeight() - 10, here.z);

		helper.runAfterDelay(60, () ->
		{
			final boolean alive = bird.isAlive();
			final boolean knockedOut = bird.isKnockedOut();
			final boolean aboveVoid = bird.getY() > helper.getLevel().getMinBuildHeight();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(alive, "bird died in the void");
			helper.assertTrue(knockedOut, "bird was not knocked out");
			helper.assertTrue(aboveVoid, "bird is still below the world");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void findSafeSpotSkipsFluid(GameTestHelper helper)
	{
		for (int x = -1; x <= 1; x++)
		{
			for (int z = -1; z <= 1; z++)
			{
				helper.setBlock(POS.offset(x, 0, z), Blocks.WATER);
			}
		}

		final BlockPos origin = helper.absolutePos(POS);
		final Optional<BlockPos> spot = AviarRescue.findSafeSpot(helper.getLevel(), origin, 8);

		helper.assertTrue(spot.isPresent(), "no safe spot found");
		final BlockPos found = spot.get();
		final boolean onStone = helper.getLevel().getBlockState(found.below()).is(Blocks.STONE);
		final boolean dry = helper.getLevel().getFluidState(found).isEmpty();
		helper.assertTrue(onStone, "spot is not on stone: " + found);
		helper.assertTrue(dry, "spot is in a fluid: " + found);
		helper.succeed();
	}
}
