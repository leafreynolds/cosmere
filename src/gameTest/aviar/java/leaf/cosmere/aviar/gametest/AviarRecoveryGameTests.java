package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import leaf.cosmere.aviar.mixin.PlayerAccessor;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//a knocked out aviar wakes on seeds, or slowly while carried
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarRecoveryGameTests
{
	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void seedsReviveInstantly(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();
		owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS, 2));

		bird.mobInteract(owner, InteractionHand.MAIN_HAND);

		final boolean awake = !bird.isKnockedOut();
		final float health = bird.getHealth();
		final int seeds = owner.getMainHandItem().getCount();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(awake, "seeds did not revive");
		helper.assertTrue(health == bird.getMaxHealth(), "not at full health, was " + health);
		helper.assertTrue(seeds == 1, "expected 1 seed left, had " + seeds);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void seedsFreeInCreative(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		owner.setGameMode(GameType.CREATIVE);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();
		owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS, 2));

		bird.mobInteract(owner, InteractionHand.MAIN_HAND);

		final boolean awake = !bird.isKnockedOut();
		final int seeds = owner.getMainHandItem().getCount();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(awake, "seeds did not revive");
		helper.assertTrue(seeds == 2, "creative should keep both seeds, had " + seeds);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void strangerCantRevive(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final ServerPlayer stranger = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();
		stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS, 2));

		bird.mobInteract(stranger, InteractionHand.MAIN_HAND);

		final boolean down = bird.isKnockedOut();
		final int seeds = stranger.getMainHandItem().getCount();
		AviarTestUtil.removeOwner(helper, owner);
		AviarTestUtil.removeOwner(helper, stranger);
		helper.assertTrue(down, "stranger revived the bird");
		helper.assertTrue(seeds == 2, "stranger seeds were used");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 300)
	public static void noRecoveryOnGround(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();

		helper.runAfterDelay(200, () ->
		{
			final boolean down = bird.isKnockedOut();
			final float progress = bird.getRecoveryProgress();
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(down, "bird recovered alone on the ground");
			helper.assertTrue(progress == 0, "progress was " + progress);
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void addRecoveryCompletesAtOne(GameTestHelper helper)
	{
		final CompoundTag tag = new CompoundTag();
		tag.putString("id", "cosmere_aviar:aviar");
		tag.putBoolean(AviarBird.TAG_KNOCKED_OUT, true);
		tag.putFloat(AviarBird.TAG_RECOVERY, 0.9f);

		helper.assertFalse(AviarBirdTags.addRecovery(tag, 0.05f), "completed too early");
		helper.assertTrue(AviarBirdTags.addRecovery(tag, 0.2f), "should complete past 1");
		helper.assertFalse(AviarBirdTags.isKnockedOut(tag), "flag not cleared");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shoulderRecovers(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();
		bird.setRecoveryProgress(1f - 1f / 60f);
		final CompoundTag tag = new CompoundTag();
		bird.save(tag);
		bird.discard();
		((PlayerAccessor) owner).cosmere$setShoulderEntityLeft(tag);

		helper.runAfterDelay(40, () ->
		{
			final boolean down = AviarBirdTags.isKnockedOut(owner.getShoulderEntityLeft());
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertFalse(down, "shoulder bird still knocked out");
			helper.succeed();
		});
	}
}
