/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.blocks.entities.AviarPerchBlockEntity;
import leaf.cosmere.aviar.common.config.AviarConfigs;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.registries.AviarBlocks;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

//a knocked out aviar whose owner is gone goes back to its perch
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarHomeGameTests
{
	private static final BlockPos PERCH = new BlockPos(3, 2, 3);
	private static final BlockPos SPAWN = new BlockPos(1, 2, 1);
	private static final String TELEPORT_OFF = "aviar_teleport_off";

	private static AviarPerchBlockEntity placePerch(GameTestHelper helper)
	{
		helper.setBlock(PERCH, AviarBlocks.PERCHES.get(WoodType.OAK).getBlock());
		return (AviarPerchBlockEntity) helper.getBlockEntity(PERCH);
	}

	private static CompoundTag birdTag(GameTestHelper helper, Player owner)
	{
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, SPAWN);
		final CompoundTag tag = new CompoundTag();
		bird.save(tag);
		bird.discard();
		return tag;
	}

	//going through the perch is what sets the home, then the bird is let out again
	private static AviarBird downedBirdWithHome(
			GameTestHelper helper, Player owner, AviarPerchBlockEntity perch)
	{
		perch.tryStoreBird(birdTag(helper, owner));
		final CompoundTag tag = perch.takeBird();
		final AviarBird bird = (AviarBird) EntityType.create(tag, helper.getLevel()).orElseThrow();
		final Vec3 spot = helper.absoluteVec(SPAWN.getCenter());
		bird.moveTo(spot.x, helper.absolutePos(SPAWN).getY(), spot.z);
		bird.removeFreeWill();
		helper.getLevel().addFreshEntity(bird);
		bird.knockOut();
		return bird;
	}

	private static void moveOwner(GameTestHelper helper, ServerPlayer owner, int xOffset)
	{
		owner.moveTo(helper.absoluteVec(PERCH.offset(xOffset, 0, 0).getCenter()));
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void farOwnerSendsHome(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		moveOwner(helper, owner, 40);

		helper.runAfterDelay(30, () ->
		{
			final boolean gone = bird.isRemoved();
			final boolean perched = perch.hasBird();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(gone, "bird still in the level");
			helper.assertTrue(perched, "perch did not take the bird");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void nearOwnerStays(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		moveOwner(helper, owner, 5);

		helper.runAfterDelay(60, () ->
		{
			final boolean stays = !bird.isRemoved();
			final boolean empty = !perch.hasBird();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(stays, "bird was sent home with its owner near");
			helper.assertTrue(empty, "perch took a bird with its owner near");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void occupiedHomeStays(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		final CompoundTag other = birdTag(helper, owner);
		other.putUUID("UUID", UUID.randomUUID());
		perch.tryStoreBird(other);
		moveOwner(helper, owner, 40);

		helper.runAfterDelay(30, () ->
		{
			final boolean stays = !bird.isRemoved();
			final boolean kept = perch.getBird().getUUID("UUID").equals(other.getUUID("UUID"));
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(stays, "bird left for an occupied perch");
			helper.assertTrue(kept, "perch lost the bird it held");
			helper.succeed();
		});
	}

	//the config is global, so this runs alone in its own batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = TELEPORT_OFF)
	public static void teleportOffStays(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		moveOwner(helper, owner, 40);
		AviarConfigs.SERVER.PERCH_TELEPORT_HOME.set(false);

		helper.runAfterDelay(30, () ->
		{
			final boolean stays;
			try
			{
				stays = !bird.isRemoved();
				AviarTestUtil.removeOwner(helper, owner);
			}
			finally
			{
				AviarConfigs.SERVER.PERCH_TELEPORT_HOME.set(true);
			}
			helper.assertTrue(stays, "bird went home with teleporting off");
			helper.succeed();
		});
	}

	//a timed out test never reaches its own reset
	@AfterBatch(batch = TELEPORT_OFF)
	public static void restoreTeleport(ServerLevel level)
	{
		AviarConfigs.SERVER.PERCH_TELEPORT_HOME.set(true);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void logoutSendsHome(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);

		NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));

		final boolean gone = bird.isRemoved();
		final boolean perched = perch.hasBird();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(gone, "bird still in the level");
		helper.assertTrue(perched, "perch did not take the bird");
		helper.succeed();
	}

	//checked in the same tick, before the bird's own once a second check can run
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void changingDimensionSendsHome(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		moveOwner(helper, owner, 40);

		NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(
				owner, Level.OVERWORLD, Level.NETHER));

		final boolean gone = bird.isRemoved();
		final boolean perched = perch.hasBird();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(gone, "bird still in the level");
		helper.assertTrue(perched, "perch did not take the bird");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void respawnSendsHome(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		moveOwner(helper, owner, 40);

		NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(owner, false));

		final boolean gone = bird.isRemoved();
		final boolean perched = perch.hasBird();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(gone, "bird still in the level");
		helper.assertTrue(perched, "perch did not take the bird");
		helper.succeed();
	}

	//respawning beside the bird means the owner can still wake it
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void respawnNearStays(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final AviarBird bird = downedBirdWithHome(helper, owner, perch);
		moveOwner(helper, owner, 5);

		NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(owner, false));

		final boolean stays = !bird.isRemoved();
		final boolean empty = !perch.hasBird();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(stays, "bird was sent home with its owner near");
		helper.assertTrue(empty, "perch took a bird with its owner near");
		helper.succeed();
	}
}
