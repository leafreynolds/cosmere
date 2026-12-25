package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.network.packets.EntityAllomancyActivateMessage;
import leaf.cosmere.allomancy.common.network.packets.PlayerShootProjectileMessage;
import leaf.cosmere.allomancy.common.network.packets.SyncSteelFlightMessage;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class AllomancyPacketGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void allomancyPacketsRoundTrip(GameTestHelper helper)
	{
		PacketTestHelper.assertRoundTrips(helper, EntityAllomancyActivateMessage.STREAM_CODEC, new EntityAllomancyActivateMessage(3, true, 1234));
		PacketTestHelper.assertRoundTrips(helper, PlayerShootProjectileMessage.STREAM_CODEC, new PlayerShootProjectileMessage());
		PacketTestHelper.assertRoundTrips(helper, PlayerShootProjectileMessage.STREAM_CODEC, new PlayerShootProjectileMessage(true, new Vec3(0.0, -1.0, 0.0)));
		PacketTestHelper.assertRoundTrips(helper, SyncSteelFlightMessage.STREAM_CODEC, new SyncSteelFlightMessage(
				true,
				true,
				new Vec3(0.0, 1.0, 0.0),
				List.of(new Vec3(1.5, 2.5, 3.5), new Vec3(-2.5, 0.5, 4.5)),
				List.of(12, 34),
				7));
		helper.succeed();
	}
}
