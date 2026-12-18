package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.mists.MistField;
import leaf.cosmere.allomancy.common.mists.MistGameplayEvents;
import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import leaf.cosmere.gametest.CurioTestHelper;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Supplier;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class MistGameplayGameTests
{
	private static final long MIDNIGHT = 18000L;

	@FunctionalInterface
	private interface MistyBody
	{
		void run(ServerLevel level);
	}

	//restore time and override
	private static void misty(GameTestHelper helper, MistyBody body)
	{
		ServerLevel level = helper.getLevel();
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		helper.assertTrue(scadrial != null, "overworld has no scadrial state");

		long oldTime = level.getDayTime();
		MistOverride oldOverride = scadrial.override();
		boolean oldSwitch = AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.get();
		try
		{
			level.setDayTime(MIDNIGHT);
			scadrial.setOverride(MistOverride.ON);
			AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.set(true);
			body.run(level);
		}
		finally
		{
			AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.set(oldSwitch);
			scadrial.setOverride(oldOverride);
			level.setDayTime(oldTime);
		}
		helper.succeed();
	}

	//feet on that column's open ground
	private static FakePlayer onGround(GameTestHelper helper, int x, int z)
	{
		FakePlayer player = TestPlayers.standingAt(helper, new BlockPos(x, 1, z));
		BlockPos abs = helper.absolutePos(new BlockPos(x, 0, z));
		int ground = helper.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, abs.getX(), abs.getZ());
		player.moveTo(abs.getX() + 0.5D, ground, abs.getZ() + 0.5D, 0, 0);
		return player;
	}

	private static FakePlayer cloaked(GameTestHelper helper, boolean wearing)
	{
		FakePlayer player = onGround(helper, 3, 3);
		if (wearing)
		{
			CurioTestHelper.equip(helper, player, "head", new ItemStack(AllomancyItems.MISTCLOAK.get()));
		}
		return player;
	}

	private static int dodged(FakePlayer victim, Supplier<DamageSource> source, int hits, long seed)
	{
		RandomSource random = RandomSource.create(seed);
		int dodged = 0;
		for (int i = 0; i < hits; i++)
		{
			LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(victim, new DamageContainer(source.get(), 4F));
			MistGameplayEvents.onIncomingDamage(event, random);
			if (event.isCanceled())
			{
				dodged++;
			}
		}
		return dodged;
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void mobRangeShrinksInMist(GameTestHelper helper)
	{
		misty(helper, level ->
		{
			double loss = AllomancyConfigs.SERVER.MOB_DETECTION_LOSS.get();
			FakePlayer player = onGround(helper, 5, 5);
			float density = MistField.densityAtEyes(player);
			helper.assertTrue(density > 0.5F, "open air density " + density);

			LivingEvent.LivingVisibilityEvent open = new LivingEvent.LivingVisibilityEvent(player, null, 1D);
			MistGameplayEvents.onVisibility(open);
			double expected = 1D - loss * density;
			helper.assertTrue(
					Math.abs(open.getVisibilityModifier() - expected) <= 0.01D,
					"open modifier " + open.getVisibilityModifier() + " expected " + expected);

			//open ground first, then the roof
			FakePlayer under = onGround(helper, 3, 3);
			//roof two blocks over the head
			int roofY = helper.relativePos(under.blockPosition().above(2)).getY();
			for (int x = 0; x < 7; x++)
			{
				for (int z = 0; z < 7; z++)
				{
					helper.setBlock(new BlockPos(x, roofY, z), Blocks.STONE);
				}
			}
			try
			{
				//roof centre, uncached column
				LivingEvent.LivingVisibilityEvent roofed = new LivingEvent.LivingVisibilityEvent(under, null, 1D);
				MistGameplayEvents.onVisibility(roofed);
				helper.assertTrue(
						Math.abs(roofed.getVisibilityModifier() - 1D) <= 0.0001D,
						"roofed modifier " + roofed.getVisibilityModifier());
			}
			finally
			{
				for (int x = 0; x < 7; x++)
				{
					for (int z = 0; z < 7; z++)
					{
						helper.setBlock(new BlockPos(x, roofY, z), Blocks.AIR);
					}
				}
			}
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void dodgeRateMatchesConfig(GameTestHelper helper)
	{
		misty(helper, level ->
		{
			FakePlayer victim = cloaked(helper, true);
			FakePlayer attacker = TestPlayers.standingAt(helper, new BlockPos(1, 1, 1));
			float density = MistField.densityAtEyes(victim);
			helper.assertTrue(density > 0.5F, "open air density " + density);
			double expected = AllomancyConfigs.SERVER.MISTCLOAK_DODGE.get() * density;

			int hits = 2000;
			int dodged = dodged(victim, () -> level.damageSources().playerAttack(attacker), hits, 1234L);
			double rate = dodged / (double) hits;
			helper.assertTrue(
					Math.abs(rate - expected) <= 0.03D,
					"dodged " + dodged + "/" + hits + " rate " + rate + " expected " + expected);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void neverDodgesFallOrMagic(GameTestHelper helper)
	{
		misty(helper, level ->
		{
			FakePlayer victim = cloaked(helper, true);
			int total = 0;
			total += dodged(victim, () -> level.damageSources().fall(), 200, 1L);
			total += dodged(victim, () -> level.damageSources().magic(), 200, 2L);
			total += dodged(victim, () -> level.damageSources().onFire(), 200, 3L);
			total += dodged(victim, () -> level.damageSources().drown(), 200, 4L);
			helper.assertTrue(total == 0, "dodged " + total + " hits that are not direct");
		});
	}

	//each exclusion on its own
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void neverDodgesExcludedDirectHits(GameTestHelper helper)
	{
		misty(helper, level ->
		{
			FakePlayer victim = cloaked(helper, true);
			FakePlayer attacker = TestPlayers.standingAt(helper, new BlockPos(1, 1, 1));
			var sources = level.damageSources();

			int thrown = dodged(victim, () -> sources.thrown(attacker, attacker), 400, 6L);
			helper.assertTrue(thrown > 0, "thrown control never dodged");

			int sonic = dodged(victim, () -> sources.sonicBoom(attacker), 400, 7L);
			helper.assertTrue(sonic == 0, "dodged " + sonic + " sonic booms");
			int magic = dodged(victim, () -> sources.indirectMagic(attacker, attacker), 400, 8L);
			helper.assertTrue(magic == 0, "dodged " + magic + " indirect magic hits");
			int fire = dodged(victim, () -> sources.source(DamageTypes.FIREBALL, attacker, attacker), 400, 9L);
			helper.assertTrue(fire == 0, "dodged " + fire + " fireballs");
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void noCloakNoDodge(GameTestHelper helper)
	{
		misty(helper, level ->
		{
			FakePlayer victim = cloaked(helper, false);
			FakePlayer attacker = TestPlayers.standingAt(helper, new BlockPos(1, 1, 1));
			int dodged = dodged(victim, () -> level.damageSources().playerAttack(attacker), 200, 5L);
			helper.assertTrue(dodged == 0, "uncloaked player dodged " + dodged);
		});
	}
}
