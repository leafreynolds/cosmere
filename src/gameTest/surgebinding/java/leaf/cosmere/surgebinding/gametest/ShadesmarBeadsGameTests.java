package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.fluids.ShadesmarBeadsFluidType;
import leaf.cosmere.surgebinding.common.registries.SurgebindingFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//shadesmar's bead sea, thick as lava without the heat, sinks swimmers and floats boats
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class ShadesmarBeadsGameTests
{
	//on the template's stone floor, its y 1 layer
	private static void fillPool(GameTestHelper helper)
	{
		for (int x = 1; x <= 5; x++)
		{
			for (int z = 1; z <= 5; z++)
			{
				for (int y = 2; y <= 4; y++)
				{
					helper.setBlock(new BlockPos(x, y, z), SurgebindingFluids.BEADS.getBlock());
				}
			}
		}
	}

	private static Pig submergedPig(GameTestHelper helper)
	{
		fillPool(helper);
		final Pig pig = helper.spawn(EntityType.PIG, new BlockPos(3, 3, 3));
		//fluid state is read on the entity's own tick
		pig.baseTick();
		return pig;
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shadesmarSeaIsBeads(GameTestHelper helper)
	{
		final NoiseGeneratorSettings settings = helper.getLevel().registryAccess()
				.registryOrThrow(Registries.NOISE_SETTINGS)
				.getOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, Surgebinding.rl("shadesmar")));
		helper.assertTrue(settings.defaultFluid().is(SurgebindingFluids.BEADS.getBlock()),
				"shadesmar's sea should be beads, was " + settings.defaultFluid());
		helper.assertTrue(settings.defaultFluid().getFluidState().isSource(), "the sea should be bead sources");
		helper.assertFalse(settings.defaultFluid().getFluidState().is(FluidTags.WATER), "beads aren't water");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void beadsSinkWhatFallsInThem(GameTestHelper helper)
	{
		final Pig pig = submergedPig(helper);
		final ShadesmarBeadsFluidType type = SurgebindingFluids.BEADS.getType();
		helper.assertTrue(pig.isInFluidType(type), "pig should be in the beads");
		helper.assertFalse(pig.isInWater(), "beads aren't water");
		helper.assertFalse(pig.canSwimInFluidType(type), "nobody swims the beads");
		helper.assertTrue(pig.canDrownInFluidType(type), "beads force into the mouth and throat");
		final FluidState beads = SurgebindingFluids.BEADS.getSource().defaultFluidState();
		//rising motion dies away and turns to a sink within a couple of ticks
		pig.setDeltaMovement(0, 0.1, 0);
		type.move(beads, pig, Vec3.ZERO, pig.getGravity());
		type.move(beads, pig, Vec3.ZERO, pig.getGravity());
		helper.assertTrue(pig.getDeltaMovement().y < 0, "beads give no lift, got " + pig.getDeltaMovement().y);

		//holding jump still loses to the beads
		for (int i = 0; i < 40; i++)
		{
			pig.setDeltaMovement(pig.getDeltaMovement().add(0, 0.04, 0));
			type.move(beads, pig, Vec3.ZERO, pig.getGravity());
		}
		helper.assertTrue(pig.getDeltaMovement().y < 0, "a jump stroke should lose to the sink, got "
				+ pig.getDeltaMovement().y);
		//sinking settles at a slow crawl
		for (int i = 0; i < 40; i++)
		{
			type.move(beads, pig, Vec3.ZERO, pig.getGravity());
		}
		helper.assertTrue(pig.getDeltaMovement().y >= ShadesmarBeadsFluidType.MAX_SINK - 1.0E-6,
				"sank faster than the beads allow, " + pig.getDeltaMovement().y);
		//a walk forward crawls
		pig.setDeltaMovement(Vec3.ZERO);
		type.move(beads, pig, new Vec3(0, 0, 1), pig.getGravity());
		helper.assertTrue(pig.getDeltaMovement().horizontalDistance() < 0.01,
				"walking through beads should be slow, " + pig.getDeltaMovement().horizontalDistance());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void beadsSpreadButMakeNoSources(GameTestHelper helper)
	{
		helper.setBlock(new BlockPos(3, 2, 3), SurgebindingFluids.BEADS.getBlock());
		helper.assertFalse(SurgebindingFluids.BEADS.getType().canConvertToSource(
						SurgebindingFluids.BEADS.getSource().defaultFluidState(), helper.getLevel(),
						helper.absolutePos(new BlockPos(3, 2, 3))),
				"beads shouldn't pool into new sources");
		helper.succeedWhen(() -> helper.assertTrue(
				helper.getLevel().getFluidState(helper.absolutePos(new BlockPos(4, 2, 3))).getType()
						== SurgebindingFluids.BEADS.getFlowing(), "beads should spread a little"));
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			timeoutTicks = 200)
	public static void boatsFloatOnTheBeads(GameTestHelper helper)
	{
		fillPool(helper);
		final Boat boat = helper.spawn(EntityType.BOAT, new Vec3(3.5, 4.9, 3.5));
		helper.assertTrue(SurgebindingFluids.BEADS.getType().supportsBoating(boat), "ships sail the beads");
		helper.runAfterDelay(80, () ->
		{
			final double y = boat.getY() - helper.absolutePos(BlockPos.ZERO).getY();
			//left alone in still beads it rides the top, it doesn't sink to the floor
			helper.assertTrue(y > 4.5, "the boat should float on the beads, sat at " + y);

			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void beadsDrownWhatSinksInThem(GameTestHelper helper)
	{
		final Pig pig = submergedPig(helper);
		final int full = pig.getMaxAirSupply();
		helper.runAfterDelay(40, () ->
		{
			helper.assertTrue(pig.getAirSupply() < full,
					"a pig under the beads should run out of air, still had " + pig.getAirSupply());
			helper.succeed();
		});
	}
}
