package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.registries.AviarEffects;
import leaf.cosmere.aviar.common.registries.AviarItems;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//a tamed aviar is knocked out instead of dying, only /kill can finish it
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarKnockoutGameTests
{
	private static final BlockPos POS = new BlockPos(3, 2, 3);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lethalDamageKnocksOut(GameTestHelper helper)
	{
		final AviarBird bird = tamed(helper);

		bird.hurt(helper.getLevel().damageSources().generic(), 100);

		helper.assertTrue(bird.isAlive(), "tamed aviar died");
		helper.assertTrue(bird.isKnockedOut(), "tamed aviar was not knocked out");
		helper.assertTrue(bird.getHealth() == 1, "knocked out health should be 1, was " + bird.getHealth());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void knockedOutIgnoresDamage(GameTestHelper helper)
	{
		final AviarBird bird = tamed(helper);
		bird.knockOut();
		final var sources = helper.getLevel().damageSources();

		final DamageSource[] attacks = {
				sources.mobProjectile(null, null),
				sources.lava(),
				sources.explosion(null, null),
				sources.generic()
		};
		for (DamageSource attack : attacks)
		{
			bird.invulnerableTime = 0;
			//small enough that only the invulnerability check, not a knock out reset, keeps health at 1
			final boolean hurt = bird.hurt(attack, 0.5f);
			helper.assertFalse(hurt, "knocked out aviar was hurt by " + attack.type().msgId());
			helper.assertTrue(bird.isAlive(), "knocked out aviar died to " + attack.type().msgId());
			helper.assertTrue(bird.getHealth() == 1, "knocked out aviar took " + attack.type().msgId());
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void killCommandStillKills(GameTestHelper helper)
	{
		final AviarBird bird = tamed(helper);
		bird.knockOut();

		bird.hurt(helper.getLevel().damageSources().genericKill(), 100);

		helper.assertFalse(bird.isAlive(), "/kill should still kill a knocked out aviar");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void untamedAviarDies(GameTestHelper helper)
	{
		final AviarBird bird = AviarTestUtil.spawnAviar(helper, POS);

		bird.hurt(helper.getLevel().damageSources().generic(), 100);

		helper.assertFalse(bird.isAlive(), "untamed aviar should die");
		helper.assertFalse(bird.isKnockedOut(), "untamed aviar should not be knocked out");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cookieKnocksOutInsteadOfKilling(GameTestHelper helper)
	{
		final Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE));

		bird.mobInteract(owner, InteractionHand.MAIN_HAND);

		helper.assertTrue(bird.isAlive(), "cookie killed a tamed aviar");
		helper.assertTrue(bird.isKnockedOut(), "cookie should knock out a tamed aviar");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void knockedOutSurvivesSaveLoad(GameTestHelper helper)
	{
		final AviarBird bird = tamed(helper);
		bird.knockOut();
		bird.setRecoveryProgress(0.4f);

		final CompoundTag tag = new CompoundTag();
		bird.saveWithoutId(tag);
		final AviarBird loaded = AviarTestUtil.spawnAviar(helper, POS);
		loaded.load(tag);

		helper.assertTrue(loaded.isKnockedOut(), "knocked out flag lost on reload");
		helper.assertTrue(loaded.getRecoveryProgress() == 0.4f, "recovery lost, was " + loaded.getRecoveryProgress());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void awakeAviarGivesBond(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		AviarTestUtil.spawnTamedAviar(helper, owner, POS);

		helper.runAfterDelay(40, () ->
		{
			final boolean bonded = hasBond(owner);
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertTrue(bonded, "awake aviar should give its owner a bond");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void knockedOutGivesNoBond(GameTestHelper helper)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		final AviarBird bird = AviarTestUtil.spawnTamedAviar(helper, owner, POS);
		bird.knockOut();

		helper.runAfterDelay(40, () ->
		{
			final boolean bonded = hasBond(owner);
			AviarTestUtil.removeOwner(helper, owner);
			helper.assertFalse(bonded, "knocked out aviar gave a bond");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void fruitIsNotBreedingFood(GameTestHelper helper)
	{
		final AviarBird bird = AviarTestUtil.spawnAviar(helper, POS);

		helper.assertFalse(bird.isFood(new ItemStack(AviarItems.PATJIS_FRUIT.get())), "fruit is breeding food");
		helper.assertTrue(bird.isFood(new ItemStack(Items.WHEAT_SEEDS)), "seeds should be breeding food");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void aviarOnlyMatesAviar(GameTestHelper helper)
	{
		final AviarBird bird = AviarTestUtil.spawnAviar(helper, POS);
		final Parrot plain = helper.spawnWithNoFreeWill(EntityType.PARROT, POS.east());
		bird.setInLove(null);

		helper.assertFalse(bird.canMate(plain), "aviar tried to mate a plain parrot");
		helper.succeed();
	}

	private static AviarBird tamed(GameTestHelper helper)
	{
		return AviarTestUtil.spawnTamedAviar(helper, helper.makeMockPlayer(GameType.SURVIVAL), POS);
	}

	private static boolean hasBond(Player owner)
	{
		return SpiritwebCapability.get(owner)
				.map(data -> data.hasEffect(AviarEffects.AVIAR_BOND_EFFECT.get()))
				.orElse(false);
	}
}
