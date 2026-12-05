package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.surgebinding.client.HeartbeatRipple;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.IShardbladeDynamicData;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.items.ShardbladeDynamicItem;
import leaf.cosmere.surgebinding.common.items.ShardbladeItem;
import leaf.cosmere.surgebinding.common.items.ShardbladeSummons;
import leaf.cosmere.surgebinding.common.network.packets.ShardbladeHeartbeatMessage;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class ShardbladeGameTests
{
	private static final BlockPos STAND = new BlockPos(3, 2, 3);

	//a tier's -1 uses broke blades on the first hit in 1.21
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void bladesNeverBreak(GameTestHelper helper)
	{
		List<Item> blades = new ArrayList<>();
		SurgebindingItems.HONORBLADES.values().forEach(blade -> blades.add(blade.get()));
		blades.add(SurgebindingItems.SHARDBLADE.get());
		blades.add(SurgebindingItems.NIGHTBLOOD.get());

		ServerLevel level = helper.getLevel();
		for (Item item : blades)
		{
			ItemStack blade = new ItemStack(item);
			helper.assertFalse(blade.isDamageableItem(), item + " can take damage");
			blade.hurtAndBreak(100, level, null, broken -> {});
			helper.assertFalse(blade.isEmpty(), item + " broke");
		}
		helper.succeed();
	}

	//obsidian goes as fast as dirt, both as fast as stone under a stone pickaxe
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void bladesMineEveryBlockAtStonePace(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos pos = helper.absolutePos(STAND);

		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_PICKAXE));
		final float stonePick = Blocks.STONE.defaultBlockState().getDestroyProgress(player, helper.getLevel(), pos);

		List<Item> blades = new ArrayList<>();
		blades.add(SurgebindingItems.SHARDBLADE.get());
		blades.add(SurgebindingItems.HONORBLADES.get(Roshar.RadiantOrder.WINDRUNNER).get());
		for (Item item : blades)
		{
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
			for (Block block : List.of(Blocks.SNOW_BLOCK, Blocks.DIRT, Blocks.STONE, Blocks.DEEPSLATE, Blocks.OBSIDIAN, Blocks.ANCIENT_DEBRIS))
			{
				final float progress = block.defaultBlockState().getDestroyProgress(player, helper.getLevel(), pos);
				helper.assertTrue(Math.abs(progress - stonePick) < 1e-5f,
						item + " on " + block + " should match a stone pickaxe on stone, " + progress + " vs " + stonePick);
			}
			helper.assertTrue(Blocks.BEDROCK.defaultBlockState().getDestroyProgress(player, helper.getLevel(), pos) == 0,
					item + " shouldn't break bedrock");
		}
		helper.succeed();
	}

	//blades slice cleanly, stone stays stone and glass stays glass
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void bladesCutWithSilkTouch(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos pos = helper.absolutePos(STAND);
		ItemStack blade = new ItemStack(SurgebindingItems.SHARDBLADE.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, blade);

		for (Block block : List.of(Blocks.STONE, Blocks.GLASS, Blocks.GRASS_BLOCK))
		{
			List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), helper.getLevel(), pos, null, player, blade);
			helper.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()),
					block + " should drop itself, dropped " + drops);
		}
		helper.assertFalse(blade.isEnchanted(), "the blade shouldn't carry a real enchantment");
		helper.succeed();
	}

	//a resting heart, ten beats in ten seconds
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 300)
	public static void deadBladeTakesTenHeartbeats(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		store(player, bladeOf(false));
		helper.assertTrue(ShardbladeSummons.heartRate(player) == 60,
				"a rested, whole heart should beat 60 a minute, beats " + ShardbladeSummons.heartRate(player));

		ShardbladeSummons.press(player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "a dead blade came at once");
		helper.assertTrue(ShardbladeSummons.isSummoning(player), "the summon didn't start");

		helper.onEachTick(() -> ShardbladeSummons.tick(player));
		helper.runAfterDelay(195, () ->
				helper.assertTrue(player.getMainHandItem().isEmpty(), "the blade came before ten seconds"));
		helper.runAfterDelay(203, () ->
		{
			helper.assertTrue(player.getMainHandItem().is(SurgebindingItems.SHARDBLADE.get()),
					"the blade didn't come after ten seconds, holding " + player.getMainHandItem());
			helper.assertFalse(ShardbladeSummons.isSummoning(player), "the summon didn't finish");
			helper.succeed();
		});
	}

	//lost health and fighting each add up to 60 beats a minute
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void heartRacesWhenHurtOrFighting(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		player.tickCount = 1000;
		player.setHealth(10);
		assertRate(helper, player, 90, "half health");

		player.setLastHurtMob(player);
		assertRate(helper, player, 150, "half health and fighting");

		player.setHealth(player.getMaxHealth());
		assertRate(helper, player, 120, "whole and fighting");

		player.tickCount += ShardbladeSummons.COMBAT_TICKS;
		assertRate(helper, player, 60, "whole and out of the fight");
		helper.succeed();
	}

	//getting hurt mid summon speeds the rest of it
	//a held key repeats its press, the summon carries on rather than starting over
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 300)
	public static void repeatedPressesDontRestartASummon(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		store(player, bladeOf(false));
		ShardbladeSummons.press(player);
		helper.onEachTick(() ->
		{
			ShardbladeSummons.press(player);
			ShardbladeSummons.tick(player);
		});
		helper.runAfterDelay(203, () ->
		{
			helper.assertTrue(player.getMainHandItem().is(SurgebindingItems.SHARDBLADE.get()),
					"repeated presses held the blade back, holding " + player.getMainHandItem());
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 300)
	public static void hurtMidSummonComesSooner(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		store(player, bladeOf(false));
		ShardbladeSummons.press(player);
		helper.onEachTick(() -> ShardbladeSummons.tick(player));
		//five beats left at 90 a minute is about 67 ticks
		helper.runAfterDelay(100, () -> player.setHealth(10));
		helper.runAfterDelay(175, () ->
		{
			helper.assertTrue(player.getMainHandItem().is(SurgebindingItems.SHARDBLADE.get()),
					"a racing heart should bring the blade sooner, holding " + player.getMainHandItem());
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void livingBladesAndHonorbladesComeAtOnce(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		store(player, bladeOf(true));
		ShardbladeSummons.press(player);
		helper.assertTrue(player.getMainHandItem().is(SurgebindingItems.SHARDBLADE.get()), "a living blade should come at once");

		FakePlayer bearer = TestPlayers.standingAt(helper, STAND);
		store(bearer, new ItemStack(SurgebindingItems.HONORBLADES.get(Roshar.RadiantOrder.WINDRUNNER).get()));
		ShardbladeSummons.press(bearer);
		helper.assertFalse(bearer.getMainHandItem().isEmpty(), "an honorblade should come at once");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void releaseOrFullHandLetsGoOfASummon(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		store(player, bladeOf(false));
		//filling the hand stops it
		ShardbladeSummons.press(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		ShardbladeSummons.tick(player);
		helper.assertFalse(ShardbladeSummons.isSummoning(player), "a full hand should stop the summon");

		//letting go of the key stops it
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		ShardbladeSummons.press(player);
		helper.assertTrue(ShardbladeSummons.isSummoning(player), "the summon didn't start again");
		ShardbladeSummons.release(player);
		helper.assertFalse(ShardbladeSummons.isSummoning(player), "releasing the key should stop the summon");
		helper.assertTrue(stored(player).contains("0"), "the blade should stay stored after a release");
		helper.succeed();
	}

	//beat k of ten ripples over k tenths of the row, each reached heart jumps once
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void heartbeatRippleGrowsAcrossAnyRow(GameTestHelper helper)
	{
		//vanilla's ten hearts, forty across four rows, and an odd fifteen
		for (int hearts : new int[]{10, 15, 40})
		{
			for (int bpm : new int[]{60, 120, 180})
			{
				for (int beat = 1; beat <= ShardbladeSummons.HEARTBEATS; beat++)
				{
					final int reached = (int) Math.ceil(beat * hearts / 10.0);
					final int[] jumps = rippleJumps(hearts, bpm, beat);
					for (int heart = 0; heart < hearts; heart++)
					{
						final int expected = heart < reached ? 1 : 0;
						helper.assertTrue(jumps[heart] == expected, hearts + " hearts at " + bpm
								+ " bpm, beat " + beat + ": heart " + heart + " jumped " + jumps[heart] + " times");
					}
				}
			}
		}
		//absorption hearts sit past the health ones and stay put
		helper.assertTrue(HeartbeatRipple.lift(10, 10, 9.01f, 60) == 0, "an absorption heart jumped");
		helper.assertTrue(HeartbeatRipple.lift(0, 10, 0.01f, 0) == 0, "a heart jumped with no summon");
		//vanilla pace on the last beat, a heart a tick from the left
		helper.assertTrue(HeartbeatRipple.lift(3, 10, 9 + 3.5f / 20, 60) == HeartbeatRipple.LIFT,
				"the fourth heart should jump on the fourth tick of the last resting beat");
		helper.succeed();
	}

	//walks a whole summon gui tick by gui tick, the way the hud does
	private static int[] rippleJumps(int hearts, int bpm, int beat)
	{
		final int[] jumps = new int[hearts];
		final int summonTicks = (int) Math.ceil(ShardbladeSummons.HEARTBEATS * ShardbladeSummons.TICKS_PER_MINUTE / bpm);
		for (int tick = 0; tick <= summonTicks; tick++)
		{
			final float beatsDone = HeartbeatRipple.beatsDone(ShardbladeSummons.HEARTBEATS, tick, bpm);
			if ((int) Math.floor(beatsDone + 1e-4f) + 1 != beat)
			{
				continue;
			}
			for (int heart = 0; heart < hearts; heart++)
			{
				if (HeartbeatRipple.lift(heart, hearts, beatsDone, bpm) > 0)
				{
					jumps[heart]++;
				}
			}
		}
		return jumps;
	}

	//a /give with only some shard data keeps the default look instead of naming no part
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void partialShardDataKeepsDefaultLook(GameTestHelper helper)
	{
		ItemStack blade = new ItemStack(SurgebindingItems.SHARDBLADE.get());
		CompoundTag partial = new CompoundTag();
		partial.putBoolean("isLiving", false);
		partial.putInt("bondTicks", 36000);
		blade.set(SurgebindingDataComponents.SHARD_DATA.get(), partial);
		IShardbladeDynamicData data = ((ShardbladeDynamicItem) blade.getItem()).getShardData(blade);
		helper.assertTrue(data.getBladeID().equals("blade_1") && data.getHandleID().equals("handle_1")
						&& data.getPommelID().equals("pommel_1") && data.getCrossGuardID().equals("crossguard_1"),
				"missing pieces should fall back to the default, got " + data.getBladeID() + " " + data.getHandleID()
						+ " " + data.getPommelID() + " " + data.getCrossGuardID());
		helper.succeed();
	}

	//a dropped blade goes back to its bearer, a stranger's blade falls like any item
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void droppingABondedBladeDismissesIt(GameTestHelper helper)
	{
		for (boolean living : new boolean[]{false, true})
		{
			FakePlayer player = TestPlayers.standingAt(helper, STAND);
			stored(player);
			ItemStack blade = bladeOf(living);
			((ShardbladeItem) blade.getItem()).bond(blade, player);
			helper.assertTrue(CommonHooks.onPlayerTossEvent(player, blade, true) == null,
					(living ? "a living" : "a dead") + " bonded blade landed on the ground");
			helper.assertTrue(stored(player).contains("0"), (living ? "a living" : "a dead") + " dropped blade wasn't stored");
		}

		FakePlayer bearer = TestPlayers.standingAt(helper, STAND);
		stored(bearer);
		ItemStack honorblade = new ItemStack(SurgebindingItems.HONORBLADES.get(Roshar.RadiantOrder.WINDRUNNER).get());
		helper.assertTrue(CommonHooks.onPlayerTossEvent(bearer, honorblade, true) == null, "a dropped honorblade landed on the ground");
		helper.assertTrue(stored(bearer).contains("0"), "a dropped honorblade wasn't stored");

		FakePlayer stranger = TestPlayers.standingAt(helper, STAND);
		stored(stranger);
		ItemEntity dropped = CommonHooks.onPlayerTossEvent(stranger, bladeOf(false), true);
		helper.assertTrue(dropped != null, "an unbonded blade should drop as an item");
		helper.assertFalse(stored(stranger).contains("0"), "an unbonded blade shouldn't be stored");
		dropped.discard();
		helper.succeed();
	}

	//the drop key on a held blade, through the same server path as pressing it
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void dropKeyDismissesAHeldBlade(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		stored(player);
		ItemStack blade = bladeOf(false);
		((ShardbladeItem) blade.getItem()).bond(blade, player);
		player.getInventory().selected = 0;
		player.setItemInHand(InteractionHand.MAIN_HAND, blade);

		player.drop(false);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the blade is still in hand after the drop key");
		helper.assertTrue(stored(player).contains("0"), "the blade wasn't dismissed by the drop key");
		helper.assertTrue(bladesOnGround(helper).isEmpty(), "the blade landed on the ground");
		helper.succeed();
	}

	//death leaves the blade in the world by default, the config sends it home instead
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void deathDropsOrDismissesTheBlade(GameTestHelper helper)
	{
		final boolean oldSetting = SurgebindingConfigs.SERVER.DEATH_DISMISSES_SHARDBLADES.get();
		try
		{
			for (boolean dismisses : new boolean[]{false, true})
			{
				SurgebindingConfigs.SERVER.DEATH_DISMISSES_SHARDBLADES.set(dismisses);
				FakePlayer player = TestPlayers.standingAt(helper, STAND);
				stored(player);
				ItemStack blade = bladeOf(false);
				((ShardbladeItem) blade.getItem()).bond(blade, player);
				//fake players can't die, so drop the way death does and post the same event
				List<ItemEntity> drops = new ArrayList<>();
				drops.add(new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), blade));
				CommonHooks.onLivingDrops(player, helper.getLevel().damageSources().generic(), drops, false);

				final String setting = dismisses ? "with death dismissing" : "by default";
				helper.assertTrue(drops.size() == (dismisses ? 0 : 1),
						setting + " the blade should " + (dismisses ? "not " : "") + "be left in the world");
				helper.assertTrue(stored(player).contains("0") == dismisses,
						setting + " the blade should " + (dismisses ? "" : "not ") + "be stored");
			}
		}
		finally
		{
			SurgebindingConfigs.SERVER.DEATH_DISMISSES_SHARDBLADES.set(oldSetting);
		}
		helper.succeed();
	}

	private static List<ItemEntity> bladesOnGround(GameTestHelper helper)
	{
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(8),
				item -> item.getItem().is(SurgebindingItems.SHARDBLADE.get()));
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void heartbeatMessageRoundTrips(GameTestHelper helper)
	{
		PacketTestHelper.assertRoundTrips(helper, ShardbladeHeartbeatMessage.STREAM_CODEC, new ShardbladeHeartbeatMessage(90, 6.5f));
		PacketTestHelper.assertRoundTrips(helper, ShardbladeHeartbeatMessage.STREAM_CODEC, new ShardbladeHeartbeatMessage(0, 0));
		helper.succeed();
	}

	private static void assertRate(GameTestHelper helper, Player player, int bpm, String state)
	{
		final int rate = ShardbladeSummons.heartRate(player);
		helper.assertTrue(rate == bpm, state + " should beat " + bpm + " a minute, beats " + rate);
	}

	private static ItemStack bladeOf(boolean living)
	{
		ItemStack blade = new ItemStack(SurgebindingItems.SHARDBLADE.get());
		((ShardbladeItem) blade.getItem()).buildData(blade, Roshar.RadiantOrder.WINDRUNNER, living);
		return blade;
	}

	private static CompoundTag stored(Player player)
	{
		SpiritwebCapability spiritweb = (SpiritwebCapability) SpiritwebCapability.get(player).orElseThrow();
		//a fresh player's tag only exists after its first save
		if (spiritweb.getCompoundTag() == null)
		{
			spiritweb.serializeNBT(player.registryAccess());
		}
		CompoundTag tag = spiritweb.getCompoundTag();
		if (!tag.contains("shardblades"))
		{
			tag.put("shardblades", new CompoundTag());
		}
		return tag.getCompound("shardblades");
	}

	private static void store(Player player, ItemStack blade)
	{
		stored(player).put("0", blade.save(player.registryAccess()));
	}
}
