package leaf.cosmere.gametest;

import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.network.packets.ChangeManifestationModeMessage;
import leaf.cosmere.common.network.packets.ChangeSelectedManifestationMessage;
import leaf.cosmere.common.network.packets.DeactivateManifestationsMessage;
import leaf.cosmere.common.network.packets.SavePowerStateMessage;
import leaf.cosmere.common.network.packets.SetSelectedManifestationMessage;
import leaf.cosmere.common.network.packets.StoreTapPowerMessage;
import leaf.cosmere.common.network.packets.SyncPlayerSpiritwebMessage;
import leaf.cosmere.common.network.packets.SyncPushPullMessage;
import leaf.cosmere.common.network.packets.TogglePowerStateMessage;
import leaf.cosmere.common.registry.ManifestationRegistry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Cosmere.MODID)
@PrefixGameTestTemplate(false)
public class PacketGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR)
	public static void cosmerePacketsRoundTrip(GameTestHelper helper)
	{
		CompoundTag tag = new CompoundTag();
		tag.putInt("mode", 3);
		tag.putString("name", "kelsier");

		PacketTestHelper.assertRoundTrips(helper, ChangeManifestationModeMessage.STREAM_CODEC, new ChangeManifestationModeMessage(ManifestationRegistry.NONE.get(), -2));
		PacketTestHelper.assertRoundTrips(helper, ChangeSelectedManifestationMessage.STREAM_CODEC, new ChangeSelectedManifestationMessage(-1));
		PacketTestHelper.assertRoundTrips(helper, DeactivateManifestationsMessage.STREAM_CODEC, new DeactivateManifestationsMessage());
		PacketTestHelper.assertRoundTrips(helper, SavePowerStateMessage.STREAM_CODEC, new SavePowerStateMessage(4));
		PacketTestHelper.assertRoundTrips(helper, SetSelectedManifestationMessage.STREAM_CODEC, new SetSelectedManifestationMessage(ManifestationRegistry.NONE.get()));
		PacketTestHelper.assertRoundTrips(helper, StoreTapPowerMessage.STREAM_CODEC, new StoreTapPowerMessage(Attributes.ARMOR, 7, 2, 1, true, false));
		PacketTestHelper.assertRoundTrips(helper, SyncPlayerSpiritwebMessage.STREAM_CODEC, new SyncPlayerSpiritwebMessage(42, tag));
		PacketTestHelper.assertRoundTrips(helper, SyncPushPullMessage.STREAM_CODEC, new SyncPushPullMessage(tag));
		PacketTestHelper.assertRoundTrips(helper, TogglePowerStateMessage.STREAM_CODEC, new TogglePowerStateMessage(2));
		helper.succeed();
	}
}
