package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormEffects;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.StormPhase;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.highstorm.StormShelter;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

//test level stands in for roshar
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HighstormEffectsGameTests
{
	//each alone in its batch
	private static final String BATCH = "highstorm_effects";
	private static final String CALM_BATCH = "highstorm_effects_calm";
	private static final String RIDDENS_BATCH = "highstorm_effects_riddens";
	//repaints its chunk's biome, so it runs alone
	private static final String FLOOD_BATCH = "highstorm_effects_flood";
	private static final BlockPos STAND = new BlockPos(3, 2, 3);
	private static final int R = 2;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = BATCH)
	public static void stormBattersOnlyTheExposed(GameTestHelper helper)
	{
		clear(helper);
		final IRoshar storm = stormOver(helper, 0);
		helper.assertValueEqual(storm.stormAt(helper.absolutePos(STAND)).phase(), StormPhase.STORMWALL, "phase at the test spot");

		//the wall hits hardest, then a steady push
		final LivingEntity husk = helper.spawn(EntityType.HUSK, STAND);
		final float full = husk.getHealth();
		HighstormEffects.apply(husk, storm, true);
		helper.assertTrue(husk.getHealth() < full, "exposed husk took no damage");
		final double wallPush = husk.getDeltaMovement().x;
		helper.assertTrue(wallPush < 0, "exposed husk wasn't pushed west, dx " + wallPush);
		husk.setDeltaMovement(Vec3.ZERO);
		HighstormEffects.apply(husk, storm, false);
		final double steadyPush = husk.getDeltaMovement().x;
		helper.assertTrue(steadyPush < 0 && steadyPush > wallPush, "steady push " + steadyPush + " against wall push " + wallPush);
		husk.discard();

		final LivingEntity pig = helper.spawn(EntityType.PIG, STAND);
		pig.setCustomName(Component.literal("Wilbur"));
		assertUntouched(helper, pig, storm, "named pig");

		final Wolf wolf = helper.spawn(EntityType.WOLF, STAND);
		wolf.setTame(true, false);
		wolf.setOwnerUUID(UUID.randomUUID());
		assertUntouched(helper, wolf, storm, "tamed wolf");

		assertUntouched(helper, helper.spawn(EntityType.VILLAGER, STAND), storm, "villager");
		assertUntouched(helper, helper.spawn(SurgebindingEntityTypes.CHULL.get(), STAND), storm, "chull");

		//an honorblade's surges drink the storm in
		final FakePlayer bearer = TestPlayers.standingAt(helper, STAND);
		final SurgebindingSpiritwebSubmodule light = bearer(bearer);
		light.setStormlight(0);
		HighstormEffects.apply(bearer, storm, false);
		helper.assertTrue(light.getStormlight() == light.maxStormlight(), "exposed bearer didn't fill, holds " + light.getStormlight());

		//a stone house keeps it all off
		box(helper, Blocks.STONE.defaultBlockState());
		final LivingEntity sheltered = helper.spawn(EntityType.HUSK, STAND);
		assertUntouched(helper, sheltered, storm, "sheltered husk");
		light.setStormlight(0);
		HighstormEffects.apply(bearer, storm, false);
		helper.assertTrue(light.getStormlight() == 0, "sheltered bearer filled");
		clear(helper);

		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = CALM_BATCH)
	public static void calmTopFillsWithoutBattering(GameTestHelper helper)
	{
		clear(helper);
		final IRoshar storm = stormOver(helper, 0.3);
		final FakePlayer bearer = TestPlayers.standingAt(helper, STAND);
		final SurgebindingSpiritwebSubmodule light = bearer(bearer);
		final int top = storm.schedule().settings().topY();
		bearer.moveTo(bearer.getX(), top - 10 - bearer.getEyeHeight(), bearer.getZ());
		final BlockPos eye = BlockPos.containing(bearer.getEyePosition());
		helper.assertTrue(storm.inCalmTop(eye), "bearer isn't in the calm top");
		helper.assertTrue(storm.stormAt(eye).inStorm(), "calm top isn't inside the storm");

		light.setStormlight(0);
		bearer.setDeltaMovement(Vec3.ZERO);
		HighstormEffects.apply(bearer, storm, true);
		helper.assertTrue(light.getStormlight() == light.maxStormlight(), "bearer in the calm top didn't fill");
		helper.assertValueEqual(bearer.getDeltaMovement(), Vec3.ZERO, "push in the calm top");
		helper.succeed();
	}

	//rain only, nothing hurt
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = RIDDENS_BATCH)
	public static void riddensAreHarmless(GameTestHelper helper)
	{
		clear(helper);
		final IRoshar storm = stormOver(helper, 0.8);
		final BlockPos at = helper.absolutePos(STAND);
		helper.assertValueEqual(storm.stormAt(at).phase(), StormPhase.RIDDENS, "phase at the test spot");
		helper.assertValueEqual(storm.intensity(at.above()), 0.0, "intensity in the riddens");
		assertUntouched(helper, helper.spawn(EntityType.HUSK, STAND), storm, "exposed husk in the riddens");

		final FakePlayer bearer = TestPlayers.standingAt(helper, STAND);
		final SurgebindingSpiritwebSubmodule light = bearer(bearer);
		light.setStormlight(0);
		HighstormEffects.apply(bearer, storm, true);
		helper.assertTrue(light.getStormlight() > 0, "bearer didn't fill in the riddens");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = FLOOD_BATCH)
	public static void chasmsFloodThroughShelter(GameTestHelper helper)
	{
		clear(helper);
		final IRoshar storm = stormOver(helper, 0.3);
		//walled and roofed, which keeps the open storm off
		box(helper, Blocks.STONE.defaultBlockState());
		assertUntouched(helper, helper.spawn(EntityType.PIG, STAND), storm, "pig sheltered outside a chasm");

		final ServerLevel level = helper.getLevel();
		final LevelChunk chunk = level.getChunkAt(helper.absolutePos(STAND));
		final Holder<Biome> chasm = level.registryAccess().registryOrThrow(Registries.BIOME)
				.getHolderOrThrow(StormShelter.CHASMS);
		final Map<Long, Holder<Biome>> before = new HashMap<>();
		final Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
		chunk.fillBiomesFromNoise((x, y, z, s) ->
		{
			before.put(BlockPos.asLong(x, y, z), chunk.getNoiseBiome(x, y, z));
			return chasm;
		}, sampler);
		try
		{
			final BlockPos eye = helper.absolutePos(STAND.above());
			helper.assertTrue(StormShelter.inFloodedChasm(level, eye), "test spot isn't a flooded chasm");

			//floodwater ignores the walls, it drowns and sweeps west
			final LivingEntity pig = helper.spawn(EntityType.PIG, STAND);
			final float full = pig.getHealth();
			pig.setDeltaMovement(Vec3.ZERO);
			HighstormEffects.apply(pig, storm, false);
			helper.assertTrue(pig.getHealth() < full, "pig in a flooded chasm took no damage");
			helper.assertTrue(pig.getDeltaMovement().x < 0, "pig in a flooded chasm wasn't swept west");
			pig.discard();

			//well above the floor the flood doesn't reach
			helper.assertFalse(StormShelter.inFloodedChasm(level, eye.above(StormShelter.FLOOD_DEPTH + 8)),
					"flood reaches far above the chasm floor");

			//the riddens leave the chasm draining
			storm.shiftStorm(storm.stormAt(eye).lap().days() * 0.55);
			helper.assertValueEqual(storm.stormAt(eye).phase(), StormPhase.RIDDENS, "phase after the shift");
			assertUntouched(helper, helper.spawn(EntityType.PIG, STAND), storm, "pig in the riddens");
		}
		finally
		{
			chunk.fillBiomesFromNoise((x, y, z, s) -> before.getOrDefault(BlockPos.asLong(x, y, z), chasm), sampler);
			clear(helper);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void offMapIsSafe(GameTestHelper helper)
	{
		final IRoshar storm = stormOver(helper, 0);
		final LivingEntity husk = helper.spawn(EntityType.HUSK, STAND);
		husk.moveTo(husk.getX(), 600, husk.getZ());
		HighstormEffects.apply(husk, storm, true);
		helper.assertValueEqual(storm.intensity(BlockPos.containing(husk.getEyePosition())), 0.0, "intensity above the storm");
		storm.stormAt(new BlockPos(200000, 64, 0));
		storm.stormAt(new BlockPos(-200000, -64, 0));
		husk.discard();
		helper.succeed();
	}

	private static void assertUntouched(GameTestHelper helper, LivingEntity entity, IRoshar storm, String name)
	{
		final float full = entity.getHealth();
		entity.setDeltaMovement(Vec3.ZERO);
		HighstormEffects.apply(entity, storm, true);
		helper.assertValueEqual(entity.getHealth(), full, name + " health");
		helper.assertValueEqual(entity.getDeltaMovement(), Vec3.ZERO, name + " motion");
		entity.discard();
	}

	//brings the next storm over the spot
	private static IRoshar stormOver(GameTestHelper helper, double through)
	{
		final IRoshar storm = new RosharCapability(helper.getLevel());
		final int x = helper.absolutePos(STAND).getX();
		final HighstormSchedule schedule = storm.schedule();
		final double now = storm.rosharDay();
		final double arrival = schedule.nextArrival(now + 1, x).orElseThrow();
		storm.shiftStorm(arrival - now + 0.0001);
		final StormSample sample = storm.stormAt(helper.absolutePos(STAND));
		storm.shiftStorm(sample.lap().days() * through);
		return storm;
	}

	private static SurgebindingSpiritwebSubmodule bearer(FakePlayer player)
	{
		final ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		final SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
		submodule.tickServer(spiritweb);
		spiritweb.giveManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).getManifestation(), 1);
		return submodule;
	}

	private static void box(GameTestHelper helper, BlockState block)
	{
		for (int x = 3 - R; x <= 3 + R; x++)
		{
			for (int z = 3 - R; z <= 3 + R; z++)
			{
				for (int y = 1; y <= 4; y++)
				{
					final boolean edge = x == 3 - R || x == 3 + R || z == 3 - R || z == 3 + R;
					if (y == 4 || edge)
					{
						helper.setBlock(new BlockPos(x, y, z), block);
					}
				}
			}
		}
	}

	private static void clear(GameTestHelper helper)
	{
		for (int x = 0; x <= 24; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				for (int y = 1; y <= 8; y++)
				{
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
	}
}
