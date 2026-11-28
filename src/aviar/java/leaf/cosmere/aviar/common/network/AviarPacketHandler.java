package leaf.cosmere.aviar.common.network;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.network.packets.SyncHostileTargetsMessage;
import leaf.cosmere.common.network.BasePacketHandler;
import leaf.cosmere.common.network.ICosmerePacket;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class AviarPacketHandler extends BasePacketHandler
{
	@Override
	protected String getProtocolVersion()
	{
		return Aviar.instance.versionNumber.toString();
	}

	@Override
	public void initialize(PayloadRegistrar registrar)
	{
		registrar.playToClient(
				SyncHostileTargetsMessage.TYPE,
				SyncHostileTargetsMessage.STREAM_CODEC,
				ICosmerePacket::handle);
	}
}
