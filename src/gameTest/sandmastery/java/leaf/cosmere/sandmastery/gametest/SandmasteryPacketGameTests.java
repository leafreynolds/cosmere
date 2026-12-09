package leaf.cosmere.sandmastery.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.PacketTestHelper;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.network.packets.DiemCheckpointsMessage;
import leaf.cosmere.sandmastery.common.network.packets.OpenDiemTrialScreenMessage;
import leaf.cosmere.sandmastery.common.network.packets.StartDiemTrialMessage;
import leaf.cosmere.sandmastery.common.network.packets.SyncMasteryBindsMessage;
import leaf.cosmere.sandmastery.common.network.packets.AllocateRibbonsMessage;
import leaf.cosmere.sandmastery.common.network.packets.SyncRibbonsMessage;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@GameTestHolder(Sandmastery.MODID)
@PrefixGameTestTemplate(false)
public class SandmasteryPacketGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sandmasteryPacketsRoundTrip(GameTestHelper helper)
	{
		ResourceLocation trial = ResourceLocation.fromNamespaceAndPath(Sandmastery.MODID, "first_trial");
		BlockPos stone = new BlockPos(10, 64, -3);

		PacketTestHelper.assertRoundTrips(helper, DiemCheckpointsMessage.STREAM_CODEC, new DiemCheckpointsMessage(List.of(new Vec3(1.5, 64, 2.25), new Vec3(-3, 70, 8)), 1));
		PacketTestHelper.assertRoundTrips(helper, OpenDiemTrialScreenMessage.STREAM_CODEC, new OpenDiemTrialScreenMessage(stone, 2, 3, 60, List.of(
				new OpenDiemTrialScreenMessage.Entry(trial, 90, true, Optional.empty()),
				new OpenDiemTrialScreenMessage.Entry(trial, 120, false, Optional.of(Component.literal("needs more ribbons"))))));
		PacketTestHelper.assertRoundTrips(helper, StartDiemTrialMessage.STREAM_CODEC, new StartDiemTrialMessage(trial, stone, true));
		PacketTestHelper.assertRoundTrips(helper, SyncMasteryBindsMessage.STREAM_CODEC, new SyncMasteryBindsMessage(6));
		PacketTestHelper.assertRoundTrips(helper, AllocateRibbonsMessage.STREAM_CODEC, new AllocateRibbonsMessage(SandmasterySpiritwebSubmodule.RESERVE, -5));
		CompoundTag ribbons = new CompoundTag();
		ribbons.putInt("reserve", 3);
		ribbons.putLongArray("action_tick", new long[]{1, 2, 3, 4, 5});
		PacketTestHelper.assertRoundTrips(helper, SyncRibbonsMessage.STREAM_CODEC, new SyncRibbonsMessage(42, ribbons));
		helper.succeed();
	}
}
