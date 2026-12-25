package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//roshar runs its own 20000 tick day apart from the overworld
//mixin wiring is playtested
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class RosharClockGameTests
{
	private static final long DAY = RosharTime.TICKS_PER_DAY;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void rosharDayIsAFullSkyCycle(GameTestHelper helper)
	{
		helper.assertValueEqual(RosharTime.toVanilla(DAY), 24000L, "vanilla time after one roshar day");
		helper.assertValueEqual(RosharTime.fromVanilla(24000), DAY, "roshar ticks for one sky cycle");
		helper.assertValueEqual(RosharTime.day(DAY * 3 / 2), 1.5, "roshar day number");
		helper.assertValueEqual(RosharTime.VANILLA_PER_TICK, 1.2f, "sky speed sent to clients");
		helper.assertValueEqual(RosharTime.vanillaFraction(1), 0.2f, "fraction after one tick");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void timeSetKeepsTheRosharDay(GameTestHelper helper)
	{
		helper.assertValueEqual(RosharTime.ticksForTimeSet(3 * DAY + 500, 12000), 3 * DAY + 10000, "time of day");
		helper.assertValueEqual(RosharTime.ticksForTimeSet(3 * DAY + 500, 240000), 200000L, "full time");
		helper.assertValueEqual(RosharTime.ticksForTimeSet(0, 0), 0L, "midnight on day 0");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sleepingWakesAtTheNextRosharMorning(GameTestHelper helper)
	{
		helper.assertValueEqual(RosharTime.nextMorning(5 * DAY + 15000), 6 * DAY, "after an evening");
		helper.assertValueEqual(RosharTime.nextMorning(5 * DAY), 6 * DAY, "from first light");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void clockSavesAndTicks(GameTestHelper helper)
	{
		final RosharCapability clock = new RosharCapability(helper.getLevel());
		clock.setRosharTicks(6 * DAY);
		clock.tickClock();
		clock.shiftStorm(2.5);
		helper.assertValueEqual(clock.rosharTicks(), 6 * DAY + 1, "one tick");

		final CompoundTag saved = clock.serializeNBT(helper.getLevel().registryAccess());
		final RosharCapability loaded = new RosharCapability(helper.getLevel());
		loaded.deserializeNBT(helper.getLevel().registryAccess(), saved);
		helper.assertValueEqual(loaded.rosharTicks(), 6 * DAY + 1, "ticks after load");
		helper.assertValueEqual(loaded.stormOffsetDays(), 2.5, "storm offset after load");
		helper.succeed();
	}
}
