package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.entity.bridge.BridgeEntity;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class BridgeGameTests
{
	private static final double CLOSE = 0.05;

	//a bridge is longer than its floor
	private static final int UP = 30;

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_carry", timeoutTicks = 200)
	public static void crewRidesAtTheHandlesAndTheLeaderSteers(GameTestHelper helper)
	{
		BlockPos from = new BlockPos(-6, UP, -6);
		BlockPos to = new BlockPos(12, UP, 30);
		fill(helper, from, to, Blocks.STONE);
		int deck = UP + 1;
		List<ChunkPos> chunks = holdChunks(helper, from, to);

		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(3.5, deck, 3.5));
		ServerPlayer leader = riderAt(helper, new BlockPos(3, deck, 3));
		ServerPlayer mate = riderAt(helper, new BlockPos(5, deck, 3));
		double[] startZ = new double[1];

		helper.startSequence()
				.thenWaitUntil(() -> assertTicking(helper, chunks))
				.thenExecute(() -> {
					helper.assertTrue(bridge.interact(leader, InteractionHand.MAIN_HAND).consumesAction(),
							"one player should be able to pick a bridge up");
					helper.assertTrue(leader.getVehicle() == bridge, "the carrier should be attached to the bridge");
					helper.assertTrue(Math.abs(bridge.deckLift() - BridgeEntity.CARRY_HEIGHT) < CLOSE,
							"a carried deck should be up over their head");
					helper.assertTrue(leader.position().distanceTo(bridge.position()) < CLOSE,
							"a lone carrier should stand under the middle");

					boolean soloIsSlow = SurgebindingConfigs.SERVER.BRIDGE_CARRIERS_FOR_FULL_SPEED.get() > 1;
					helper.assertTrue(bridge.crewSpeed() < BridgeEntity.RUN_SPEED == soloIsSlow,
							"one carrier should be slowed only when the config wants more hands");

					startZ[0] = bridge.getZ();
					leader.zza = 1;
				})
				.thenExecuteAfter(20, () -> {
					helper.assertTrue(bridge.getZ() - startZ[0] > 1,
							"the leader holding forward should run the bridge along, moved " + (bridge.getZ() - startZ[0]));
					helper.assertTrue(leader.position().distanceTo(bridge.position()) < CLOSE,
							"the carrier should move with the bridge");
					leader.zza = 0;

					helper.assertTrue(bridge.interact(mate, InteractionHand.MAIN_HAND).consumesAction(),
							"a second player should be able to join in");
					boolean pairIsFull = SurgebindingConfigs.SERVER.BRIDGE_CARRIERS_FOR_FULL_SPEED.get() <= 2;
					helper.assertTrue(bridge.crewSpeed() == BridgeEntity.RUN_SPEED == pairIsFull,
							"two carriers should run at full speed unless the config wants three");
				})
				.thenExecuteAfter(1, () -> {
					//a step up under the far handle
					BlockPos step = BlockPos.containing(bridge.handleFor(mate));
					helper.getLevel().setBlockAndUpdate(step, Blocks.STONE.defaultBlockState());
				})
				.thenExecuteAfter(1, () -> {
					//test riders skip their own ride tick
					bridge.positionRider(mate);
					helper.assertTrue(Math.abs(mate.getY() - (bridge.getY() + 1)) < CLOSE,
							"a carrier on higher ground should stand on it, not in it, was "
									+ (mate.getY() - bridge.getY()) + " above the leader");
					helper.assertTrue(bridge.rise() < 0, "the deck should tilt up towards the higher carrier");
					double shoulder = bridge.deckTopAt(mate.getX(), mate.getZ(), 1)
							- BridgeEntity.DECK_HEIGHT - mate.getY();
					helper.assertTrue(Math.abs(shoulder - BridgeEntity.CARRY_HEIGHT) < 0.1,
							"the deck should rest on the higher carrier's shoulders too, sat " + shoulder + " over their feet");
					//two carriers take opposite ends
					helper.assertTrue(leader.position().distanceTo(mate.position()) > 10,
							"two carriers should be spread to the ends, were "
									+ leader.position().distanceTo(mate.position()) + " apart");
					helper.assertTrue(mate.position().distanceTo(bridge.handleFor(mate)) < CLOSE,
							"the second carrier should stand at their handle");

					//a crew turns slower than one carrier
					helper.assertTrue(bridge.turnLimit() < 2,
							"two carriers should turn slowly, " + bridge.turnLimit() + " degrees a tick");

					//only the leader steers
					startZ[0] = bridge.getYRot();
					mate.xxa = 1;
					mate.zza = 1;
					leader.xxa = 1;
				})
				.thenExecuteAfter(10, () -> {
					float turned = Mth.wrapDegrees(bridge.getYRot() - (float) startZ[0]);
					helper.assertTrue(turned < -5 && turned >= -10 * bridge.turnLimit() - 1e-3,
								"the leader turning left should swing the bridge at the crew's pace, turned " + turned);
					helper.assertTrue(bridge.getDeltaMovement().horizontalDistance() < 0.05,
							"the other carrier's input shouldn't move the bridge");
					leader.xxa = 0;
					mate.xxa = 0;
					mate.zza = 0;
					leader.setShiftKeyDown(true);
					mate.setShiftKeyDown(true);
				})
				.thenExecuteAfter(2, () -> {
					helper.assertFalse(bridge.isCarried(), "crouching should set the bridge down");
					helper.assertTrue(leader.getVehicle() == null && mate.getVehicle() == null,
							"crouching carriers should let go");
					helper.assertTrue(bridge.deckLift() == 0, "a set down deck should come down off their shoulders");
					helper.assertFalse(insideDeck(bridge, leader) || insideDeck(bridge, mate),
							"a set down bridge shouldn't trap its carriers inside the deck");
					bridge.discard();
					fill(helper, from, to, Blocks.AIR);
					releaseChunks(helper, chunks);
				})
				.thenSucceed();
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_ride", timeoutTicks = 200)
	public static void somethingOnACarriedDeckRidesAlong(GameTestHelper helper)
	{
		BlockPos from = new BlockPos(-6, UP, -6);
		BlockPos to = new BlockPos(12, UP, 30);
		fill(helper, from, to, Blocks.STONE);
		int deck = UP + 1;
		List<ChunkPos> chunks = holdChunks(helper, from, to);

		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(3.5, deck, 3.5));
		ServerPlayer leader = riderAt(helper, new BlockPos(3, deck, 3));
		ArmorStand[] stand = new ArmorStand[1];
		Vec3[] spotOnDeck = new Vec3[1];
		Vec3[] bridgeFrom = new Vec3[1];

		helper.startSequence()
				.thenWaitUntil(() -> assertTicking(helper, chunks))
				.thenExecute(() -> {
					helper.assertTrue(bridge.interact(leader, InteractionHand.MAIN_HAND).consumesAction(),
							"one player should be able to pick a bridge up");
					//dropped onto the raised deck
					stand[0] = helper.spawn(EntityType.ARMOR_STAND, new Vec3(3.5, deck + 4, 8.5));
				})
				.thenExecuteAfter(20, () -> {
					helper.assertTrue(bridge.standingOn(stand[0]),
							"something dropped on a carried deck should land on it, was at "
									+ helper.relativeVec(stand[0].position()));
					spotOnDeck[0] = onDeck(bridge, stand[0]);
					bridgeFrom[0] = bridge.position();
					leader.zza = 1;
					leader.xxa = 1;
				})
				.thenExecuteAfter(20, () -> {
					leader.zza = 0;
					leader.xxa = 0;
					helper.assertTrue(bridge.standingOn(stand[0]),
							"the deck shouldn't run or turn out from under what's on it, was at "
									+ helper.relativeVec(stand[0].position()));
					helper.assertTrue(bridge.position().distanceTo(bridgeFrom[0]) > 1,
							"the leader should have run the bridge somewhere");
					double slid = onDeck(bridge, stand[0]).distanceTo(spotOnDeck[0]);
					helper.assertTrue(slid < 0.2,
							"what's on the deck should keep its spot as it runs and turns, slid " + slid);
					helper.assertTrue(stand[0].onGround(), "riding the deck should still count as standing on something");

					//jumping under the deck
					Vec3 below = bridge.position().subtract(bridge.axis().scale(3));
					ServerPlayer jumper = riderAt(helper, new BlockPos(3, deck, 3));
					jumper.setPos(below.x, bridge.getY(), below.z);
					helper.getLevel().addFreshEntity(jumper);
					jumper.move(MoverType.SELF, new Vec3(0, 0.42, 0));
					double underside = bridge.deckTopAt(jumper.getX(), jumper.getZ()) - BridgeEntity.DECK_HEIGHT;
					helper.assertTrue(jumper.getBoundingBox().maxY <= Math.max(underside, bridge.getY() + jumper.getBbHeight()) + 1e-3,
							"jumping under a carried deck should bump into it, head reached "
									+ (jumper.getBoundingBox().maxY - underside) + " past its underside");
					jumper.discard();

					//set down with something on it
					spotOnDeck[0] = onDeck(bridge, stand[0]);
					leader.stopRiding();
				})
				.thenExecuteAfter(3, () -> {
					helper.assertTrue(bridge.standingOn(stand[0]),
							"a deck set down shouldn't drop what's on it through, was "
									+ (stand[0].getY() - bridge.getY()) + " over the bridge");
					double slid = onDeck(bridge, stand[0]).distanceTo(spotOnDeck[0]);
					helper.assertTrue(slid < 0.2, "setting the deck down shouldn't shift what's on it, slid " + slid);

					//slid along with something on it
					Vec3 beside = bridge.position().add(bridge.axis().yRot(Mth.HALF_PI).scale(4));
					FakePlayer puller = TestPlayers.standingAt(helper, BlockPos.ZERO);
					puller.moveTo(beside.x, bridge.getY(), beside.z, 0, 0);
					spotOnDeck[0] = onDeck(bridge, stand[0]);
					bridgeFrom[0] = bridge.position();
					helper.assertTrue(bridge.pull(puller), "a resting bridge should slide");
				})
				.thenExecuteAfter(2, () -> {
					helper.assertTrue(bridge.position().distanceTo(bridgeFrom[0]) > BridgeEntity.PUSH_STEP / 2,
							"the pull should have moved the bridge");
					helper.assertTrue(bridge.standingOn(stand[0]),
							"sliding the deck shouldn't slide it out from under what's on it");
					double slid = onDeck(bridge, stand[0]).distanceTo(spotOnDeck[0]);
					helper.assertTrue(slid < 0.2, "what's on a sliding deck should move with it, slid " + slid);
					stand[0].discard();
					bridge.discard();
					fill(helper, from, to, Blocks.AIR);
					releaseChunks(helper, chunks);
				})
				.thenSucceed();
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_span", timeoutTicks = 200)
	public static void bridgeSlidesAcrossAGapAndHoldsWeight(GameTestHelper helper)
	{
		//two ledges, six block gap
		int ledge = UP;
		BlockPos nearFrom = new BlockPos(0, ledge, 0);
		BlockPos nearTo = new BlockPos(4, ledge, 11);
		BlockPos farFrom = new BlockPos(0, ledge, 18);
		BlockPos farTo = new BlockPos(4, ledge, 23);
		fill(helper, nearFrom, nearTo, Blocks.STONE);
		fill(helper, farFrom, farTo, Blocks.STONE);
		ArmorStand[] stand = new ArmorStand[1];

		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(2.5, ledge + 1, 7));
		FakePlayer pusher = TestPlayers.standingAt(helper, new BlockPos(2, ledge + 1, 1));
		pusher.setShiftKeyDown(true);
		double deck = helper.absoluteVec(new Vec3(0, ledge + 1, 0)).y;
		List<ChunkPos> chunks = holdChunks(helper, nearFrom, farTo);

		helper.startSequence()
				.thenWaitUntil(() -> assertTicking(helper, chunks))
				.thenExecuteAfter(5, () -> {
					helper.assertTrue(bridge.resting(), "a bridge laid on a ledge should rest on it");
					Vec3 onDeck = helper.absoluteVec(new Vec3(2.5, ledge + 1 + BridgeEntity.DECK_HEIGHT, 8));
					FakePlayer rider = TestPlayers.standingAt(helper, new BlockPos(2, ledge + 1, 8));
					rider.moveTo(onDeck.x, onDeck.y, onDeck.z, 0, 0);
					rider.setShiftKeyDown(true);
					Vec3 before = bridge.position();
					bridge.interact(rider, InteractionHand.MAIN_HAND);
					helper.assertTrue(bridge.position().equals(before),
							"someone standing on the bridge shouldn't be able to push it");
					double startZ = helper.relativeVec(bridge.position()).z;
					helper.assertTrue(bridge.skipAttackInteraction(pusher),
							"a crouching hit should pull the bridge, not break it");
					helper.assertTrue(Math.abs(startZ - BridgeEntity.PUSH_STEP - helper.relativeVec(bridge.position()).z) < CLOSE,
							"a pull should slide the bridge back towards the player");

					//front end over the far ledge
					for (int push = 0; push < 15; push++)
					{
						helper.assertTrue(bridge.interact(pusher, InteractionHand.MAIN_HAND).consumesAction(),
								"a crouching player should be able to slide the bridge");
					}
					helper.assertTrue(Math.abs(helper.relativeVec(bridge.position()).z - 14) < CLOSE,
							"each push should slide it half a block the way the player looks");
				})
				.thenExecuteAfter(20, () -> {
					helper.assertTrue(Math.abs(bridge.getY() - deck) < CLOSE,
							"a bridge across the gap shouldn't fall in, was at " + bridge.getY());
					ServerPlayer climber = riderAt(helper, new BlockPos(2, ledge + 1, 14));
					helper.assertFalse(bridge.interact(climber, InteractionHand.MAIN_HAND).consumesAction()
									|| bridge.isCarried(),
							"nobody should pick up a bridge with open air under the middle");
					stand[0] = helper.spawn(EntityType.ARMOR_STAND, new Vec3(2.5, ledge + 3, 15));
				})
				.thenExecuteAfter(30, () -> {
					double expected = deck + BridgeEntity.DECK_HEIGHT;
					helper.assertTrue(Math.abs(stand[0].getY() - expected) < CLOSE,
							"something over the gap should stand on the deck, was at " + stand[0].getY());
					stand[0].discard();
					bridge.discard();
					fill(helper, nearFrom, nearTo, Blocks.AIR);
					fill(helper, farFrom, farTo, Blocks.AIR);
					releaseChunks(helper, chunks);
				})
				.thenSucceed();
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_up", timeoutTicks = 400)
	public static void bridgeTiltsUpOntoAHigherLedge(GameTestHelper helper)
	{
		tiltsOntoTheFarLedge(helper, 2, 14);
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_down", timeoutTicks = 400)
	public static void bridgeTiltsDownOntoALowerLedge(GameTestHelper helper)
	{
		//only its end on the high ledge
		tiltsOntoTheFarLedge(helper, -2, 18);
	}

	private static void tiltsOntoTheFarLedge(GameTestHelper helper, int farRise, int pushes)
	{
		int ledge = UP;
		BlockPos nearFrom = new BlockPos(0, ledge, 0);
		BlockPos nearTo = new BlockPos(4, ledge, 11);
		BlockPos farFrom = new BlockPos(0, ledge + farRise, 18);
		BlockPos farTo = new BlockPos(4, ledge + farRise, 23);
		fill(helper, nearFrom, nearTo, Blocks.STONE);
		fill(helper, farFrom, farTo, Blocks.STONE);
		List<ChunkPos> chunks = holdChunks(helper, new BlockPos(0, ledge, 0), farTo);

		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(2.5, ledge + 1, 7));
		FakePlayer pusher = TestPlayers.standingAt(helper, new BlockPos(2, ledge + 1, 1));
		pusher.setShiftKeyDown(true);
		double near = helper.absoluteVec(new Vec3(0, ledge + 1, 0)).y;
		ArmorStand[] stand = new ArmorStand[1];
		ServerPlayer[] walker = new ServerPlayer[1];
		double[] furthest = new double[1];
		double[] offSlope = new double[1];
		double[] slowest = {Double.POSITIVE_INFINITY};

		helper.startSequence()
				.thenWaitUntil(() -> assertTicking(helper, chunks))
				.thenExecuteAfter(5, () -> {
					for (int push = 0; push < pushes; push++)
					{
						helper.assertTrue(bridge.interact(pusher, InteractionHand.MAIN_HAND).consumesAction(),
								"a crouching player should be able to slide the bridge");
					}
				})
				.thenExecuteAfter(20, () -> {
					helper.assertTrue(Math.signum(bridge.rise()) == Math.signum(farRise),
							"the deck should slope towards the far ledge, climbs " + bridge.rise() + " per block");
					helper.assertTrue(restsAt(bridge, near) && restsAt(bridge, near + farRise),
							"the deck should rest on both ledges");
					stand[0] = helper.spawn(EntityType.ARMOR_STAND, new Vec3(2.5, ledge + 5, 15));
				})
				.thenExecuteAfter(30, () -> {
					helper.assertTrue(stand[0].getY() > near + Math.min(0, farRise) && stand[0].getY() < near + Math.max(0, farRise) + 1,
							"something over the gap should stand on the sloped deck, was at " + stand[0].getY());
					helper.assertTrue(bridge.standingOn(stand[0]), "the stand should be on the deck, not in the gap");
					stand[0].discard();
					//in the level for the step boost
					walker[0] = riderAt(helper, new BlockPos(2, ledge + 1, 5));
					helper.getLevel().addFreshEntity(walker[0]);
				})
				//walks the whole deck onto the far ledge
				.thenExecuteFor(90, () -> {
					double wasAt = walker[0].getZ();
					walker[0].move(MoverType.SELF, new Vec3(0, -0.1, 0.2));
					furthest[0] = Math.max(furthest[0], helper.relativeVec(walker[0].position()).z);
					slowest[0] = Math.min(slowest[0], strideOnBridge(helper, walker[0], walker[0].getZ() - wasAt));
					//feet ride the slope, not row steps
					double fromMiddle = helper.relativeVec(walker[0].position()).z - helper.relativeVec(bridge.position()).z;
					if (Math.abs(fromMiddle) < 3)
					{
						double top = bridge.deckTopAt(walker[0].getX(), walker[0].getZ());
						offSlope[0] = Math.max(offSlope[0], Math.abs(walker[0].getY() - top));
					}
				})
				.thenExecute(() -> {
					helper.assertTrue(furthest[0] > 22,
							"a player should walk across the sloped deck, got stuck at z " + furthest[0]);
					helper.assertTrue(offSlope[0] < 0.05,
							"feet should follow the slope smoothly, strayed " + offSlope[0]);
					helper.assertTrue(slowest[0] > 0.19,
							"nothing on the deck or its ends should hold a walker back, slowed to " + slowest[0]);
					furthest[0] = Double.POSITIVE_INFINITY;
					slowest[0] = Double.POSITIVE_INFINITY;
				})
				//and back again from the far side
				.thenExecuteFor(95, () -> {
					double wasAt = walker[0].getZ();
					walker[0].move(MoverType.SELF, new Vec3(0, -0.1, -0.2));
					furthest[0] = Math.min(furthest[0], helper.relativeVec(walker[0].position()).z);
					slowest[0] = Math.min(slowest[0], strideOnBridge(helper, walker[0], wasAt - walker[0].getZ()));
				})
				.thenExecute(() -> {
					helper.assertTrue(furthest[0] < 6,
							"a player should walk back across the sloped deck, got stuck at z " + furthest[0]);
					helper.assertTrue(slowest[0] > 0.19,
							"walking off either end shouldn't catch on it, slowed to " + slowest[0]);
					walker[0].discard();
					bridge.discard();
					fill(helper, nearFrom, nearTo, Blocks.AIR);
					fill(helper, farFrom, farTo, Blocks.AIR);
					releaseChunks(helper, chunks);
				})
				.thenSucceed();
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_reach")
	public static void pickingUpFromPastTheEndKeepsHold(GameTestHelper helper)
	{
		BlockPos from = new BlockPos(-4, UP, -10);
		BlockPos to = new BlockPos(10, UP, 10);
		fill(helper, from, to, Blocks.STONE);
		int deck = UP + 1;

		//three blocks past the far end
		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(3.5, deck, 7));
		ServerPlayer player = riderAt(helper, new BlockPos(3, deck, -3));
		List<ChunkPos> chunks = holdChunks(helper, from, to);

		helper.startSequence()
				.thenWaitUntil(() -> assertTicking(helper, chunks))
				.thenExecuteAfter(2, () -> {
					helper.assertTrue(bridge.interact(player, InteractionHand.MAIN_HAND).consumesAction(),
							"the player should pick the bridge up");
				})
				.thenExecuteAfter(5, () -> {
					helper.assertTrue(bridge.isCarriedBy(player),
							"picking up from past the end shouldn't let go straight away");
					helper.assertTrue(player.position().distanceTo(bridge.position()) < CLOSE,
							"a lone carrier should be brought under the middle");
					bridge.discard();
					fill(helper, from, to, Blocks.AIR);
					releaseChunks(helper, chunks);
				})
				.thenSucceed();
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_three")
	public static void threeCarriersSpreadOutAndRespreadWhenOneLeaves(GameTestHelper helper)
	{
		BlockPos from = new BlockPos(-6, UP, -6);
		BlockPos to = new BlockPos(12, UP, 12);
		fill(helper, from, to, Blocks.STONE);
		int deck = UP + 1;
		List<ChunkPos> chunks = holdChunks(helper, from, to);

		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(3.5, deck, 3.5));
		List<ServerPlayer> crew = List.of(
				riderAt(helper, new BlockPos(2, deck, 2)),
				riderAt(helper, new BlockPos(4, deck, 3)),
				riderAt(helper, new BlockPos(3, deck, 5)));

		helper.startSequence()
				.thenWaitUntil(() -> assertTicking(helper, chunks))
				.thenExecute(() -> {
					for (ServerPlayer carrier : crew)
					{
						helper.assertTrue(bridge.interact(carrier, InteractionHand.MAIN_HAND).consumesAction(),
								"each of three players should be able to take hold");
					}
					helper.assertFalse(bridge.interact(
									TestPlayers.standingAt(helper, new BlockPos(3, deck, 3)),
									InteractionHand.MAIN_HAND).consumesAction(),
							"a fourth player shouldn't find a handle");
				})
				.thenExecuteAfter(2, () -> {
					//three carriers spread out
					for (int i = 0; i < crew.size(); i++)
					{
						for (int j = i + 1; j < crew.size(); j++)
						{
							double apart = crew.get(i).position().distanceTo(crew.get(j).position());
							helper.assertTrue(apart > 4, "carriers " + i + " and " + j + " stand " + apart + " apart");
						}
					}
					crew.get(1).setShiftKeyDown(true);
				})
				.thenExecuteAfter(2, () -> {
					helper.assertTrue(crew.get(1).getVehicle() == null, "a crouching carrier should let go");
					helper.assertTrue(bridge.isCarriedBy(crew.get(0)) && bridge.isCarriedBy(crew.get(2)),
							"the rest should keep carrying");
					double apart = crew.get(0).position().distanceTo(crew.get(2).position());
					helper.assertTrue(apart > 10, "the two left should spread to the ends, stand " + apart + " apart");
					bridge.discard();
					fill(helper, from, to, Blocks.AIR);
					releaseChunks(helper, chunks);
				})
				.thenSucceed();
	}

	//alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "bridge_fall")
	public static void bridgeWithNothingUnderItFalls(GameTestHelper helper)
	{
		BlockPos from = new BlockPos(-4, UP, -4);
		BlockPos to = new BlockPos(10, UP, 10);
		fill(helper, from, to, Blocks.STONE);
		BridgeEntity bridge = helper.spawn(SurgebindingEntityTypes.BRIDGE.get(), new Vec3(3.5, UP + 5, 3.5));
		double landed = helper.absoluteVec(new Vec3(0, UP + 1, 0)).y;
		helper.succeedWhen(() -> {
			helper.assertTrue(Math.abs(bridge.getY() - landed) < CLOSE, "the bridge should fall onto the stone");
			helper.assertTrue(bridge.resting(), "the bridge should land");
			bridge.discard();
			fill(helper, from, to, Blocks.AIR);
		});
	}

	//test areas only keep their own floor ticking
	private static List<ChunkPos> holdChunks(GameTestHelper helper, BlockPos from, BlockPos to)
	{
		ChunkPos a = new ChunkPos(helper.absolutePos(from));
		ChunkPos b = new ChunkPos(helper.absolutePos(to));
		List<ChunkPos> chunks = new ArrayList<>();
		for (int x = Math.min(a.x, b.x); x <= Math.max(a.x, b.x); x++)
		{
			for (int z = Math.min(a.z, b.z); z <= Math.max(a.z, b.z); z++)
			{
				helper.getLevel().setChunkForced(x, z, true);
				chunks.add(new ChunkPos(x, z));
			}
		}
		return chunks;
	}

	private static void assertTicking(GameTestHelper helper, List<ChunkPos> chunks)
	{
		for (ChunkPos chunk : chunks)
		{
			helper.assertTrue(helper.getLevel().isPositionEntityTicking(chunk.getWorldPosition()),
					"waiting for " + chunk + " to tick");
		}
	}

	private static void releaseChunks(GameTestHelper helper, List<ChunkPos> chunks)
	{
		for (ChunkPos chunk : chunks)
		{
			helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
		}
	}

	//fake players refuse to ride
	private static ServerPlayer riderAt(GameTestHelper helper, BlockPos relative)
	{
		FakePlayer donor = TestPlayers.standingAt(helper, relative);
		ServerPlayer rider = new ServerPlayer(
				helper.getLevel().getServer(),
				helper.getLevel(),
				new GameProfile(UUID.randomUUID(), "cosmere_rider"),
				ClientInformation.createDefault())
		{
			@Override
			public void tick()
			{
			}

			@Override
			public boolean isFakePlayer()
			{
				return true;
			}
		};
		rider.connection = donor.connection;
		rider.moveTo(donor.getX(), donor.getY(), donor.getZ(), 0, 0);
		return rider;
	}

	private static boolean restsAt(BridgeEntity bridge, double height)
	{
		for (var segment : bridge.getSegments())
		{
			if (Math.abs(segment.getBoundingBox().minY - height) < CLOSE)
			{
				return true;
			}
		}
		return false;
	}

	private static boolean insideDeck(BridgeEntity bridge, Player player)
	{
		double top = bridge.getY() + BridgeEntity.DECK_HEIGHT;
		for (var segment : bridge.getSegments())
		{
			if (segment.getBoundingBox().intersects(player.getBoundingBox()) && player.getY() < top - CLOSE)
			{
				return true;
			}
		}
		return false;
	}

	private static void fill(GameTestHelper helper, BlockPos from, BlockPos to, Block block)
	{
		for (BlockPos pos : BlockPos.betweenClosed(from, to))
		{
			helper.setBlock(pos, block);
		}
	}

	//stride on the deck only
	private static double strideOnBridge(GameTestHelper helper, ServerPlayer walker, double stride)
	{
		double z = helper.relativeVec(walker.position()).z;
		return z > 6 && z < 22 ? stride : Double.POSITIVE_INFINITY;
	}

	//position in the deck's frame
	private static Vec3 onDeck(BridgeEntity bridge, Entity entity)
	{
		Vec3 along = bridge.axis();
		Vec3 offset = entity.position().subtract(bridge.position());
		return new Vec3(offset.x * along.x + offset.z * along.z, 0, offset.x * -along.z + offset.z * along.x);
	}
}
