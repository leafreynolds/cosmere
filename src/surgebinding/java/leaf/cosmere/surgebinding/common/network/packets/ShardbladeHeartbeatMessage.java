package leaf.cosmere.surgebinding.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.client.ShardbladeHeartbeatHud;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

//sets the heart row's pace for a dead blade summon, no beats left stops it
public record ShardbladeHeartbeatMessage(int bpm, float beatsLeft) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<ShardbladeHeartbeatMessage> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("shardblade_heartbeat"));

	public static final StreamCodec<ByteBuf, ShardbladeHeartbeatMessage> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, ShardbladeHeartbeatMessage::bpm,
					ByteBufCodecs.FLOAT, ShardbladeHeartbeatMessage::beatsLeft,
					ShardbladeHeartbeatMessage::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() -> ShardbladeHeartbeatHud.pace(bpm, beatsLeft));
	}
}
