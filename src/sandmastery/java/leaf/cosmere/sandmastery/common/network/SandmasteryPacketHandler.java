/*
 * File updated ~ 8 - 10 - 2022 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.network;

import leaf.cosmere.common.network.BasePacketHandler;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.network.packets.AllocateRibbonsMessage;
import leaf.cosmere.sandmastery.common.network.packets.DiemCheckpointsMessage;
import leaf.cosmere.sandmastery.common.network.packets.OpenDiemTrialScreenMessage;
import leaf.cosmere.sandmastery.common.network.packets.SetBuildGuideMessage;
import leaf.cosmere.sandmastery.common.network.packets.StartDiemTrialMessage;
import leaf.cosmere.sandmastery.common.network.packets.SyncMasteryBindsMessage;
import leaf.cosmere.sandmastery.common.network.packets.SyncRibbonsMessage;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class SandmasteryPacketHandler extends BasePacketHandler
{
	@Override
	protected String getProtocolVersion()
	{
		return Sandmastery.instance.versionNumber.toString();
	}

	@Override
	public void initialize(PayloadRegistrar registrar)
	{
		registrar.playToServer(
				SyncMasteryBindsMessage.TYPE,
				SyncMasteryBindsMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				SetBuildGuideMessage.TYPE,
				SetBuildGuideMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				AllocateRibbonsMessage.TYPE,
				AllocateRibbonsMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToClient(
				SyncRibbonsMessage.TYPE,
				SyncRibbonsMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				StartDiemTrialMessage.TYPE,
				StartDiemTrialMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToClient(
				OpenDiemTrialScreenMessage.TYPE,
				OpenDiemTrialScreenMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToClient(
				DiemCheckpointsMessage.TYPE,
				DiemCheckpointsMessage.STREAM_CODEC,
				ICosmerePacket::handle);
	}
}
