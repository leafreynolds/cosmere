package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.mists.MistSchedule;
import leaf.cosmere.allomancy.common.network.packets.MistStateMessage;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class MistStateGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void mistStateRoundTrips(GameTestHelper helper)
	{
		PacketTestHelper.assertRoundTrips(helper, MistStateMessage.STREAM_CODEC, new MistStateMessage(123L, (byte) 1));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void overrideSurvivesSave(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		ScadrialCapability saved = new ScadrialCapability(level);
		saved.setOverride(MistOverride.ON);
		CompoundTag tag = saved.serializeNBT(level.registryAccess());

		ScadrialCapability loaded = new ScadrialCapability(level);
		loaded.deserializeNBT(level.registryAccess(), tag);
		helper.assertTrue(loaded.override() == MistOverride.ON, "override came back " + loaded.override());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void strengthNowFollowsOverride(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		helper.assertTrue(scadrial != null, "overworld has no scadrial state");

		long oldTime = level.getDayTime();
		MistOverride oldOverride = scadrial.override();
		try
		{
			level.setDayTime(18000L);
			scadrial.setOverride(MistOverride.OFF);
			helper.assertTrue(scadrial.strengthNow() == 0F, "off gave " + scadrial.strengthNow());
			scadrial.setOverride(MistOverride.ON);
			helper.assertTrue(scadrial.strengthNow() == 1F, "on gave " + scadrial.strengthNow());
		}
		finally
		{
			scadrial.setOverride(oldOverride);
			level.setDayTime(oldTime);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void serverScheduleUsesHashedSeed(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		helper.assertTrue(scadrial != null && scadrial.schedule() != null, "no server schedule");

		MistSchedule expected = new MistSchedule(
				MistSchedule.seedFrom(level.getSeed()),
				AllomancyConfigs.SERVER.MISTY_SHARE.get());
		for (long n = 0; n < 200; n++)
		{
			helper.assertTrue(
					scadrial.schedule().nightStrength(n) == expected.nightStrength(n),
					"night " + n + " differs from the hashed seed schedule");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void mistsCommandSetsOverride(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		helper.assertTrue(scadrial != null, "overworld has no scadrial state");

		MistOverride oldOverride = scadrial.override();
		try
		{
			run(level, "cosmere debug allomancy mists on");
			helper.assertTrue(scadrial.override() == MistOverride.ON, "on gave " + scadrial.override());
			run(level, "cosmere debug allomancy mists off");
			helper.assertTrue(scadrial.override() == MistOverride.OFF, "off gave " + scadrial.override());
			run(level, "cosmere debug allomancy mists status");
			run(level, "cosmere debug allomancy mists clear");
			helper.assertTrue(scadrial.override() == MistOverride.NONE, "clear gave " + scadrial.override());
		}
		finally
		{
			scadrial.setOverride(oldOverride);
		}
		helper.succeed();
	}

	private static void run(ServerLevel level, String command)
	{
		MinecraftServer server = level.getServer();
		server.getCommands().performPrefixedCommand(
				server.createCommandSourceStack().withPermission(2), command);
	}
}
