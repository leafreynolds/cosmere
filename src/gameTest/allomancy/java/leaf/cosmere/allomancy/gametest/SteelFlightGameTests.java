/*
 * File created ~ 23 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.gametest;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import leaf.cosmere.allomancy.client.metalScanning.ScanResult;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.AllomancySpiritwebSubmodule;
import leaf.cosmere.allomancy.common.entities.CoinProjectile;
import leaf.cosmere.allomancy.common.manifestation.AllomancyIronSteel;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.allomancy.common.utils.SteelFlightHelper;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registry.ItemsRegistry;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class SteelFlightGameTests
{
	private static final double EPS = 1.0E-4D;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void desiredDirectionUsesYawAndGravity(GameTestHelper helper)
	{
		// Zero input produces zero vector
		Vec3 zero = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, false, false, false, false, false);
		helper.assertTrue(zero.equals(Vec3.ZERO), "zero input should return Vec3.ZERO, got " + zero);

		// Facing south (yaw 0): W -> +Z, D -> -X, Space -> +Y
		Vec3 fwdSouth = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, true, false, false, false, false);
		assertVecClose(helper, fwdSouth, new Vec3(0, 0, 1), "W facing south");

		Vec3 rightSouth = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, false, false, false, true, false);
		assertVecClose(helper, rightSouth, new Vec3(-1, 0, 0), "D facing south");

		Vec3 upDownGrav = SteelFlightHelper.computeDesiredDirection(137F, Direction.DOWN, false, false, false, false, true);
		assertVecClose(helper, upDownGrav, new Vec3(0, 1, 0), "Space with normal gravity");

		// Inverted gravity (Direction.UP): local up points along world -Y
		Vec3 upInvertedGrav = SteelFlightHelper.computeDesiredDirection(0F, Direction.UP, false, false, false, false, true);
		assertVecClose(helper, upInvertedGrav, new Vec3(0, -1, 0), "Space with inverted gravity");

		// Combined W + Space normalizes to unit length
		Vec3 diag = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, true, false, false, false, true);
		helper.assertTrue(Math.abs(diag.length() - 1.0D) < EPS, "combined desired vector must be unit length, got " + diag.length());
		assertVecClose(helper, diag, new Vec3(0, Math.sqrt(0.5D), Math.sqrt(0.5D)), "W+Space facing south");

		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void coneInclusionChecksOppositeDirectionAngleAndRange(GameTestHelper helper)
	{
		Vec3 player = new Vec3(0, 10, 0);
		Vec3 desiredUp = new Vec3(0, 1, 0);
		double cos45 = SteelFlightHelper.cosConeHalfAngle(45.0D);

		// Directly below within range -> inside cone
		helper.assertTrue(
				SteelFlightHelper.isInPushCone(player, new Vec3(0, 5, 0), desiredUp, 10.0D, cos45),
				"anchor directly opposite desiredDir should be in cone");

		// 30 degrees off axis below -> inside 45 deg cone
		helper.assertTrue(
				SteelFlightHelper.isInPushCone(player, new Vec3(2.5, 5, 0), desiredUp, 10.0D, cos45),
				"anchor 26.5 deg off cone axis should be in 45 deg cone");

		// 60 degrees off axis -> outside 45 deg cone
		helper.assertFalse(
				SteelFlightHelper.isInPushCone(player, new Vec3(6, 7, 0), desiredUp, 10.0D, cos45),
				"anchor outside cone half-angle should be excluded");

		// Above player (same side as desiredDir) -> outside cone
		helper.assertFalse(
				SteelFlightHelper.isInPushCone(player, new Vec3(0, 15, 0), desiredUp, 10.0D, cos45),
				"anchor in front of desiredDir should be excluded");

		// Directly below but beyond range -> outside cone
		helper.assertFalse(
				SteelFlightHelper.isInPushCone(player, new Vec3(0, -2, 0), desiredUp, 10.0D, cos45),
				"anchor beyond range should be excluded");

		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void thrustBehaviorByAnchorCount(GameTestHelper helper)
	{
		Vec3 player = new Vec3(0, 10, 0);
		Vec3 desiredUp = new Vec3(0, 1, 0);
		double range = 10.0D;

		// 0 anchors -> no thrust
		Vec3 zeroThrust = SteelFlightHelper.computeThrustDirection(player, desiredUp, Direction.DOWN, List.of(), range);
		helper.assertTrue(zeroThrust.equals(Vec3.ZERO), "0 anchors must yield zero thrust");

		// 1 anchor within 0.5-block horizontal deadzone -> snaps straight upward with zero sideways drift
		Vec3 deadzoneThrust = SteelFlightHelper.computeThrustDirection(player, desiredUp, Direction.DOWN, List.of(new Vec3(0.3, 5, -0.2)), range);
		assertVecClose(helper, deadzoneThrust, desiredUp, "1 anchor inside 0.5-block straight-up deadzone");

		// 1 off-axis anchor outside deadzone -> uneven off-axis unit push direction away from anchor
		Vec3 singleThrust = SteelFlightHelper.computeThrustDirection(player, desiredUp, Direction.DOWN, List.of(new Vec3(3, 5, 0)), range);
		helper.assertTrue(singleThrust.x < -0.1D && singleThrust.y > 0.0D,
				"1 anchor at +X below should push unevenly toward -X and +Y, got " + singleThrust);
		helper.assertTrue(Math.abs(singleThrust.length() - 1.0D) < EPS, "1 anchor thrust direction should be unit length");

		// 2 symmetric anchors -> aligned straight upward
		Vec3 twoSymThrust = SteelFlightHelper.computeThrustDirection(
				player,
				desiredUp,
				Direction.DOWN,
				List.of(new Vec3(3, 5, 0), new Vec3(-3, 5, 0)),
				range);
		assertVecClose(helper, twoSymThrust, desiredUp, "2 symmetric anchors cancel sideways drift");

		// 2 anchors: close centered anchor strongly dominates a distant off-axis anchor via distance falloff
		Vec3 closeVsFar = SteelFlightHelper.computeThrustDirection(
				player,
				desiredUp,
				Direction.DOWN,
				List.of(new Vec3(0, 8, 0), new Vec3(6, 3, 0)),
				range);
		helper.assertTrue(closeVsFar.y > 0.99D && Math.abs(closeVsFar.x) < 0.1D,
				"close centered anchor should dominate distant off-axis anchor, got " + closeVsFar);

		// 2 asymmetric anchors -> off-axis combined direction
		Vec3 twoAsymThrust = SteelFlightHelper.computeThrustDirection(
				player,
				desiredUp,
				Direction.DOWN,
				List.of(new Vec3(3, 5, 0), new Vec3(2, 5, 0)),
				range);
		helper.assertTrue(twoAsymThrust.x < -0.1D && twoAsymThrust.y > 0.0D,
				"2 asymmetric anchors on +X should drift toward -X and +Y, got " + twoAsymThrust);

		// 3+ anchors even all on one side of cone -> clean thrust strictly along desiredDir
		Vec3 threeThrust = SteelFlightHelper.computeThrustDirection(
				player,
				desiredUp,
				Direction.DOWN,
				List.of(new Vec3(3, 5, 0), new Vec3(2.5, 5, 1), new Vec3(2.5, 5, -1)),
				range);
		assertVecClose(helper, threeThrust, desiredUp, "3+ anchors clean thrust");

		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void scanResultPrunesMergedClustersToOneAnchor(GameTestHelper helper)
	{
		// Add two separate blocks then a bridge block that merges them into one cluster
		ScanResult scan = new ScanResult();
		scan.addBlock(new BlockPos(0, 0, 0), null);
		scan.addBlock(new BlockPos(2, 0, 0), null);
		scan.addBlock(new BlockPos(1, 0, 0), null);
		scan.finalizeClusters();

		helper.assertTrue(scan.clusterResults.size() == 1,
				"merged adjacent blocks should finalize to 1 root cluster, got " + scan.clusterResults.size());
		helper.assertTrue(scan.clusterResults.get(0).getBlocks().size() == 3,
				"single root cluster should contain all 3 blocks, got " + scan.clusterResults.get(0).getBlocks().size());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void serverFlightRequiresPushKeyAndAcceptsAirborneCoins(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, new BlockPos(3, 3, 3));
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		AllomancyIronSteel steel = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.STEEL).get();
		AllomancySpiritwebSubmodule allo = AllomancySpiritwebSubmodule.getSubmodule(spiritweb);

		spiritweb.giveManifestation(steel, 9);
		allo.adjustIngestedMetal(Metals.MetalType.STEEL, 500, true);
		spiritweb.setMode(steel, 1);

		Vec3 center = player.getBoundingBox().getCenter();

		// Spawn an airborne CoinProjectile below the player and a dropped metal ItemEntity
		ItemStack coinStack = new ItemStack(ItemsRegistry.METAL_NUGGETS.get(Metals.MetalType.COPPER).asItem());
		CoinProjectile coin = new CoinProjectile(helper.getLevel(), player, coinStack, null);
		coin.setPos(center.x, center.y - 3.0D, center.z);
		helper.getLevel().addFreshEntity(coin);

		ItemEntity droppedMetal = new ItemEntity(helper.getLevel(), center.x, center.y - 2.0D, center.z, new ItemStack(Items.IRON_NUGGET));
		helper.getLevel().addFreshEntity(droppedMetal);

		helper.assertTrue(SteelFlightHelper.isFlightAnchorEntity(coin), "airborne CoinProjectile must count as a flight anchor");
		helper.assertFalse(SteelFlightHelper.isFlightAnchorEntity(droppedMetal), "dropped ItemEntity should not count as a flight anchor");

		// Flight active, push NOT held -> no acceleration
		GravityChangerAPI.setWorldVelocity(player, Vec3.ZERO);
		allo.setSteelFlightState(
				true,
				false,
				new Vec3(0, 1, 0),
				List.of(center.add(1, -3, 0), center.add(-1, -3, 0)),
				List.of(coin.getId()),
				3);
		steel.applyEffectTick(spiritweb);
		assertVecClose(helper, GravityChangerAPI.getWorldVelocity(player), Vec3.ZERO, "velocity when push is not pressed");

		// Flight active, push HELD with 2 block anchors + 1 airborne coin = 3 anchors -> clean upward acceleration
		allo.setSteelFlightState(
				true,
				true,
				new Vec3(0, 1, 0),
				List.of(center.add(1.5, -3, 0), center.add(1.0, -3, 1.0)),
				List.of(coin.getId()),
				3);
		steel.applyEffectTick(spiritweb);
		Vec3 vel = GravityChangerAPI.getWorldVelocity(player);
		helper.assertTrue(Math.abs(vel.x) < EPS && Math.abs(vel.z) < EPS && vel.y > 0.15D,
				"3 anchors (2 blocks + 1 airborne coin) should accelerate cleanly upward, got " + vel);

		coin.discard();
		droppedMetal.discard();
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void flightCoinDropBalancesPushDirection(GameTestHelper helper)
	{
		Vec3 playerPos = new Vec3(0, 10, 0);
		Vec3 desiredUp = new Vec3(0, 1, 0);
		double range = 10.0D;
		double cos45 = SteelFlightHelper.cosConeHalfAngle(45.0D);

		// 0 anchors -> drops directly opposite desiredDir
		Vec3 zeroDrop = SteelFlightHelper.computeBalancingCoinDropDirection(playerPos, desiredUp, Direction.DOWN, List.of(), range, cos45);
		assertVecClose(helper, zeroDrop, new Vec3(0, -1, 0), "0 anchors drops straight down");

		// 3 anchors -> already stable, drops directly opposite desiredDir
		Vec3 threeDrop = SteelFlightHelper.computeBalancingCoinDropDirection(
				playerPos,
				desiredUp,
				Direction.DOWN,
				List.of(new Vec3(3, 5, 0), new Vec3(2.5, 5, 1), new Vec3(2.5, 5, -1)),
				range,
				cos45);
		assertVecClose(helper, threeDrop, new Vec3(0, -1, 0), "3 anchors drops straight down");

		// 1 off-axis anchor on +X -> drops on -X side inside the cone, balancing combined push onto desiredUp
		Vec3 anchorRight = new Vec3(3, 5, 0);
		Vec3 balancingDrop = SteelFlightHelper.computeBalancingCoinDropDirection(
				playerPos,
				desiredUp,
				Direction.DOWN,
				List.of(anchorRight),
				range,
				cos45);
		helper.assertTrue(balancingDrop.x < -0.1D && balancingDrop.y < 0.0D,
				"anchor on +X should drop coin toward -X and -Y, got " + balancingDrop);
		Vec3 coinPos = playerPos.add(balancingDrop.scale(SteelFlightHelper.COIN_BALANCE_REFERENCE_DISTANCE));
		helper.assertTrue(SteelFlightHelper.isInPushCone(playerPos, coinPos, desiredUp, range, cos45),
				"balancing coin drop must stay inside push cone");
		Vec3 balancedThrust = SteelFlightHelper.computeThrustDirection(
				playerPos,
				desiredUp,
				Direction.DOWN,
				List.of(anchorRight, coinPos),
				range);
		assertVecClose(helper, balancedThrust, desiredUp, "existing anchor + balancing coin push along desiredUp");

		// Server-side CoinPouchItem: crouching doesn't open menu in steelflight, and shoot drops 1 coin along dropDir
		FakePlayer player = TestPlayers.standingAt(helper, new BlockPos(3, 4, 3));
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		AllomancyIronSteel steel = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.STEEL).get();
		AllomancySpiritwebSubmodule allo = AllomancySpiritwebSubmodule.getSubmodule(spiritweb);

		spiritweb.giveManifestation(steel, 9);
		allo.adjustIngestedMetal(Metals.MetalType.STEEL, 500, true);
		spiritweb.setMode(steel, 1);
		allo.setSteelFlightState(true, true, desiredUp, List.of(), List.of(), 1);

		ItemStack pouch = new ItemStack(AllomancyItems.COIN_POUCH.get());
		IItemHandlerModifiable inv = (IItemHandlerModifiable) pouch.getCapability(Capabilities.ItemHandler.ITEM);
		helper.assertTrue(inv != null, "coin pouch should expose item handler capability");
		inv.insertItem(0, new ItemStack(ItemsRegistry.METAL_NUGGETS.get(Metals.MetalType.COPPER).asItem(), 3), false);
		player.setItemInHand(InteractionHand.MAIN_HAND, pouch);

		player.setShiftKeyDown(true);
		AllomancyItems.COIN_POUCH.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(player.containerMenu == player.inventoryMenu,
				"crouching use of coin pouch during steelflight should not open pouch menu");

		Vec3 center = player.getBoundingBox().getCenter();
		AllomancyItems.COIN_POUCH.get().shoot(player, pouch, true, balancingDrop);

		List<CoinProjectile> spawned = helper.getLevel().getEntitiesOfClass(
				CoinProjectile.class,
				new AABB(center.add(-4, -4, -4), center.add(4, 4, 4)));
		helper.assertTrue(spawned.size() == 1, "expected 1 dropped coin, found " + spawned.size());
		Vec3 coinDir = spawned.get(0).getDeltaMovement().normalize();
		assertVecClose(helper, coinDir, balancingDrop.normalize(), "dropped coin travels along balancing direction");
		spawned.get(0).discard();
		helper.assertTrue(inv.getStackInSlot(0).getCount() == 2,
				"expected 2 nuggets remaining after firing 1 of 3, found " + inv.getStackInSlot(0).getCount());

		helper.succeed();
	}

	private static void assertVecClose(GameTestHelper helper, Vec3 actual, Vec3 expected, String label)
	{
		helper.assertTrue(
				actual.distanceTo(expected) < EPS,
				label + ": expected " + expected + ", got " + actual);
	}
}
