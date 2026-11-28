package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.blocks.entities.AviarPerchBlockEntity;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.common.registries.AviarBlocks;
import leaf.cosmere.aviar.common.registries.AviarEffects;
import leaf.cosmere.aviar.mixin.PlayerAccessor;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

//a perch keeps one bird safe as nbt and lets it go whenever the block goes
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarPerchGameTests
{
	private static final BlockPos PERCH = new BlockPos(3, 2, 3);
	private static final BlockPos SPAWN = new BlockPos(1, 2, 1);

	private static ServerPlayer sneakingPlayer(GameTestHelper helper)
	{
		final ServerPlayer player = AviarTestUtil.makeOwner(helper);
		//new players are handed a starting item by other modules
		player.getInventory().clearContent();
		player.setOnGround(true);
		player.setShiftKeyDown(true);
		return player;
	}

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

	//runs the whole server side click, event first and then the block's own use
	private static void clickPerch(GameTestHelper helper, ServerPlayer player)
	{
		final BlockPos pos = helper.absolutePos(PERCH);
		final BlockHitResult hit = new BlockHitResult(
				pos.getCenter().add(0, 0.5, 0), Direction.UP, pos, false);
		player.gameMode.useItemOn(player, helper.getLevel(),
				ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
	}

	private static boolean hasBond(Player owner)
	{
		return SpiritwebCapability.get(owner)
				.map(data -> data.hasEffect(AviarEffects.AVIAR_BOND_EFFECT.get()))
				.orElse(false);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void perchStoresAndReturnsBird(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingPlayer(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag tag = birdTag(helper, owner);
		final UUID id = tag.getUUID("UUID");
		((PlayerAccessor) owner).cosmere$setShoulderEntityRight(tag);

		clickPerch(helper, owner);

		final boolean stored = perch.hasBird();
		final boolean shoulderEmpty = owner.getShoulderEntityRight().isEmpty();
		final GlobalPos home = GlobalPos.CODEC
				.parse(NbtOps.INSTANCE, perch.getBird().get(AviarBird.TAG_HOME))
				.result().orElse(null);
		final GlobalPos expected = GlobalPos.of(Level.OVERWORLD, helper.absolutePos(PERCH));

		clickPerch(helper, owner);

		final CompoundTag left = owner.getShoulderEntityLeft();
		final CompoundTag right = owner.getShoulderEntityRight();
		final boolean back = (!left.isEmpty() && left.getUUID("UUID").equals(id))
				|| (!right.isEmpty() && right.getUUID("UUID").equals(id));
		final boolean emptied = !perch.hasBird();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(stored, "perch did not take the bird");
		helper.assertTrue(shoulderEmpty, "bird still on the shoulder");
		helper.assertTrue(expected.equals(home), "home was " + home);
		helper.assertTrue(back, "bird did not come back to a shoulder");
		helper.assertTrue(emptied, "perch still holds the bird");
		helper.succeed();
	}

	private static boolean holds(CompoundTag shoulder, CompoundTag bird)
	{
		return !shoulder.isEmpty() && shoulder.getUUID("UUID").equals(bird.getUUID("UUID"));
	}

	//with both shoulders full a click on an occupied perch changes nothing
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void oneBirdPerPerch(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingPlayer(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag first = birdTag(helper, owner);
		final CompoundTag second = birdTag(helper, owner);
		final CompoundTag third = birdTag(helper, owner);
		final boolean firstStored = perch.tryStoreBird(first);
		final boolean refused = !perch.tryStoreBird(second.copy());
		((PlayerAccessor) owner).cosmere$setShoulderEntityRight(second);
		((PlayerAccessor) owner).cosmere$setShoulderEntityLeft(third);

		clickPerch(helper, owner);

		final boolean stays = holds(owner.getShoulderEntityRight(), second)
				&& holds(owner.getShoulderEntityLeft(), third);
		final boolean kept = perch.getBird().getUUID("UUID").equals(first.getUUID("UUID"));
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(firstStored, "empty perch refused a bird");
		helper.assertTrue(refused, "occupied perch took a second bird");
		helper.assertTrue(stays, "a shoulder bird moved");
		helper.assertTrue(kept, "perch lost its first bird");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void takeBackWhileCarrying(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingPlayer(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag first = birdTag(helper, owner);
		final CompoundTag second = birdTag(helper, owner);
		perch.tryStoreBird(first);
		((PlayerAccessor) owner).cosmere$setShoulderEntityRight(second);

		clickPerch(helper, owner);

		final boolean taken = holds(owner.getShoulderEntityLeft(), first);
		final boolean stays = holds(owner.getShoulderEntityRight(), second);
		final boolean emptied = !perch.hasBird();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(taken, "perched bird not on the free shoulder");
		helper.assertTrue(stays, "carried bird left its shoulder");
		helper.assertTrue(emptied, "perch still holds a bird");
		helper.succeed();
	}

	//only the main hand has to be empty
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void takeBackWithOffhandItem(GameTestHelper helper)
	{
		final ServerPlayer owner = sneakingPlayer(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag bird = birdTag(helper, owner);
		perch.tryStoreBird(bird);
		owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));

		clickPerch(helper, owner);

		final boolean taken = holds(owner.getShoulderEntityLeft(), bird);
		final boolean emptied = !perch.hasBird();
		final boolean torch = owner.getOffhandItem().is(Items.TORCH);
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(taken, "perched bird not on a shoulder");
		helper.assertTrue(emptied, "perch still holds the bird");
		helper.assertTrue(torch, "off hand item was used");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void strangerCantTakeBird(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final ServerPlayer stranger = sneakingPlayer(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		perch.tryStoreBird(birdTag(helper, owner));

		clickPerch(helper, stranger);

		final boolean kept = perch.hasBird();
		final boolean empty = stranger.getShoulderEntityLeft().isEmpty()
				&& stranger.getShoulderEntityRight().isEmpty();
		AviarTestUtil.removeOwner(helper, owner);
		AviarTestUtil.removeOwner(helper, stranger);
		helper.assertTrue(kept, "stranger took the bird off the perch");
		helper.assertTrue(empty, "stranger has the bird on a shoulder");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void breakingReleasesBird(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag tag = birdTag(helper, owner);
		final UUID id = tag.getUUID("UUID");
		perch.tryStoreBird(tag);

		helper.getLevel().destroyBlock(helper.absolutePos(PERCH), true);

		final boolean released = helper.getLevel().getEntity(id) instanceof AviarBird bird
				&& bird.isAlive()
				&& bird.isTame()
				&& bird.isOrderedToSit()
				&& bird.blockPosition().equals(helper.absolutePos(PERCH));
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(released, "no live sitting bird where the perch was");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void explosionReleasesBird(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag tag = birdTag(helper, owner);
		final UUID id = tag.getUUID("UUID");
		perch.tryStoreBird(tag);
		final BlockPos pos = helper.absolutePos(PERCH);

		helper.getLevel().explode(null, pos.getX() + 0.5, pos.getY() + 0.5,
				pos.getZ() + 0.5, 3f, Level.ExplosionInteraction.BLOCK);

		final boolean gone = !(helper.getLevel().getBlockEntity(pos)
				instanceof AviarPerchBlockEntity);
		final boolean alive = helper.getLevel().getEntity(id) instanceof AviarBird bird
				&& bird.isAlive();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(gone, "explosion left the perch standing");
		helper.assertTrue(alive, "bird was not released alive");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void perchRecoversFaster(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		final CompoundTag tag = birdTag(helper, owner);
		tag.putBoolean(AviarBird.TAG_KNOCKED_OUT, true);
		tag.putFloat(AviarBird.TAG_RECOVERY, 1f - 1f / 20f);
		tag.putFloat("Health", 1f);
		perch.tryStoreBird(tag);

		helper.runAfterDelay(40, () ->
		{
			final boolean down = AviarBirdTags.isKnockedOut(perch.getBird());
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertFalse(down, "perched bird still knocked out");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void perchGivesBondInRange(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarPerchBlockEntity perch = placePerch(helper);
		perch.tryStoreBird(birdTag(helper, owner));
		owner.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(PERCH.east(5))));

		helper.runAfterDelay(40, () ->
		{
			final boolean bonded = hasBond(owner);
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(bonded, "perched bird gave no bond");
			helper.succeed();
		});
	}
}
