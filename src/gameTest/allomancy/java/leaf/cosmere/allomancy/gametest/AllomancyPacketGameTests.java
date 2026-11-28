package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.network.packets.EntityAllomancyActivateMessage;
import leaf.cosmere.allomancy.common.network.packets.PlayerShootProjectileMessage;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class AllomancyPacketGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void allomancyPacketsRoundTrip(GameTestHelper helper)
	{
		PacketTestHelper.assertRoundTrips(helper, EntityAllomancyActivateMessage.STREAM_CODEC, new EntityAllomancyActivateMessage(3, true, 1234));
		PacketTestHelper.assertRoundTrips(helper, PlayerShootProjectileMessage.STREAM_CODEC, new PlayerShootProjectileMessage());
		helper.succeed();
	}
}
