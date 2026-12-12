package leaf.cosmere.sandmastery.gametest;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.entities.SandDecoyEntity;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.manifestation.MasteryCushion;
import leaf.cosmere.sandmastery.common.network.packets.SetBuildGuideMessage;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.utils.BuildGuide;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(Sandmastery.MODID)
@PrefixGameTestTemplate(false)
public class SandmasteryPowerGameTests
{
	private static SandmasterySpiritwebSubmodule ribbons(FakePlayer player)
	{
		return SandmasterySpiritwebSubmodule.get(SpiritwebCapability.get(player).orElseThrow());
	}

	//one server tick of the master's powers, with the keys held as given
	private static void tick(FakePlayer player, int keys)
	{
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		player.tickCount++;
		ribbons(spiritweb).updateFlags(keys);
		ribbons(spiritweb).tickServer(spiritweb);
	}

	private static SandmasterySpiritwebSubmodule ribbons(ISpiritweb spiritweb)
	{
		return SandmasterySpiritwebSubmodule.get(spiritweb);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void boosterSplitsLeftoverToLastUsed(GameTestHelper helper)
	{
		helper.assertTrue(RibbonRules.boostShare(3, 2, true) == 2, "the last used power should get the leftover ribbon");
		helper.assertTrue(RibbonRules.boostShare(3, 2, false) == 1, "the other power should get an even share");
		helper.assertTrue(RibbonRules.boostShare(0, 2, true) == 0, "boosted with an empty reserve");
		helper.assertTrue(RibbonRules.boostShare(3, 0, true) == 0, "boosted with no powers in use");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void workingPowersLeaveTheField(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 4);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 1, 4);
		ribbons.allocate(Taldain.Mastery.ELEVATE.ordinal(), 3, 4);
		helper.assertTrue(ribbons.fieldCount() == 0, "ribbons with no sand in them shouldn't guard");
		ribbons.setRibbonCharge(SandmasterySpiritwebSubmodule.chargeCapacity(4));
		helper.assertTrue(ribbons.fieldCount() == 4, "idle allocated ribbons should guard with the reserve");

		ribbons.updateFlags(SandmasteryConstants.ELEVATE_HOTKEY_FLAG);
		ribbons.tickServer(spiritweb);
		helper.assertTrue(ribbons.isInUse(Taldain.Mastery.ELEVATE), "holding elevate didn't put it in use");
		helper.assertTrue(ribbons.fieldCount() == 1, "elevate's ribbons should leave the field while lifting, field is " + ribbons.fieldCount());

		ribbons.updateFlags(SandmasteryConstants.ELEVATE_HOTKEY_FLAG | SandmasteryConstants.BOOST_HOTKEY_FLAG);
		ribbons.tickServer(spiritweb);
		helper.assertTrue(ribbons.fieldCount() == 0, "boosting should pull the reserve out of the field");
		helper.assertTrue(ribbons.ribbonsFor(Taldain.Mastery.ELEVATE) == 4, "boosting should give elevate the reserve ribbon");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 400)
	public static void fizzledRibbonsReform(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 2);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 2, 2);
		ribbons.setRibbonCharge(SandmasterySpiritwebSubmodule.chargeCapacity(2));
		ribbons.fizzle(player, player.position());
		helper.assertTrue(ribbons.fieldCount() == 1, "a fizzled ribbon still guards");

		helper.runAfterDelay(SandmasteryConfigs.SERVER.FIZZLE_REFORM_TICKS.get() + 1, () ->
		{
			ribbons.tickServer(spiritweb);
			helper.assertTrue(ribbons.getFizzled() == 0, "the fizzled ribbon never re-formed");
			helper.assertTrue(ribbons.fieldCount() == 2, "the re-formed ribbon should be back in the field");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void clashesFavourPractice(GameTestHelper helper)
	{
		helper.assertTrue(RibbonRules.onlyWeakerFizzlesChance(500, 500, 1000) == 0, "equal masters should always both fizzle");
		helper.assertTrue(RibbonRules.onlyWeakerFizzlesChance(0, 5000, 1000) == 0.9, "a huge gap should cap at 90%");
		helper.assertTrue(RibbonRules.onlyWeakerFizzlesChance(0, 500, 1000) == 0.5, "half the scale should be an even chance");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void hardHitsForceThroughTheField(GameTestHelper helper)
	{
		float small = RibbonRules.meleeAbsorbed(2, 4, 8);
		float big = RibbonRules.meleeAbsorbed(20, 4, 8);
		double cap = 8 * (1 - Math.pow(0.75, 4));
		helper.assertTrue(small / 2 > big / 20, "a big hit should be soaked by a smaller share than a small one");
		helper.assertTrue(big < cap, "no hit should be soaked past the field's cap");
		helper.assertTrue(RibbonRules.meleeAbsorbed(5, 0, 8) == 0, "no field soaked damage");
		helper.assertTrue(RibbonRules.meleeAbsorbed(5, 6, 8) - RibbonRules.meleeAbsorbed(5, 5, 8) < RibbonRules.meleeAbsorbed(5, 2, 8) - RibbonRules.meleeAbsorbed(5, 1, 8), "each ribbon should help less than the last");

		helper.assertTrue(RibbonRules.deflectChance(4, 1, 4) > RibbonRules.deflectChance(4, 3, 4), "faster projectiles should get past more often");
		helper.assertTrue(RibbonRules.deflectChance(4, 4, 4) == 0, "projectiles at the max speed should always get past");
		helper.assertTrue(RibbonRules.deflectChance(0, 1, 4) == 0, "no field deflected a projectile");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cushionSlowsGradually(GameTestHelper helper)
	{
		//falling fast with 8 blocks to go, stepped the way the game moves a player each tick
		double height = 8;
		double vy = -2.0;
		double biggestSlowdown = 0;
		int ticks = 0;
		while (height > 0 && ticks < 200)
		{
			double before = vy;
			vy = MasteryCushion.cushionBrake(vy, height, 0.15);
			vy = (vy - 0.08) * 0.98;
			biggestSlowdown = Math.max(biggestSlowdown, vy - before);
			height += vy;
			ticks++;
		}
		helper.assertTrue(-vy < 0.3, "should touch down gently, landed at " + (-vy) + " blocks a tick");
		helper.assertTrue(ticks >= 5, "the catch should take a while, took " + ticks + " ticks");
		helper.assertTrue(biggestSlowdown < 0.6, "no single tick should stop most of the fall, biggest slowdown was " + biggestSlowdown);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stairStepsScaleWithRibbons(GameTestHelper helper)
	{
		helper.assertTrue(RibbonRules.stairStepHeight(0) == 0, "no ribbons should give no step");
		helper.assertTrue(RibbonRules.stairStepHeight(1) == 1.0F, "one ribbon should step a full block");
		helper.assertTrue(RibbonRules.stairStepHeight(2) == 1.5F, "two ribbons should step a block and a half");
		helper.assertTrue(RibbonRules.stairStepHeight(5) == 2.0F, "steps should stop at two blocks");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shieldGuardsItsFront(GameTestHelper helper)
	{
		Vec3 look = new Vec3(0, 0, 1);
		helper.assertTrue(MiscHelper.inShieldCone(look, new Vec3(0.2, 0, 1)), "something ahead should be in front of the shield");
		helper.assertFalse(MiscHelper.inShieldCone(look, new Vec3(0, 0, -1)), "something behind shouldn't be in front of the shield");

		FakePlayer player = SandCostGameTests.master(helper, 4);
		SandmasterySpiritwebSubmodule ribbons = ribbons(player);
		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 2, 4);
		ribbons.allocate(Taldain.Mastery.SHIELD.ordinal(), 2, 4);
		ribbons.setRibbonCharge(SandCharge.UNITS_PER_LAYER * 4L);
		helper.assertTrue(ribbons.fieldCount() == 4, "an idle shield's ribbons should guard with the field");
		tick(player, SandmasteryConstants.SHIELD_HOTKEY_FLAG);
		helper.assertTrue(ribbons.isShieldRaised(), "holding the key didn't raise the shield");
		helper.assertTrue(ribbons.fieldCount() == 2, "the shield's ribbons should leave the field, field is " + ribbons.fieldCount());
		tick(player, 0);
		helper.assertFalse(ribbons.isShieldRaised(), "letting go didn't lower the shield");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void wallRisesAndDrops(GameTestHelper helper)
	{
		List<BlockPos> blocks = MiscHelper.wallBlocks(BlockPos.ZERO, Direction.NORTH, 3, 2);
		helper.assertTrue(blocks.size() == 6, "a 3 wide 2 high wall should be 6 blocks");
		helper.assertTrue(blocks.get(0).getY() == 0 && blocks.get(5).getY() == 1, "rows should be listed bottom first");
		helper.assertTrue(blocks.stream().allMatch(pos -> pos.getZ() == 0), "a wall facing north should run east to west");

		FakePlayer player = SandCostGameTests.master(helper, 2);
		SandmasterySpiritwebSubmodule ribbons = ribbons(player);
		ribbons.allocate(Taldain.Mastery.WALL.ordinal(), 2, 2);
		ribbons.setRibbonCharge(SandCharge.UNITS_PER_LAYER * 4L);
		tick(player, SandmasteryConstants.WALL_HOTKEY_FLAG);
		helper.assertTrue(ribbons.hasWall(), "pressing Wall didn't raise one");
		for (int i = 0; i < 8; i++)
		{
			tick(player, 0);
		}
		List<BlockPos> wall = ribbons.getWall();
		helper.assertTrue(wall != null && wall.stream().allMatch(pos -> helper.getLevel().getBlockState(pos).is(SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock())), "the wall didn't rise into temporary sand");
		tick(player, SandmasteryConstants.WALL_HOTKEY_FLAG);
		helper.assertFalse(ribbons.hasWall(), "pressing again didn't drop the wall");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void oneDecoyAtATime(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 2);
		SandmasterySpiritwebSubmodule ribbons = ribbons(player);
		ribbons.allocate(Taldain.Mastery.DECOY.ordinal(), 1, 2);
		ribbons.setRibbonCharge(SandCharge.UNITS_PER_LAYER * 4L);
		tick(player, SandmasteryConstants.DECOY_HOTKEY_FLAG);
		UUID first = ribbons.getDecoy();
		helper.assertTrue(first != null && helper.getLevel().getEntity(first) instanceof SandDecoyEntity, "pressing Decoy didn't send one out");

		tick(player, 0);
		tick(player, SandmasteryConstants.DECOY_HOTKEY_FLAG);
		UUID second = ribbons.getDecoy();
		Entity old = helper.getLevel().getEntity(first);
		helper.assertTrue(second != null && !second.equals(first) && (old == null || old.isRemoved()), "a second decoy should replace the first");

		SandDecoyEntity decoy = (SandDecoyEntity) helper.getLevel().getEntity(second);
		decoy.hurt(helper.getLevel().damageSources().generic(), 1);
		helper.assertTrue(decoy.isRemoved(), "a hit didn't collapse the decoy");
		helper.succeed();
	}

	private static BuildGuide.Part part(BuildGuide.Shape shape, int a, int b, int c, BlockPos anchor, Direction facing)
	{
		return new BuildGuide.Part(shape, a, b, c, 6, 0, false, anchor, facing);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void guideShapesAreSound(GameTestHelper helper)
	{
		//a ring has no gaps: every cell touches at least two others around it
		Set<BlockPos> ring = BuildGuide.cells(part(BuildGuide.Shape.CIRCLE, 5, 5, 1, BlockPos.ZERO, Direction.NORTH));
		for (BlockPos cell : ring)
		{
			int neighbours = 0;
			for (int dx = -1; dx <= 1; dx++)
			{
				for (int dz = -1; dz <= 1; dz++)
				{
					if ((dx != 0 || dz != 0) && ring.contains(cell.offset(dx, 0, dz)))
					{
						neighbours++;
					}
				}
			}
			helper.assertTrue(neighbours >= 2, "the circle has a gap at " + cell);
		}

		//a polygon passes through each of its corners
		Set<BlockPos> hexagon = BuildGuide.cells(new BuildGuide.Part(BuildGuide.Shape.POLYGON, 6, 1, 1, 6, 0, false, BlockPos.ZERO, Direction.NORTH));
		for (int[] corner : BuildGuide.polygonCorners(6, 6, 0))
		{
			helper.assertTrue(hexagon.contains(new BlockPos(corner[0], 0, -corner[1])) || hexagon.contains(BlockPos.ZERO.relative(Direction.EAST, corner[0]).relative(Direction.NORTH, corner[1])), "the hexagon misses a corner");
		}

		//a dome is the top half of the sphere
		Set<BlockPos> sphere = BuildGuide.cells(part(BuildGuide.Shape.SPHERE, 4, 1, 1, BlockPos.ZERO, Direction.NORTH));
		Set<BlockPos> dome = BuildGuide.cells(part(BuildGuide.Shape.DOME, 4, 1, 1, BlockPos.ZERO, Direction.NORTH));
		long topHalf = sphere.stream().filter(pos -> pos.getY() >= 4).count();
		helper.assertTrue(dome.size() == topHalf && dome.stream().allMatch(pos -> sphere.contains(pos.above(4))), "the dome isn't the sphere's top half");

		//upright circles stand up, and turning the facing swaps the axes
		BuildGuide.Part flat = part(BuildGuide.Shape.CIRCLE, 5, 2, 1, BlockPos.ZERO, Direction.NORTH);
		Set<BlockPos> lying = BuildGuide.cells(flat);
		Set<BlockPos> standing = BuildGuide.cells(flat.withUpright(true));
		helper.assertTrue(lying.size() == standing.size(), "standing a circle up changed its size");
		helper.assertTrue(lying.stream().allMatch(pos -> pos.getY() == 0) && standing.stream().mapToInt(BlockPos::getY).max().orElse(0) > 0, "the upright circle doesn't stand up");
		Set<BlockPos> turned = BuildGuide.cells(flat.placedAt(BlockPos.ZERO, Direction.EAST));
		helper.assertTrue(span(lying, true) == span(turned, false) && span(lying, false) == span(turned, true), "rotating 90 degrees didn't swap X and Z");
		helper.succeed();
	}

	private static int span(Set<BlockPos> cells, boolean xAxis)
	{
		return cells.stream().mapToInt(pos -> xAxis ? pos.getX() : pos.getZ()).max().orElse(0) - cells.stream().mapToInt(pos -> xAxis ? pos.getX() : pos.getZ()).min().orElse(0);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void guidePartsCombineWithinCaps(GameTestHelper helper)
	{
		List<BuildGuide.Part> parts = List.of(
				part(BuildGuide.Shape.CYLINDER, 3, 1, 4, BlockPos.ZERO, Direction.NORTH),
				part(BuildGuide.Shape.BOX, 5, 5, 3, new BlockPos(0, 2, 0), Direction.NORTH));
		Set<BlockPos> all = BuildGuide.cells(parts);
		helper.assertTrue(all.containsAll(BuildGuide.cells(parts.get(0))) && all.containsAll(BuildGuide.cells(parts.get(1))), "the guide lost a part's cells");

		//scaffold sits beside every cell, never in any part's
		Set<BlockPos> scaffold = BuildGuide.scaffold(parts);
		helper.assertTrue(scaffold.stream().noneMatch(all::contains), "scaffold was put inside the guide");
		for (BlockPos cell : all)
		{
			boolean beside = false;
			for (Direction side : Direction.values())
			{
				beside |= scaffold.contains(cell.relative(side));
			}
			helper.assertTrue(beside, "no scaffold next to " + cell);
		}

		//no ribbons allow one part of size at most 4
		BuildGuide.Guide clamped = BuildGuide.clamp(new BuildGuide.Guide(parts, 1, BuildGuide.Mode.SCAFFOLD, null), 0);
		helper.assertTrue(clamped.parts().size() == 1, "the part cap didn't hold");
		helper.assertTrue(clamped.parts().get(0).a() <= 4 && clamped.parts().get(0).c() <= 4, "the size cap didn't hold");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void buildGuideMessageIsChecked(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 2);
		BlockPos near = player.blockPosition();
		BlockPos far = near.offset(200, 0, 0);
		BuildGuide.Guide sent = new BuildGuide.Guide(List.of(
				part(BuildGuide.Shape.CIRCLE, 50, 50, 1, near, Direction.NORTH),
				part(BuildGuide.Shape.CIRCLE, 2, 2, 1, far, Direction.NORTH)), 0, BuildGuide.Mode.OFFHAND, null);
		BuildGuide.Guide checked = SetBuildGuideMessage.validate(player, BuildGuide.Guide.EMPTY, sent, 1);
		helper.assertTrue(checked.parts().get(0).a() <= BuildGuide.maxSize(1), "an oversized part wasn't clamped");
		helper.assertFalse(checked.parts().get(1).placed(), "a part 200 blocks away was kept where it was placed");
		helper.assertTrue(BuildGuide.Guide.load(checked.save()).equals(checked), "the guide didn't survive saving");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void carryingSpeedFollowsRibbons(GameTestHelper helper)
	{
		for (int n : new int[]{1, 3, 7, 25})
		{
			int second = 0;
			for (long tick = 100; tick < 120; tick++)
			{
				second += RibbonRules.carriedBlocksThisTick(n, tick);
			}
			helper.assertTrue(second == n, n + " ribbons should carry " + n + " blocks a second, carried " + second);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void tappingBuildingStartsAGuide(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 2);
		SandmasterySpiritwebSubmodule ribbons = ribbons(player);
		ribbons.allocate(Taldain.Mastery.BUILDING.ordinal(), 2, 2);
		tick(player, SandmasteryConstants.BUILDING_HOTKEY_FLAG);
		tick(player, 0);
		helper.assertFalse(ribbons.getBuildGuide().anyPlaced(), "placed a guide with no sand in the ribbons");

		ribbons.setRibbonCharge(SandCharge.UNITS_PER_LAYER * 20L);
		tick(player, SandmasteryConstants.BUILDING_HOTKEY_FLAG);
		tick(player, 0);
		helper.assertTrue(ribbons.getBuildGuide().anyPlaced(), "a tap with an empty guide didn't place the default shape");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 400)
	public static void holdingBuildingSolidifiesTheGuide(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 2);
		SandmasterySpiritwebSubmodule ribbons = ribbons(player);
		ribbons.allocate(Taldain.Mastery.BUILDING.ordinal(), 2, 2);
		ribbons.setRibbonCharge(SandCharge.UNITS_PER_LAYER * 20L);

		//a small ring floating a block up, so its scaffold goes in the air below it
		BlockPos anchor = helper.absolutePos(new BlockPos(3, 3, 3));
		BuildGuide.Part ring = part(BuildGuide.Shape.CIRCLE, 1, 1, 1, anchor, Direction.NORTH);
		ribbons.setBuildGuide(new BuildGuide.Guide(List.of(ring), 0, BuildGuide.Mode.SCAFFOLD, null));
		for (int i = 0; i < 14; i++)
		{
			tick(player, SandmasteryConstants.BUILDING_HOTKEY_FLAG);
		}
		Set<BlockPos> cells = BuildGuide.cells(ring);
		helper.assertTrue(cells.stream().allMatch(pos -> helper.getLevel().getBlockState(pos).isAir()), "scaffold went into the guide");
		helper.assertTrue(cells.stream().allMatch(pos -> helper.getLevel().getBlockState(pos.below()).is(SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock())), "scaffold wasn't placed under the guide");

		tick(player, 0);
		ribbons.setBuildGuide(ribbons.getBuildGuide().withMode(BuildGuide.Mode.OFFHAND));
		for (int i = 0; i < 14; i++)
		{
			tick(player, SandmasteryConstants.BUILDING_HOTKEY_FLAG);
		}
		helper.assertTrue(cells.stream().allMatch(pos -> helper.getLevel().getBlockState(pos).isAir()), "blocks were made from nothing, with an empty offhand");

		tick(player, 0);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 64));
		//on real ticks from here: the ribbons carry each block out and only place it when they get there
		boolean[] sawInFlight = {false};
		helper.onEachTick(() ->
		{
			tick(player, SandmasteryConstants.BUILDING_HOTKEY_FLAG);
			for (int k = 0; k < ribbons.carrySlots(); k++)
			{
				SandmasterySpiritwebSubmodule.Carry carry = ribbons.getCarry(k);
				if (carry != null && !carry.item().isEmpty())
				{
					sawInFlight[0] = true;
					helper.assertTrue(helper.getLevel().getBlockState(carry.pos()).isAir(), "a block was placed before its ribbon got there");
				}
			}
		});
		helper.succeedWhen(() ->
		{
			helper.assertTrue(cells.stream().allMatch(pos -> helper.getLevel().getBlockState(pos).is(Blocks.STONE)), "the offhand's stone wasn't carried into the guide");
			helper.assertTrue(sawInFlight[0], "no block was ever seen in flight");
			helper.assertTrue(player.getOffhandItem().getCount() == 64 - cells.size(), "each block placed should use one from the offhand, " + player.getOffhandItem().getCount() + " left");
		});
	}
}
