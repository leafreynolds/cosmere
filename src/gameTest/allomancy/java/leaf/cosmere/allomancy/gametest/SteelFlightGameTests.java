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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
		Vec3 zero = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, false, false, false, false, false, false);
		helper.assertTrue(zero.equals(Vec3.ZERO), "zero input should return Vec3.ZERO, got " + zero);

		// Facing south (yaw 0): W -> +Z, D -> -X, Space -> +Y
		Vec3 fwdSouth = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, true, false, false, false, false, false);
		assertVecClose(helper, fwdSouth, new Vec3(0, 0, 1), "W facing south");

		Vec3 rightSouth = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, false, false, false, true, false, false);
		assertVecClose(helper, rightSouth, new Vec3(-1, 0, 0), "D facing south");

		Vec3 upDownGrav = SteelFlightHelper.computeDesiredDirection(137F, Direction.DOWN, false, false, false, false, true, false);
		assertVecClose(helper, upDownGrav, new Vec3(0, 1, 0), "Space with normal gravity");

		// Inverted gravity (Direction.UP): local up points along world -Y
		Vec3 upInvertedGrav = SteelFlightHelper.computeDesiredDirection(0F, Direction.UP, false, false, false, false, true, false);
		assertVecClose(helper, upInvertedGrav, new Vec3(0, -1, 0), "Space with inverted gravity");

		// Combined W + Space normalizes to unit length
		Vec3 diag = SteelFlightHelper.computeDesiredDirection(0F, Direction.DOWN, true, false, false, false, true, false);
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

	private static void assertVecClose(GameTestHelper helper, Vec3 actual, Vec3 expected, String label)
	{
		helper.assertTrue(
				actual.distanceTo(expected) < EPS,
				label + ": expected " + expected + ", got " + actual);
	}
}
