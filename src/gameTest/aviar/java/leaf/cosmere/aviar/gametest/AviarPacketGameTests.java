package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.network.packets.SyncHostileTargetsMessage;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarPacketGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void aviarPacketsRoundTrip(GameTestHelper helper)
	{
		PacketTestHelper.assertRoundTrips(helper, SyncHostileTargetsMessage.STREAM_CODEC, new SyncHostileTargetsMessage(List.of(5, 17, 400)));
		PacketTestHelper.assertRoundTrips(helper, SyncHostileTargetsMessage.STREAM_CODEC, new SyncHostileTargetsMessage(List.of()));
		helper.succeed();
	}
}
