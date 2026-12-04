package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import leaf.cosmere.gametest.HarnessGameTests;

import java.util.List;

//owners carry their aviar on their shoulders and set them down again
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarShoulderGameTests
{
	private static final BlockPos POS = new BlockPos(3, 2, 3);
	private static final BlockPos BLOCK = new BlockPos(5, 2, 5);

	//the mock player never ticks, so physics state is set by hand
	private static ServerPlayer sneakingOwner(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		//new players are handed a starting item by other modules
		owner.getInventory().clearContent();
		owner.setOnGround(true);
		owner.setShiftKeyDown(true);
		return owner;
	}

	private static void interact(ServerPlayer player, AviarBird bird)
	{
		NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(
				player, InteractionHand.MAIN_HAND, bird));
	}

	private static PlayerInteractEvent.RightClickBlock clickTop(
			GameTestHelper helper, ServerPlayer player, BlockPos relative)
	{
		final BlockPos pos = helper.absolutePos(relative);
		final BlockHitResult hit = new BlockHitResult(
				pos.getCenter().add(0, 0.5, 0), Direction.UP, pos, false);
		return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(
				player, InteractionHand.MAIN_HAND, pos, hit));
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void aviarNeverAutoLands(GameTestHelper helper)
	{
		//spawnWithNoFreeWill strips every goal, so spawn it plainly
		final AviarBird bird = helper.spawn(AviarEntityTypes.AVIAR_ENTITY.get(), POS);

		final boolean lands = bird.goalSelector.getAvailableGoals().stream()
				.anyMatch(g -> g.getGoal() instanceof LandOnOwnersShoulderGoal);

		helper.assertFalse(lands, "aviar still has the auto land goal");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sneakPickUpFillsLeftThenRight(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		final AviarBird first = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		final AviarBird second = AviarTestUtil.spawnTamedAviar(helper, owner, POS.east());

		interact(owner, first);
		interact(owner, second);

		final boolean left = owner.getShoulderEntityLeft().getUUID("UUID").equals(first.getUUID());
		final boolean right = owner.getShoulderEntityRight().getUUID("UUID").equals(second.getUUID());
		final boolean gone = first.isRemoved() && second.isRemoved();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(left, "first bird not on the left shoulder");
		helper.assertTrue(right, "second bird not on the right shoulder");
		helper.assertTrue(gone, "birds still in the level");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void pickUpWorksOnKnockedOut(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();

		interact(owner, bird);

		final boolean down = AviarBirdTags.isKnockedOut(owner.getShoulderEntityLeft());
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(down, "shoulder tag lost the knocked out flag");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void strangerCantPickUp(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final ServerPlayer stranger = sneakingOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);

		interact(stranger, bird);

		final boolean empty = stranger.getShoulderEntityLeft().isEmpty()
				&& stranger.getShoulderEntityRight().isEmpty();
		final boolean stays = !bird.isRemoved();
		AviarTestUtil.removeOwner(helper, owner);
		AviarTestUtil.removeOwner(helper, stranger);
		helper.assertTrue(empty, "stranger got the bird");
		helper.assertTrue(stays, "bird left the level");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void putDownRightFirst(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS.east()));
		helper.setBlock(BLOCK, Blocks.STONE);

		clickTop(helper, owner, BLOCK);

		final boolean rightEmpty = owner.getShoulderEntityRight().isEmpty();
		final boolean leftFull = !owner.getShoulderEntityLeft().isEmpty();
		final List<AviarBird> birds = helper.getLevel().getEntitiesOfClass(
				AviarBird.class, new AABB(helper.absolutePos(BLOCK.above())));
		final boolean sits = birds.size() == 1 && birds.get(0).isOrderedToSit();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(rightEmpty, "right shoulder still full");
		helper.assertTrue(leftFull, "left shoulder was emptied");
		helper.assertTrue(sits, "no sitting bird above the stone, found " + birds.size());
		helper.succeed();
	}

	//the mock player can't open menus, so a lever stands in for the chest
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void blockUseBeatsPutDown(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		helper.setBlock(BLOCK, Blocks.LEVER);

		clickTop(helper, owner, BLOCK);

		final boolean full = !owner.getShoulderEntityLeft().isEmpty();
		final boolean flipped = helper.getBlockState(BLOCK).getValue(LeverBlock.POWERED);
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(full, "bird was put down instead of using the lever");
		helper.assertTrue(flipped, "lever did not toggle");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void spectatorCantPutDownOrUseBlocks(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		owner.setGameMode(GameType.SPECTATOR);
		helper.setBlock(BLOCK, Blocks.LEVER);
		final AviarBird other = AviarTestUtil.spawnTamedAviar(helper, owner, POS.east());

		clickTop(helper, owner, BLOCK);
		interact(owner, other);

		final boolean full = !owner.getShoulderEntityLeft().isEmpty();
		final boolean quiet = !helper.getBlockState(BLOCK).getValue(LeverBlock.POWERED);
		final boolean otherStays = !other.isRemoved();
		final boolean rightEmpty = owner.getShoulderEntityRight().isEmpty();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(full, "spectator put the bird down");
		helper.assertTrue(quiet, "spectator flipped the lever");
		helper.assertTrue(otherStays && rightEmpty, "spectator picked up a bird");
		helper.succeed();
	}

	//a book comes off the shelf with an empty hand, which is a useItemOn result
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void emptyHandItemUseBeatsPutDown(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		helper.setBlock(BLOCK, Blocks.CHISELED_BOOKSHELF.defaultBlockState()
				.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
		final var shelf = (ChiseledBookShelfBlockEntity) helper.getBlockEntity(BLOCK);
		for (int slot = 0; slot < 6; slot++)
		{
			shelf.setItem(slot, new ItemStack(Items.BOOK));
		}
		final BlockPos abs = helper.absolutePos(BLOCK);
		final BlockHitResult hit = new BlockHitResult(
				abs.getCenter().add(0, 0, -0.5), Direction.NORTH, abs, false);

		NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(
				owner, InteractionHand.MAIN_HAND, abs, hit));

		final boolean full = !owner.getShoulderEntityLeft().isEmpty();
		final boolean taken = shelf.count() < 6;
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(full, "bird was put down instead of taking a book");
		helper.assertTrue(taken, "no book came off the shelf");
		helper.succeed();
	}

	private static boolean putDownSkipped(GameTestHelper helper, ServerPlayer owner)
	{
		final boolean full = !owner.getShoulderEntityLeft().isEmpty();
		final boolean none = helper.getLevel().getEntitiesOfClass(
				AviarBird.class, new AABB(helper.absolutePos(BLOCK.above()))).isEmpty();
		return full && none;
	}

	//a claim mod cancels at a higher priority, which must stop the put down
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cancelledClickKeepsBird(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		helper.setBlock(BLOCK, Blocks.STONE);
		final BlockPos pos = helper.absolutePos(BLOCK);
		final var event = new PlayerInteractEvent.RightClickBlock(owner, InteractionHand.MAIN_HAND,
				pos, new BlockHitResult(pos.getCenter().add(0, 0.5, 0), Direction.UP, pos, false));
		event.setCanceled(true);

		NeoForge.EVENT_BUS.post(event);

		final boolean skipped = putDownSkipped(helper, owner);
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(skipped, "bird was put down through a cancelled click");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void deniedBlockUseKeepsBird(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		helper.setBlock(BLOCK, Blocks.STONE);
		final BlockPos pos = helper.absolutePos(BLOCK);
		final var event = new PlayerInteractEvent.RightClickBlock(owner, InteractionHand.MAIN_HAND,
				pos, new BlockHitResult(pos.getCenter().add(0, 0.5, 0), Direction.UP, pos, false));
		event.setUseBlock(TriState.FALSE);

		NeoForge.EVENT_BUS.post(event);

		final boolean skipped = putDownSkipped(helper, owner);
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(skipped, "bird was put down with block use denied");
		helper.succeed();
	}

	//only the main hand has to be empty
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void putDownWithOffhandItem(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingOwner(helper);
		interact(owner, AviarTestUtil.spawnTamedAviar(helper, owner, POS));
		owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
		helper.setBlock(BLOCK, Blocks.STONE);

		clickTop(helper, owner, BLOCK);

		final boolean emptied = owner.getShoulderEntityLeft().isEmpty();
		final int birds = helper.getLevel().getEntitiesOfClass(
				AviarBird.class, new AABB(helper.absolutePos(BLOCK.above()))).size();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(emptied, "bird still on the shoulder");
		helper.assertTrue(birds == 1, "expected one bird above the stone, found " + birds);
		helper.succeed();
	}
}
