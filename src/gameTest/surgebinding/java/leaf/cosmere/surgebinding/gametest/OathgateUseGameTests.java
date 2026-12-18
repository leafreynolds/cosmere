package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.OathgateKeyholeBlock;
import leaf.cosmere.surgebinding.common.blocks.OathgateLampBlock;
import leaf.cosmere.surgebinding.common.blocks.entities.OathgateLampBlockEntity;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.gems.GemCut;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.items.ShardbladeItem;
import leaf.cosmere.surgebinding.common.oathgate.OathgateEvents;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel.Frame;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel.Plan;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel.Result;
import leaf.cosmere.surgebinding.common.oathgate.OathgateUnlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites.Site;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//hand built oathgate on the test floor
//travel between two test rooms
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class OathgateUseGameTests
{
	private static final BlockPos KEYHOLE = new BlockPos(3, 2, 0);
	//ring averaging to 3 3
	private static final int[][] LAMPS = {
			{0, 2}, {0, 4}, {6, 2}, {6, 4}, {2, 0}, {4, 0}, {2, 6}, {4, 6}, {1, 1}, {5, 5}
	};

	private static BlockPos build(GameTestHelper helper, int lamps)
	{
		//inside the box so the next test clears them
		for (int i = 0; i < lamps; i++)
		{
			helper.setBlock(new BlockPos(LAMPS[i][0], 3, LAMPS[i][1]), SurgebindingBlocks.OATHGATE_LAMP.getBlock());
		}
		helper.setBlock(KEYHOLE, SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock().defaultBlockState()
				.setValue(OathgateKeyholeBlock.FACING, Direction.SOUTH));
		return helper.absolutePos(KEYHOLE);
	}

	private static ItemStack blade(boolean living)
	{
		ItemStack stack = new ItemStack(SurgebindingItems.SHARDBLADE.get());
		return ((ShardbladeItem) stack.getItem()).buildData(stack, Roshar.RadiantOrder.WINDRUNNER, living);
	}

	private static ItemStack honorblade()
	{
		return new ItemStack(SurgebindingItems.HONORBLADES.values().iterator().next().get());
	}

	private static void light(GameTestHelper helper, Frame frame, int lamps)
	{
		for (int i = 0; i < lamps; i++)
		{
			var lamp = (OathgateLampBlockEntity) helper.getLevel().getBlockEntity(frame.lamps().get(i));
			if (!lamp.hasGem())
			{
				lamp.setGem(SurgebindingItems.cut(Roshar.GemSize.SMALL, Roshar.Gemstone.SAPPHIRE).get()
						.getDefaultInstance());
			}
			lamp.infuse(OathgateLampBlockEntity.CHARGE);
		}
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void onlyLivingBladesTurnTheKeyhole(GameTestHelper helper)
	{
		helper.assertTrue(!OathgateTravel.isLivingBlade(blade(false)), "a dead blade should not turn the keyhole");
		helper.assertTrue(OathgateTravel.isLivingBlade(blade(true)), "a living blade should turn the keyhole");
		helper.assertTrue(OathgateTravel.isLivingBlade(honorblade()), "an honorblade should turn the keyhole");
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, blade(false));
		helper.assertTrue(OathgateTravel.bladeProblem(player) == Result.DEAD_BLADE,
				"turning with a dead blade should fail");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.assertTrue(OathgateTravel.bladeProblem(player) == Result.NO_BLADE,
				"turning with no blade should fail");
		player.setItemInHand(InteractionHand.OFF_HAND, honorblade());
		helper.assertTrue(OathgateTravel.bladeProblem(player) == null,
				"an honorblade in either hand should turn the keyhole");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void handBuiltGatesOffRosharGoNowhere(GameTestHelper helper)
	{
		BlockPos keyhole = build(helper, 10);
		var level = helper.getLevel();
		for (String target : OathgateSites.LOCATIONS)
		{
			helper.assertTrue(OathgateTravel.plan(level, keyhole, target, true, 1).problem() == Result.NO_PAIR,
					"a hand built gate should not reach " + target);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void gatesUnlockByVisiting(GameTestHelper helper)
	{
		OathgateUnlocks fresh = new OathgateUnlocks();
		helper.assertTrue(fresh.isUnlocked("narak") && fresh.isUnlocked(OathgateSites.URITHIRU),
				"narak and urithiru should start unlocked");
		helper.assertTrue(!fresh.isUnlocked("kholinar"), "kholinar should start locked");
		helper.assertTrue(fresh.unlock("kholinar") && !fresh.unlock("kholinar"),
				"unlocking should only report the first time");
		var registries = helper.getLevel().registryAccess();
		OathgateUnlocks loaded = OathgateUnlocks.load(fresh.save(new CompoundTag(), registries), registries);
		helper.assertTrue(loaded.isUnlocked("kholinar") && loaded.isUnlocked("narak"),
				"unlocks should survive a save");
		helper.succeed();
	}

	//own location crosses, urithiru lands on the city's platform
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void tripsLandAtTheRightGate(GameTestHelper helper)
	{
		Site kholinar = city("kholinar");
		Site platform = OathgateSites.pairOf(kholinar);
		helper.assertTrue(OathgateSites.location(platform).equals(OathgateSites.URITHIRU),
				"every urithiru platform should be the one urithiru location");
		helper.assertTrue(OathgateSites.destination(kholinar, OathgateSites.URITHIRU).orElseThrow()
				.equals(platform), "kholinar should land on its own urithiru platform");
		helper.assertTrue(OathgateSites.destination(kholinar, "thaylen_city").orElseThrow()
				.equals(city("thaylen_city")), "a city should reach another city");
		helper.assertTrue(OathgateSites.destination(platform, "azimir").orElseThrow().equals(city("azimir")),
				"any urithiru platform should reach any city");
		helper.assertTrue(OathgateSites.destination(platform, OathgateSites.URITHIRU).isEmpty(),
				"urithiru should not travel to itself");
		helper.succeed();
	}

	private static Site city(String name)
	{
		return OathgateSites.cities().stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow();
	}

	//neighbours' lamps would make ten, alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "oathgate_nine_lamps")
	public static void gateNeedsTenLamps(GameTestHelper helper)
	{
		//old grid slots are never cleared
		BlockPos centre = helper.absolutePos(KEYHOLE);
		int reach = OathgateTravel.ROOM_REACH;
		int height = OathgateTravel.LAMP_HEIGHT;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-reach, -height, -reach),
				centre.offset(reach, height, reach)))
		{
			if (helper.getLevel().getBlockState(p).is(SurgebindingBlocks.OATHGATE_LAMP.getBlock()))
			{
				helper.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2);
			}
		}
		BlockPos keyhole = build(helper, 9);
		helper.assertTrue(OathgateTravel.plan(helper.getLevel(), keyhole, OathgateSites.URITHIRU, true, 1).problem()
				== Result.NO_ROOM, "nine lamps should not make a gate");
		helper.succeed();
	}

	//keyhole still sees sneak use
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sneakingStillReachesTheKeyhole(GameTestHelper helper)
	{
		BlockPos keyhole = build(helper, 10);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, honorblade());
		player.setShiftKeyDown(true);
		var hit = new BlockHitResult(Vec3.atCenterOf(keyhole), Direction.NORTH, keyhole, false);
		var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, keyhole, hit);
		OathgateEvents.onRightClickBlock(event);
		helper.assertTrue(event.getUseBlock() == TriState.TRUE, "a blade on the keyhole should always use the block");
		helper.succeed();
	}

	//three marks an extra, fifty drained
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void costFollowsCanon(GameTestHelper helper)
	{
		long mark = OathgateTravel.MARK;
		helper.assertTrue(mark == InvestitureUnits.fromBeu(20), "a mark should hold twenty beu");
		helper.assertTrue(OathgateTravel.perEntity(1) == 3 * mark && OathgateTravel.wakeCost(1) == 50 * mark,
				"a first ideal trip drains fifty and three per extra");
		helper.assertTrue(OathgateTravel.perEntity(4) == 2 * mark && OathgateTravel.wakeCost(4) == 35 * mark,
				"a fourth ideal radiant pays two and thirty five");
		helper.assertTrue(OathgateTravel.perEntity(5) == mark && OathgateTravel.wakeCost(5) == 20 * mark,
				"a fifth ideal radiant pays one and twenty");
		helper.succeed();
	}

	//lit lamps carry one, extras pay
	//reaches past its floor, alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "oathgate_lamps_pay")
	public static void litLampsCarryTheFirstTraveller(GameTestHelper helper)
	{
		BlockPos keyhole = build(helper, 10);
		var level = helper.getLevel();
		Frame frame = OathgateTravel.frame(level, keyhole, level.getBlockState(keyhole));
		helper.assertTrue(frame != null && frame.lamps().size() == 10, "the room should find its ten lamps");
		long mark = OathgateTravel.MARK;
		long drain = OathgateTravel.wakeCost(1);
		light(helper, frame, 10);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		var radiant = SpiritwebCapability.get(player)
				.map(SurgebindingSpiritwebSubmodule::getSubmodule)
				.orElseThrow();
		radiant.setStormlight(InvestitureUnits.fromBeu(100));
		long before = radiant.getStormlight();
		List<Entity> travellers = List.of(player);

		//lone traveller rides the lamps
		helper.assertTrue(OathgateTravel.pay(level, frame.lamps(), travellers, drain, 0),
				"ten lit lamps should carry one traveller");
		helper.assertTrue(radiant.getStormlight() == before, "the lone traveller should pay nothing");
		long dark = frame.lamps().stream()
				.filter(p -> level.getBlockState(p).getValue(OathgateLampBlock.LIGHT) == 0)
				.count();
		helper.assertTrue(dark == 10, "a trip should empty every lamp, " + dark + " dark");

		//dark lamps refuse
		helper.assertFalse(OathgateTravel.pay(level, frame.lamps(), travellers, drain, 0),
				"dark lamps should not carry anyone");

		//extras pay from their own light
		light(helper, frame, 10);
		helper.assertTrue(OathgateTravel.pay(level, frame.lamps(), travellers, drain, 3 * mark),
				"an extra traveller should pay three marks");
		helper.assertTrue(radiant.getStormlight() == before - 3 * mark, "the extra should come from the traveller");

		//short travellers take nothing
		light(helper, frame, 10);
		long left = radiant.getStormlight();
		helper.assertFalse(OathgateTravel.pay(level, frame.lamps(), travellers, drain, left + 1),
				"travellers short of light should not fire the gate");
		var first = (OathgateLampBlockEntity) level.getBlockEntity(frame.lamps().get(0));
		helper.assertTrue(radiant.getStormlight() == left && first.lit(), "a failed gate should take nothing");
		helper.succeed();
	}

	//five marks a lamp, whatever the gem
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lampsHoldFiveMarks(GameTestHelper helper)
	{
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, SurgebindingBlocks.OATHGATE_LAMP.getBlock());
		helper.runAfterDelay(2, () ->
		{
			var lamp = (OathgateLampBlockEntity) helper.getBlockEntity(pos);
			long charge = OathgateLampBlockEntity.CHARGE;
			helper.assertTrue(charge == 5 * OathgateTravel.MARK, "a lamp should hold five marks");
			helper.assertTrue(lamp.infuse(10 * charge) == charge && lamp.lit(),
					"a lamp should take five marks and light");
			helper.assertTrue(lamp.infuse(charge) == 0, "a lit lamp should take no more");

			//an overfull gem bleeds down
			ItemStack full = SurgebindingItems.cut(Roshar.GemSize.MEDIUM, Roshar.Gemstone.RUBY).get()
					.getDefaultInstance();
			Stormlight.insert(full, 20 * charge, false);
			lamp.setGem(full);
			helper.assertTrue(lamp.stored() == charge, "a lamp should keep only five marks of a full gem");
			//leftover lamps skew other rooms
			helper.setBlock(pos, Blocks.AIR);
			helper.succeed();
		});
	}

	//bright for weeks, dun at the end
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lampHoldsBrightThenGoesDun(GameTestHelper helper)
	{
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, SurgebindingBlocks.OATHGATE_LAMP.getBlock());
		helper.runAfterDelay(2, () ->
		{
			var lamp = (OathgateLampBlockEntity) helper.getBlockEntity(pos);
			lamp.infuse(OathgateLampBlockEntity.CHARGE);
			//a large fine gem lasts a month
			age(helper, lamp, 15 * Gems.DAY);
			helper.assertTrue(lamp.lit(), "a lamp should stay lit half way through its gem's month");
			//seventy percent still wakes the gate
			age(helper, lamp, 8 * Gems.DAY);
			helper.assertTrue(lamp.lit() && lamp.stored() < OathgateLampBlockEntity.CHARGE * 8 / 10,
					"a lamp at seventy odd percent should still count as lit, holds " + lamp.stored());
			age(helper, lamp, 5 * Gems.DAY);
			helper.assertTrue(!lamp.lit() && lamp.stored() > 0, "a lamp should fade near the end");
			age(helper, lamp, 2 * Gems.DAY);
			helper.assertTrue(lamp.stored() == 0, "a lamp should be dun after a month");
			helper.setBlock(pos, Blocks.AIR);
			helper.succeed();
		});
	}

	private static void age(GameTestHelper helper, OathgateLampBlockEntity lamp, long ticks)
	{
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = lamp.saveWithoutMetadata(registries);
		tag.putLong("Settled", tag.getLong("Settled") - ticks);
		lamp.loadWithComponents(tag, registries);
	}

	//reaches past its floor, alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = "oathgate_platform_trip")
	public static void travelTakesEveryoneOnThePlatform(GameTestHelper helper)
	{
		var level = helper.getLevel();
		//fixed room, a lamp scan sees leftover lamps nearby
		Frame from = new Frame(level, helper.absolutePos(new BlockPos(3, 1, 3)), Direction.SOUTH, 3, 4,
				List.of(), true);
		//room centre 3 3, pigs on and off the floor
		var inside = helper.spawn(EntityType.PIG, new BlockPos(4, 2, 3));
		var outside = helper.spawn(EntityType.PIG, new BlockPos(10, 2, 3));
		List<Entity> travellers = OathgateTravel.gather(from, from.platformRadius());
		helper.assertTrue(travellers.contains(inside), "the pig on the platform should travel");
		helper.assertTrue(!travellers.contains(outside), "the pig off the platform should stay");

		//far room faces east
		BlockPos far = from.centre().offset(0, 0, 40);
		var to = new Frame(level, far, Direction.EAST, 3, 3, List.of(), true);
		OathgateTravel.move(travellers, from, to);
		double ex = far.getX() + 0.5;
		double ez = far.getZ() + 0.5 - 1;
		helper.assertTrue(Math.abs(inside.getX() - ex) < 0.01 && Math.abs(inside.getZ() - ez) < 0.01
						&& Math.abs(inside.getY() - (far.getY() + 1)) < 0.01,
				"the pig should arrive turned with the room, at " + inside.position());
		helper.succeed();
	}

	//reaches past its floor, alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = "oathgate_small_floor")
	public static void nobodyLandsOffASmallerFloor(GameTestHelper helper)
	{
		BlockPos keyhole = build(helper, 10);
		var level = helper.getLevel();
		Frame from = OathgateTravel.frame(level, keyhole, level.getBlockState(keyhole));
		helper.assertTrue(from != null, "the room should be a gate");
		var pig = helper.spawn(EntityType.PIG, new BlockPos(13, 2, 3));
		BlockPos far = from.centre().offset(0, 0, 40);
		OathgateTravel.move(List.of(pig), from, new Frame(level, far, Direction.SOUTH, 3, 3, List.of(), true));
		double out = Math.hypot(pig.getX() - (far.getX() + 0.5), pig.getZ() - (far.getZ() + 0.5));
		helper.assertTrue(out <= 2.01, "the pig should land on the small far floor, " + out + " out");
		helper.succeed();
	}

	//the far end's travellers come back
	//reaches past its floor, alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = "oathgate_swap")
	public static void turningSwapsBothEnds(GameTestHelper helper)
	{
		var level = helper.getLevel();
		//fixed room, lamps above other floors linger
		Frame here = new Frame(level, helper.absolutePos(new BlockPos(3, 1, 3)), Direction.SOUTH, 3, 4,
				List.of(), true);
		//far end overhead, past the gather headroom
		//its own chunk always ticks entities
		BlockPos farCentre = here.centre().above(40);
		Frame there = new Frame(level, farCentre, Direction.SOUTH, 3, 3, List.of(), true);
		var going = helper.spawn(EntityType.PIG, new BlockPos(4, 2, 3));
		var coming = EntityType.COW.create(level);
		coming.moveTo(farCentre.getX() + 0.5, farCentre.getY() + 1, farCentre.getZ() + 0.5);
		coming.setNoGravity(true);
		helper.assertTrue(level.addFreshEntity(coming), "the cow should spawn at the far end");
		Plan plan = new Plan(OathgateSites.URITHIRU, true, null, here, there, Component.empty(),
				OathgateTravel.gather(here, here.roomRadius()), OathgateTravel.gather(there, there.roomRadius()),
				0, 0, 0, 0, 0);
		helper.assertTrue(plan.there().contains(coming), "the cow at the far end should be gathered");
		helper.assertFalse(plan.here().contains(coming), "the far cow should not count as here");
		helper.assertTrue(OathgateTravel.activate(plan) == Result.SENT, "the swap should go ahead");
		helper.assertTrue(going.blockPosition().closerThan(farCentre, 3), "the pig should reach the far end");
		helper.assertTrue(coming.blockPosition().closerThan(here.centre(), 3), "the cow should come back");
		//pig would fall onto other floors
		going.discard();
		helper.succeed();
	}

	//shipped rooms placed high
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shippedRoomsFindAllTheirLamps(GameTestHelper helper)
	{
		var level = helper.getLevel();
		String[] kinds = {"city", "urithiru"};
		for (int i = 0; i < kinds.length; i++)
		{
			var id = Surgebinding.rl("oathgate/" + kinds[i] + "/azimir");
			StructureTemplate template = level.getStructureManager().get(id).orElse(null);
			helper.assertTrue(template != null, "missing room template " + id);
			BlockPos origin = helper.absolutePos(new BlockPos(i * 40, 120, 0));
			template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 2);
			BlockPos keyhole = null;
			var size = template.getSize();
			for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(size.getX(), size.getY(), size.getZ())))
			{
				if (level.getBlockState(p).getBlock() instanceof OathgateKeyholeBlock)
				{
					keyhole = p.immutable();
				}
			}
			helper.assertTrue(keyhole != null, id + " should hold a keyhole");
			Frame frame = OathgateTravel.frame(level, keyhole, level.getBlockState(keyhole));
			helper.assertTrue(frame != null && frame.lamps().size() == 10,
					id + " should find all ten lamps from its keyhole");
			//each hangs on the wall, facing in
			for (BlockPos lamp : frame.lamps())
			{
				var state = level.getBlockState(lamp);
				var out = state.getValue(OathgateLampBlock.FACING);
				int inward = out.getStepX() * (frame.centre().getX() - lamp.getX())
						+ out.getStepZ() * (frame.centre().getZ() - lamp.getZ());
				helper.assertTrue(state.canSurvive(level, lamp) && inward > 0,
						id + " lamp at " + lamp + " should hang on the wall facing the room");
			}
		}
		helper.succeed();
	}

	//lamp brightness follows its gem
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lampBrightnessFollowsItsGem(GameTestHelper helper)
	{
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, SurgebindingBlocks.OATHGATE_LAMP.getBlock().defaultBlockState()
				.setValue(OathgateLampBlock.GEM, Roshar.Gemstone.RUBY.getID()));
		helper.runAfterDelay(2, () ->
		{
			var lamp = (OathgateLampBlockEntity) helper.getBlockEntity(pos);
			helper.assertTrue(lamp.hasGem() && Gems.isGem(lamp.gem()), "a gate's lamp should start with a gem");
			helper.assertTrue(lamp.stored() == 0, "the starting gem should be dun");
			helper.assertTrue(helper.getBlockState(pos).getValue(OathgateLampBlock.LIGHT) == 0,
					"a dun lamp should be dark");

			long capacity = OathgateLampBlockEntity.CHARGE;
			lamp.infuse(capacity / 2);
			int half = helper.getBlockState(pos).getValue(OathgateLampBlock.LIGHT);
			helper.assertTrue(half >= 7 && half <= 8, "a half full lamp should glow at half, got " + half);

			lamp.infuse(capacity);
			helper.assertTrue(helper.getBlockState(pos).getValue(OathgateLampBlock.LIGHT) == 15,
					"a full lamp should be full bright");

			lamp.extract(capacity - 1, false);
			helper.assertTrue(helper.getBlockState(pos).getValue(OathgateLampBlock.LIGHT) == 1,
					"the last of the light should still glimmer");
			helper.succeed();
		});
	}

	//caged gem sets the core tint
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lampGemTintsTheCore(GameTestHelper helper)
	{
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, SurgebindingBlocks.OATHGATE_LAMP.getBlock().defaultBlockState()
				.setValue(OathgateLampBlock.GEM, Roshar.Gemstone.ZIRCON.getID()));
		helper.runAfterDelay(2, () ->
		{
			var lamp = (OathgateLampBlockEntity) helper.getBlockEntity(pos);
			lamp.setGem(SurgebindingItems.cut(Roshar.GemSize.MEDIUM, Roshar.Gemstone.RUBY).get().getDefaultInstance());
			helper.assertTrue(helper.getBlockState(pos).getValue(OathgateLampBlock.GEM)
					== Roshar.Gemstone.RUBY.getID(), "the core should tint to the gem inside");

			Player player = helper.makeMockPlayer(GameType.SURVIVAL);
			helper.useBlock(pos, player);
			helper.assertTrue(lamp.hasGem() && player.getInventory().isEmpty(),
					"an empty hand should not take the gem out");
			//leftover lamps skew other rooms
			helper.setBlock(pos, Blocks.AIR);
			helper.succeed();
		});
	}

	//gate lamps hold their gems for good
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void worldgenLampsCannotBeBroken(GameTestHelper helper)
	{
		BlockPos sealedPos = new BlockPos(1, 2, 1);
		BlockPos placedPos = new BlockPos(3, 2, 1);
		helper.setBlock(sealedPos, SurgebindingBlocks.OATHGATE_LAMP.getBlock().defaultBlockState()
				.setValue(OathgateLampBlock.GEM, Roshar.Gemstone.RUBY.getID()));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND,
				SurgebindingBlocks.OATHGATE_LAMP.asItem().getDefaultInstance());
		//floor clicks do nothing, wall clicks hang it
		BlockPos floorAt = helper.absolutePos(new BlockPos(5, 1, 3));
		player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(floorAt), Direction.UP, floorAt, false)));
		helper.setBlock(placedPos.east(), Blocks.STONE);
		BlockPos wall = helper.absolutePos(placedPos.east());
		player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(wall), Direction.WEST, wall, false)));
		helper.runAfterDelay(2, () ->
		{
			var level = helper.getLevel();
			BlockPos sealedAt = helper.absolutePos(sealedPos);
			BlockPos placedAt = helper.absolutePos(placedPos);
			var sealed = (OathgateLampBlockEntity) helper.getBlockEntity(sealedPos);
			var placed = (OathgateLampBlockEntity) helper.getBlockEntity(placedPos);
			helper.assertTrue(sealed.sealed() && sealed.hasGem(),
					"a generated lamp should be sealed with its gem");
			var large = SurgebindingItems.cut(Roshar.GemSize.LARGE, Roshar.Gemstone.RUBY).get();
			helper.assertTrue(sealed.gem().is(large)
					&& Gems.cutOf(sealed.gem()) == GemCut.FINE, "a generated lamp should hold a large fine cut gem");
			helper.assertFalse(placed.sealed(), "a placed lamp should stay breakable");
			helper.assertBlockNotPresent(SurgebindingBlocks.OATHGATE_LAMP.getBlock(), new BlockPos(5, 2, 3));
			Direction facing = helper.getBlockState(placedPos).getValue(OathgateLampBlock.FACING);
			helper.assertTrue(facing == Direction.WEST, "a lamp should face out from the wall it hangs on");

			//lamps take cut gems, not spheres
			player.setItemInHand(InteractionHand.MAIN_HAND,
					SurgebindingItems.sphere(Sphere.BROAM, Roshar.Gemstone.RUBY).get().getDefaultInstance());
			helper.useBlock(placedPos, player);
			helper.assertFalse(placed.hasGem(), "a placed lamp should refuse a sphere");
			player.setItemInHand(InteractionHand.MAIN_HAND,
					SurgebindingItems.cut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY).get().getDefaultInstance());
			helper.useBlock(placedPos, player);
			helper.assertTrue(placed.hasGem(), "a placed lamp should take a cut gem");

			BlockState sealedState = level.getBlockState(sealedAt);
			helper.assertTrue(sealedState.getDestroyProgress(player, level, sealedAt) == 0,
					"survival players should not mine a generated lamp");
			helper.assertTrue(sealedState.getExplosionResistance(level, sealedAt, null) >= 3_600_000,
					"blasts should not crack a generated lamp");
			helper.assertFalse(sealedState.canEntityDestroy(level, sealedAt, player),
					"mobs should not tear out a generated lamp");
			BlockState placedState = level.getBlockState(placedAt);
			helper.assertTrue(placedState.getDestroyProgress(player, level, placedAt) > 0,
					"a placed lamp should still mine");

			//leftover lamps skew other rooms
			helper.setBlock(sealedPos, Blocks.AIR);
			//placed lamps fall with their wall
			helper.setBlock(placedPos.east(), Blocks.AIR);
			helper.assertBlockNotPresent(SurgebindingBlocks.OATHGATE_LAMP.getBlock(), placedPos);
			helper.succeed();
		});
	}
}
