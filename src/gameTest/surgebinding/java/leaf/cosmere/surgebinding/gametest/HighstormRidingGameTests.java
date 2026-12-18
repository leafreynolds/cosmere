package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.Lap;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//the stormwinds carry a westbound windrunner
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HighstormRidingGameTests
{
	private static final double CAP = 45 / 20.0;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void ridingPushesTowardFrontSpeed(GameTestHelper helper)
	{
		//a two day storm outruns the cap
		final double fast = HighstormSchedule.frontSpeedPerTick(lap(2));
		helper.assertTrue(fast > CAP, "two day front only " + fast);
		approaches(helper, fast, CAP, "fast storm");

		//a twelve day storm is slower than the cap
		final double slow = HighstormSchedule.frontSpeedPerTick(lap(12));
		helper.assertTrue(slow < CAP, "twelve day front " + slow);
		approaches(helper, slow, slow, "slow storm");

		final Vec3 east = new Vec3(0.8, 0.1, 0.2);
		helper.assertValueEqual(SurgeGravitation.stormCarry(east, fast, CAP), east, "eastward flight");
		final Vec3 diving = new Vec3(-3, -1, 0);
		helper.assertValueEqual(SurgeGravitation.stormCarry(diving, fast, CAP), diving, "flight already past the wind");
		helper.succeed();
	}

	//rises toward the target, never past
	private static void approaches(GameTestHelper helper, double front, double target, String name)
	{
		Vec3 motion = new Vec3(-0.2, 0.3, -0.4);
		for (int tick = 0; tick < 200; tick++)
		{
			final Vec3 next = SurgeGravitation.stormCarry(motion, front, CAP);
			helper.assertTrue(next.x <= motion.x, name + " slowed the rider");
			helper.assertTrue(next.x >= -target - 1e-9, name + " passed " + target + " with " + next.x);
			helper.assertTrue(next.y == motion.y && next.z == motion.z, name + " moved off the x axis");
			motion = next;
		}
		helper.assertTrue(motion.x < -target * 0.99, name + " only reached " + motion.x + " of " + target);
	}

	private static Lap lap(double gap)
	{
		return new Lap(0, 0, gap, gap, false, true, 3, 1);
	}
}
