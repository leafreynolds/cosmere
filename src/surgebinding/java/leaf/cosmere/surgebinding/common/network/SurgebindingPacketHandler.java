/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.network;

import leaf.cosmere.common.network.BasePacketHandler;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.network.packets.DispatchStormlight;
import leaf.cosmere.surgebinding.common.network.packets.ActivateOathgateMessage;
import leaf.cosmere.surgebinding.common.network.packets.LashSelf;
import leaf.cosmere.surgebinding.common.network.packets.OpenOathgateScreenMessage;
import leaf.cosmere.surgebinding.common.network.packets.RequestStormlight;
import leaf.cosmere.surgebinding.common.network.packets.ShardbladeHeartbeatMessage;
import leaf.cosmere.surgebinding.common.network.packets.SummonShardblade;
import leaf.cosmere.surgebinding.common.network.packets.SyncHighstormMessage;
import leaf.cosmere.surgebinding.common.network.packets.SyncSelfLashings;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class SurgebindingPacketHandler extends BasePacketHandler
{
	@Override
	protected String getProtocolVersion()
	{
		return Surgebinding.instance.versionNumber.toString();
	}

	@Override
	public void initialize(PayloadRegistrar registrar)
	{
		registrar.playToServer(
				SummonShardblade.TYPE,
				SummonShardblade.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				DispatchStormlight.TYPE,
				DispatchStormlight.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				RequestStormlight.TYPE,
				RequestStormlight.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				LashSelf.TYPE,
				LashSelf.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToServer(
				ActivateOathgateMessage.TYPE,
				ActivateOathgateMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToClient(
				SyncHighstormMessage.TYPE,
				SyncHighstormMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToClient(
				OpenOathgateScreenMessage.TYPE,
				OpenOathgateScreenMessage.STREAM_CODEC,
				ICosmerePacket::handle);

		//server to client
		registrar.playToClient(
				ShardbladeHeartbeatMessage.TYPE,
				ShardbladeHeartbeatMessage.STREAM_CODEC,
				ICosmerePacket::handle);
		registrar.playToClient(
				SyncSelfLashings.TYPE,
				SyncSelfLashings.STREAM_CODEC,
				ICosmerePacket::handle);
	}
}
