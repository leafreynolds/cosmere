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
import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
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
		boolean oldSwitch = SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.get();
		SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.set(true);
		try
		{
			activeGravitationLetsYouTakeOffWithLegacyFlight(helper);
		}
		finally
		{
			SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.set(oldSwitch);
		}
	}

	private static void activeGravitationLetsYouTakeOffWithLegacyFlight(GameTestHelper helper)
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
		boolean oldSwitch = SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.get();
		SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.set(true);
		try
		{
			legacyFlightCostsButElytraFlightDoesNot(helper);
		}
		finally
		{
			SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.set(oldSwitch);
		}
	}

	private static void legacyFlightCostsButElytraFlightDoesNot(GameTestHelper helper)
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

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void legacyFlightIsOffByDefault(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		Manifestation gravitation = SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation();
		spiritweb.giveManifestation(gravitation, 1);
		spiritweb.setMode(gravitation, 1);
		radiant.setStormlight(beu(100));
		player.setOnGround(false);

		boolean oldSwitch = SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.get();
		SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.set(false);
		try
		{
			helper.assertFalse(SurgeGravitation.canFly(player), "canFly said yes with legacy flight off");
			helper.assertFalse(player.tryToStartFallFlying(), "took off without an elytra with legacy flight off");
		}
		finally
		{
			SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.set(oldSwitch);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lashingsAddUpLikeTheBooks(GameTestHelper helper)
	{
		Vec3 down = new Vec3(0, -1, 0);
		Vec3 up = new Vec3(0, 1, 0);
		Vec3 north = new Vec3(0, 0, -1);

		Vec3 hover = SurgeGravitation.netPull(List.of(new SurgeGravitation.Lashing(up, 0.5)), down);
		helper.assertTrue(hover.length() < 1e-9, "a half lashing up should cancel gravity, pull is " + hover);

		Vec3 skyward = SurgeGravitation.netPull(List.of(new SurgeGravitation.Lashing(up, 1)), down);
		helper.assertTrue(skyward.distanceTo(up) < 1e-9, "a full lashing up should pull up at 1g, pull is " + skyward);

		//just off an axis snaps onto it, further off stays where it was aimed
		Vec3 nearlyUp = new Vec3(0, Math.cos(Math.toRadians(9)), Math.sin(Math.toRadians(9)));
		helper.assertTrue(SurgeGravitation.snapToAxis(nearlyUp, SurgeGravitation.DEFAULT_SNAP_DEGREES).equals(up), "9 degrees off up should snap to up, got " + SurgeGravitation.snapToAxis(nearlyUp, SurgeGravitation.DEFAULT_SNAP_DEGREES));
		Vec3 tilted = new Vec3(0, Math.cos(Math.toRadians(16)), Math.sin(Math.toRadians(16)));
		helper.assertTrue(SurgeGravitation.snapToAxis(tilted, SurgeGravitation.DEFAULT_SNAP_DEGREES).equals(tilted), "16 degrees off up should stay free, got " + SurgeGravitation.snapToAxis(tilted, SurgeGravitation.DEFAULT_SNAP_DEGREES));
		//the snap angle is each player's own
		helper.assertTrue(SurgeGravitation.snapToAxis(tilted, 20).equals(up), "16 degrees off up should snap with a 20 degree snap, got " + SurgeGravitation.snapToAxis(tilted, 20));
		helper.assertTrue(SurgeGravitation.snapToAxis(nearlyUp, 0).equals(nearlyUp), "a 0 degree snap should never snap, got " + SurgeGravitation.snapToAxis(nearlyUp, 0));

		Vec3 corner = SurgeGravitation.netPull(List.of(new SurgeGravitation.Lashing(up, 1), new SurgeGravitation.Lashing(north, 1)), down);
		helper.assertTrue(Math.abs(corner.length() - Math.sqrt(2)) < 1e-9, "two full lashings at right angles should pull at root 2, pull is " + corner.length());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lashingYourselfAimsStacksAndReleases(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = lashingRadiant(player, radiant);

		lookUp(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL);
		helper.assertTrue(SurgeGravitation.hasSelfLashing(player), "lashing yourself added no gravity");
		helper.assertTrue(GravityChangerAPI.getGravityDirection(player) == Direction.UP, "lashing while looking up should make up down, gravity is " + GravityChangerAPI.getGravityDirection(player));

		//every lashing turns the view with it, so aim again before each one
		lookNorth(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL);
		lookNorth(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL);
		//with the cap at 3, even a half lashing more is refused
		double oldCap = SurgebindingConfigs.SERVER.GRAVITATION_MAX_SELF_LASHINGS.get();
		SurgebindingConfigs.SERVER.GRAVITATION_MAX_SELF_LASHINGS.set(3.0);
		try
		{
			lookNorth(player);
			SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.HALF);
		}
		finally
		{
			SurgebindingConfigs.SERVER.GRAVITATION_MAX_SELF_LASHINGS.set(oldCap);
		}
		helper.assertTrue(SurgeGravitation.totalWeight(radiant.selfLashings()) == 3, "the cap let lashings reach " + SurgeGravitation.totalWeight(radiant.selfLashings()));

		//looking up, the closest lashing is the up one
		lookUp(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REMOVE_CLOSEST);
		helper.assertTrue(radiant.selfLashings().stream().allMatch(lashing -> lashing.direction().z < -0.99), "releasing while looking up should leave the north lashings, left " + radiant.selfLashings());
		helper.assertTrue(GravityChangerAPI.getGravityDirection(player) == Direction.NORTH, "two lashings north should make north down, gravity is " + GravityChangerAPI.getGravityDirection(player));

		//redirecting keeps the weight but turns it all one way
		lookUp(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REDIRECT);
		helper.assertTrue(radiant.selfLashings().size() == 1 && radiant.selfLashings().getFirst().weight() == 2 && radiant.selfLashings().getFirst().direction().y > 0.99, "redirecting two north lashings up should leave one double lashing up, left " + radiant.selfLashings());
		helper.assertTrue(GravityChangerAPI.getGravityDirection(player) == Direction.UP, "redirecting up should make up down, gravity is " + GravityChangerAPI.getGravityDirection(player));

		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REMOVE_ALL);
		helper.assertTrue(radiant.selfLashings().isEmpty(), "releasing all left lashings");
		//with nothing to redirect it lashes once
		lookNorth(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REDIRECT);
		helper.assertTrue(SurgeGravitation.totalWeight(radiant.selfLashings()) == 1, "redirecting with no lashings should add one full lashing, weight is " + SurgeGravitation.totalWeight(radiant.selfLashings()));
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REMOVE_ALL);
		helper.assertFalse(SurgeGravitation.hasSelfLashing(player), "releasing all left our gravity behind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void movementKeysTurnTheLashing(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = lashingRadiant(player, radiant);

		Vec3 north = new Vec3(0, 0, -1);
		Vec3 up = new Vec3(0, 1, 0);
		assertLashes(helper, player, spiritweb, radiant, north, 0, north);
		assertLashes(helper, player, spiritweb, radiant, north, 1, new Vec3(-1, 0, 0));
		assertLashes(helper, player, spiritweb, radiant, north, -1, new Vec3(1, 0, 0));
		assertLashes(helper, player, spiritweb, radiant, north, 2, new Vec3(0, 0, 1));
		assertLashes(helper, player, spiritweb, radiant, up, 2, new Vec3(0, -1, 0));

		//under off-axis gravity left is still square to where we look
		Vec3 diagonal = new Vec3(0, 1, -1).normalize();
		lookAt(player, diagonal);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL);
		lookAt(player, new Vec3(1, 1, 0).normalize());
		Vec3 look = player.getLookAngle();
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REDIRECT, 1, SurgeGravitation.DEFAULT_SNAP_DEGREES);
		Vec3 left = radiant.selfLashings().getFirst().direction();
		helper.assertTrue(Math.abs(left.dot(look)) < 0.01 && Math.abs(left.dot(diagonal)) < 0.01, "left under diagonal gravity should be square to the look and the pull, got " + left);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REMOVE_ALL);
		helper.succeed();
	}

	private static void assertLashes(GameTestHelper helper, FakePlayer player, ISpiritweb spiritweb, SurgebindingSpiritwebSubmodule radiant, Vec3 look, int turn, Vec3 expected)
	{
		lookAt(player, look);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL, turn, SurgeGravitation.DEFAULT_SNAP_DEGREES);
		Vec3 direction = radiant.selfLashings().getFirst().direction();
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.REMOVE_ALL);
		helper.assertTrue(direction.distanceTo(expected) < 0.01, "looking " + look + " with turn " + turn + " should lash " + expected + ", got " + direction);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lashingsCostPerLashingAndEndWithTheLight(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = lashingRadiant(player, radiant);

		lookUp(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.HALF);
		long before = radiant.getStormlight();
		SurgeGravitation.tickSelfLashings(spiritweb, radiant);
		long cost = (long) Math.ceil(beu(0.025 * 1.5) / SurgebindingConfigs.SERVER.HONORBLADE_EFFICIENCY.get());
		helper.assertTrue(before - radiant.getStormlight() == cost, "a lashing and a half should cost " + InvestitureUnits.format(cost) + " a tick, cost " + InvestitureUnits.format(before - radiant.getStormlight()));

		radiant.setStormlight(0);
		SurgeGravitation.tickSelfLashings(spiritweb, radiant);
		helper.assertTrue(radiant.selfLashings().isEmpty(), "running out of light should end the lashings");
		helper.assertFalse(SurgeGravitation.hasSelfLashing(player), "running out of light left our gravity behind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lettingGoOfGravitationEndsTheLashings(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		ISpiritweb spiritweb = lashingRadiant(player, radiant);

		lookUp(player);
		SurgeGravitation.lashSelf(spiritweb, SurgeGravitation.LashAction.FULL);
		spiritweb.setMode(gravitationPower(), 0);
		SurgeGravitation.tickSelfLashings(spiritweb, radiant);
		helper.assertTrue(radiant.selfLashings().isEmpty(), "turning gravitation off should end the lashings");
		helper.assertFalse(SurgeGravitation.hasSelfLashing(player), "turning gravitation off left our gravity behind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void heldLightSurvivesAHardLanding(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, STAND);
		SurgebindingSpiritwebSubmodule radiant = radiant(helper, player);
		lashingRadiant(player, radiant);
		player.setHealth(player.getMaxHealth());

		long before = radiant.getStormlight();
		LivingDamageEvent.Pre landing = new LivingDamageEvent.Pre(player, new DamageContainer(player.damageSources().fall(), 100f));
		SurgeGravitation.onLivingDamage(landing);
		helper.assertTrue(landing.getNewDamage() == player.getHealth() - 1, "a deadly landing should leave half a heart, damage is " + landing.getNewDamage());
		long cost = (long) Math.ceil(beu(5) / SurgebindingConfigs.SERVER.HONORBLADE_EFFICIENCY.get());
		helper.assertTrue(before - radiant.getStormlight() == cost, "surviving the landing should cost 5 BEU, cost " + InvestitureUnits.format(before - radiant.getStormlight()));

		//no light, no saving
		radiant.setStormlight(0);
		LivingDamageEvent.Pre unlit = new LivingDamageEvent.Pre(player, new DamageContainer(player.damageSources().fall(), 100f));
		SurgeGravitation.onLivingDamage(unlit);
		helper.assertTrue(unlit.getNewDamage() == 100f, "a landing with no light was softened to " + unlit.getNewDamage());
		helper.succeed();
	}

	private static Manifestation gravitationPower()
	{
		return SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation();
	}

	private static ISpiritweb lashingRadiant(FakePlayer player, SurgebindingSpiritwebSubmodule radiant)
	{
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		spiritweb.giveManifestation(gravitationPower(), 1);
		spiritweb.setMode(gravitationPower(), 1);
		radiant.setStormlight(beu(1000));
		return spiritweb;
	}

	private static void lookUp(FakePlayer player)
	{
		lookAt(player, new Vec3(0, 1, 0));
	}

	private static void lookNorth(FakePlayer player)
	{
		lookAt(player, new Vec3(0, 0, -1));
	}

	//yaw and pitch are in the player's own frame, so a lashed player has to turn differently to face a world direction
	private static void lookAt(FakePlayer player, Vec3 worldDirection)
	{
		Vec3 local = RotationUtil.viewWorldToPlayer(worldDirection, player);
		player.setYRot((float) Math.toDegrees(Math.atan2(-local.x, local.z)));
		player.setXRot((float) Math.toDegrees(-Math.asin(Math.clamp(local.y, -1, 1))));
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
