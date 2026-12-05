/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Constants;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.helpers.StackNBTHelper;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.CurioTestHelper;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import leaf.cosmere.surgebinding.common.network.packets.DispatchStormlight;
import leaf.cosmere.surgebinding.common.network.packets.RequestStormlight;
import leaf.cosmere.surgebinding.common.network.packets.SummonShardblade;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttributes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

//a fake player has sworn no ideal, so it counts as the first and holds up to 1000 BEU
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class RadiantPlayerGameTests
{
	private static final BlockPos STAND = new BlockPos(3, 2, 3);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void breathingInTakesOnlyWhatFits(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);

		ItemStack ruby = fullRuby();
		player.setItemInHand(InteractionHand.MAIN_HAND, ruby);
		radiant.setStormlight(0);

		//one press takes everything the ruby has, since it's less than the radiant can hold
		radiant.requestStormlight();
		helper.assertTrue(radiant.getStormlight() == beu(360), "one breath should take the ruby's 360 BEU, took " + InvestitureUnits.format(radiant.getStormlight()));
		helper.assertTrue(Stormlight.stored(player.getMainHandItem()) == 0, "the ruby should be empty, has " + InvestitureUnits.format(Stormlight.stored(player.getMainHandItem())));

		//near the top only what fits comes out, the rest stays in the gem
		player.setItemInHand(InteractionHand.MAIN_HAND, fullRuby());
		radiant.setStormlight(beu(900));
		radiant.requestStormlight();
		helper.assertTrue(radiant.getStormlight() == beu(1000), "should stop at the 1000 BEU maximum, holds " + InvestitureUnits.format(radiant.getStormlight()));
		helper.assertTrue(Stormlight.stored(player.getMainHandItem()) == beu(260), "only 100 BEU should leave the ruby, it has " + InvestitureUnits.format(Stormlight.stored(player.getMainHandItem())));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void breathingOutRefillsOnlyYourOwnPlate(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ItemStack plate = CurioTestHelper.equip(helper, player, "shardplate", new ItemStack(SurgebindingItems.SHARDPLATE.asItem()));
		radiant.setStormlight(beu(1000));

		//one press pours everything held into the plate
		radiant.dispatchStormlight();
		helper.assertTrue(Stormlight.stored(plate) == beu(1000), "a breath out should put all 1000 BEU in your plate, it has " + InvestitureUnits.format(Stormlight.stored(plate)));
		helper.assertTrue(radiant.getStormlight() == 0, "the radiant should have nothing left, has " + InvestitureUnits.format(radiant.getStormlight()));
		helper.assertTrue(player.getUUID().equals(StackNBTHelper.getUuid(plate, Constants.NBT.ATTUNED_PLAYER)), "the plate didn't remember who filled it");
		helper.assertTrue(!StackNBTHelper.getString(plate, Constants.NBT.ATTUNED_PLAYER_NAME, "").isEmpty(), "the plate didn't save its owner's name");

		//someone else's plate takes nothing, the breath goes into the air
		FakePlayer stranger = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule strangerRadiant = radiant(helper, stranger);
		ItemStack owned = new ItemStack(SurgebindingItems.SHARDPLATE.asItem());
		StackNBTHelper.setUuid(owned, Constants.NBT.ATTUNED_PLAYER, UUID.randomUUID());
		ItemStack strangersPlate = CurioTestHelper.equip(helper, stranger, "shardplate", owned);
		strangerRadiant.setStormlight(beu(1000));
		strangerRadiant.dispatchStormlight();
		helper.assertTrue(Stormlight.stored(strangersPlate) == 0, "a plate owned by someone else took light");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void wornPlateLeechesFromItsOwner(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		ItemStack plate = CurioTestHelper.equip(helper, player, "shardplate", new ItemStack(SurgebindingItems.SHARDPLATE.asItem()));
		radiant.setStormlight(beu(1000));

		player.tickCount = Math.floorMod(-Manifestations.ManifestationTypes.SURGEBINDING.getID(), 20);
		radiant.tickServer(spiritweb);
		helper.assertTrue(Stormlight.stored(plate) == beu(10), "the plate should draw 10 BEU in a second, has " + InvestitureUnits.format(Stormlight.stored(plate)));
		helper.assertTrue(radiant.getStormlight() == beu(990), "the radiant should have 990 BEU left, has " + InvestitureUnits.format(radiant.getStormlight()));

		FakePlayer stranger = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule strangerRadiant = radiant(helper, stranger);
		ItemStack owned = new ItemStack(SurgebindingItems.SHARDPLATE.asItem());
		StackNBTHelper.setUuid(owned, Constants.NBT.ATTUNED_PLAYER, UUID.randomUUID());
		ItemStack strangersPlate = CurioTestHelper.equip(helper, stranger, "shardplate", owned);
		strangerRadiant.setStormlight(beu(1000));
		stranger.tickCount = player.tickCount;
		strangerRadiant.tickServer(SpiritwebCapability.get(stranger).orElseThrow());
		helper.assertTrue(Stormlight.stored(strangersPlate) == 0, "a plate owned by someone else drew light");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void onlySurgebindersHealFromHeldLight(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		player.setHealth(player.getMaxHealth() - 5);
		radiant.setStormlight(beu(1000));

		int tick = radiant.healInterval();
		while ((tick + Manifestations.ManifestationTypes.SURGEBINDING.getID()) % 20 == 0)
		{
			tick += radiant.healInterval();
		}
		player.tickCount = tick;

		radiant.tickServer(spiritweb);
		helper.assertTrue(player.getHealth() == player.getMaxHealth() - 5, "an unsworn player healed");

		spiritweb.serializeNBT(helper.getLevel().registryAccess()).putInt("ideal", 1);
		radiant.deserialize(spiritweb);
		radiant.setStormlight(beu(1000));
		radiant.tickServer(spiritweb);
		helper.assertTrue(player.getHealth() == player.getMaxHealth() - 5, "a first ideal radiant with no surges healed");

		spiritweb.serializeNBT(helper.getLevel().registryAccess()).putInt("ideal", 0);
		radiant.deserialize(spiritweb);
		radiant.setStormlight(beu(1000));
		spiritweb.giveManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation(), 1);
		radiant.tickServer(spiritweb);
		helper.assertTrue(player.getHealth() == player.getMaxHealth() - 4, "an honorblade bearer should heal a half heart, health is " + player.getHealth());
		long healCost = (long) Math.ceil(beu(2) / SurgebindingConfigs.SERVER.HONORBLADE_EFFICIENCY.get());
		helper.assertTrue(radiant.getStormlight() == beu(1000) - healCost, "healing should cost 2 BEU at the honorblade rate, left " + InvestitureUnits.format(radiant.getStormlight()));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void deadRadiantsDoNotHeal(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		spiritweb.giveManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation(), 1);
		radiant.setStormlight(beu(1000));
		player.setHealth(0);

		int tick = radiant.healInterval();
		while ((tick + Manifestations.ManifestationTypes.SURGEBINDING.getID()) % 20 == 0)
		{
			tick += radiant.healInterval();
		}
		player.tickCount = tick;

		radiant.tickServer(spiritweb);
		helper.assertTrue(player.getHealth() == 0, "a dead radiant healed to " + player.getHealth());
		helper.assertTrue(radiant.getStormlight() == beu(1000), "a dead radiant spent light, left " + InvestitureUnits.format(radiant.getStormlight()));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void activeGravitationLetsYouTakeOff(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		Manifestation gravitation = SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation();
		spiritweb.giveManifestation(gravitation, 1);
		spiritweb.setMode(gravitation, 1);
		player.setOnGround(false);

		//a surge only counts as active with light held
		radiant.setStormlight(0);
		helper.assertFalse(player.tryToStartFallFlying(), "took off with no light held");

		radiant.setStormlight(beu(100));
		helper.assertTrue(spiritweb.hasManifestation(gravitation), "gravitation wasn't given");
		helper.assertTrue(gravitation.getMode(spiritweb) != 0, "gravitation mode is " + gravitation.getMode(spiritweb));
		helper.assertTrue(gravitation.isActive(spiritweb), "gravitation isn't active with light held");
		helper.assertTrue(SurgeGravitation.canFly(player), "canFly said no with gravitation active");
		helper.assertTrue(player.tryToStartFallFlying() && player.isFallFlying(), "an active gravitation with light held should let you take off without an elytra");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lashedFlightCostsButElytraFlightDoesNot(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		Manifestation gravitation = SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation();
		spiritweb.giveManifestation(gravitation, 1);
		spiritweb.setMode(gravitation, 1);
		player.startFallFlying();
		radiant.setStormlight(beu(1000));

		gravitation.tick(spiritweb);
		long flightCost = (long) Math.ceil(beu(0.025) / SurgebindingConfigs.SERVER.HONORBLADE_EFFICIENCY.get());
		helper.assertTrue(radiant.getStormlight() == beu(1000) - flightCost, "lashed flight cost the wrong amount, left " + InvestitureUnits.format(radiant.getStormlight()));

		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		long before = radiant.getStormlight();
		gravitation.tick(spiritweb);
		helper.assertTrue(radiant.getStormlight() == before, "elytra flight cost light");

		//out of light, the lashing ends instead of the store being wiped
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		radiant.setStormlight(0);
		gravitation.tick(spiritweb);
		helper.assertTrue(gravitation.getMode(spiritweb) == 0, "running out of light should end the lashing");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void heldLightSoftensRealDamage(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);

		//1000 BEU held reaches the first toughness tier, so 5% less damage
		radiant.setStormlight(beu(1000));
		LivingIncomingDamageEvent hit = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().generic(), 10f));
		NeoForge.EVENT_BUS.post(hit);
		helper.assertTrue(Math.abs(hit.getAmount() - 9.5f) < 1e-4, "10 damage should drop to 9.5 with 1000 BEU held, was " + hit.getAmount());

		//below 1000 there's no toughness at all
		radiant.setStormlight(beu(999));
		LivingIncomingDamageEvent unlit = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().generic(), 10f));
		NeoForge.EVENT_BUS.post(unlit);
		helper.assertTrue(unlit.getAmount() == 10f, "under 1000 BEU held should take full damage, took " + unlit.getAmount());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void honorbladeGivesItsSurgesInEitherHand(GameTestHelper helper)
	{
		ItemStack blade = new ItemStack(SurgebindingItems.HONORBLADES.get(Roshar.RadiantOrder.WINDRUNNER).get());
		ItemAttributeModifiers modifiers = blade.getAttributeModifiers();
		for (Roshar.Surges surge : new Roshar.Surges[]{Roshar.RadiantOrder.WINDRUNNER.getFirstSurge(), Roshar.RadiantOrder.WINDRUNNER.getSecondSurge()})
		{
			boolean given = modifiers.modifiers().stream().anyMatch(entry ->
					entry.attribute().equals(SurgebindingAttributes.SURGEBINDING_ATTRIBUTES.get(surge).getHolder())
							&& entry.slot() == EquipmentSlotGroup.HAND);
			helper.assertTrue(given, "a windrunner honorblade should give " + surge + " in either hand");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void nightbloodGivesEverySurgeWithSpoilersOn(GameTestHelper helper)
	{
		//the nightbloodSpoilers server config is on by default
		ItemStack nightblood = new ItemStack(SurgebindingItems.NIGHTBLOOD.get());
		for (EquipmentSlot hand : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND})
		{
			Set<Object> given = new HashSet<>();
			nightblood.forEachModifier(hand, (attribute, modifier) -> given.add(attribute));
			for (Roshar.Surges surge : Roshar.Surges.values())
			{
				helper.assertTrue(given.contains(SurgebindingAttributes.SURGEBINDING_ATTRIBUTES.get(surge).getHolder()), "nightblood in the " + hand.getName() + " should give " + surge);
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void keyPacketsEncode(GameTestHelper helper)
	{
		//a unit codec throws on any object but its own, which crashed the client on key press
		PacketTestHelper.assertRoundTrips(helper, RequestStormlight.STREAM_CODEC, RequestStormlight.INSTANCE);
		PacketTestHelper.assertRoundTrips(helper, DispatchStormlight.STREAM_CODEC, DispatchStormlight.INSTANCE);
		PacketTestHelper.assertRoundTrips(helper, SummonShardblade.STREAM_CODEC, SummonShardblade.PRESS);
		PacketTestHelper.assertRoundTrips(helper, SummonShardblade.STREAM_CODEC, SummonShardblade.RELEASE);
		helper.succeed();
	}

	private static SurgebindingSpiritwebSubmodule radiant(GameTestHelper helper, FakePlayer player)
	{
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow(() -> new IllegalStateException("fake player has no spiritweb"));
		SurgebindingSpiritwebSubmodule radiant = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
		//a fake player never ticks on its own, one server tick hooks the submodule up like a fresh player's first tick
		radiant.tickServer(spiritweb);
		return radiant;
	}

	//a small uncut ruby holds 360 BEU
	private static ItemStack fullRuby()
	{
		ItemStack ruby = new ItemStack(SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY));
		Stormlight.store(ruby).insert(Stormlight.KEY, beu(360), false);
		return ruby;
	}

	private static long beu(double beu)
	{
		return InvestitureUnits.fromBeu(beu);
	}
}
