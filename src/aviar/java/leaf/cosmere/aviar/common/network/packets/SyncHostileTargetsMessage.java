package leaf.cosmere.aviar.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.aviar.client.HostileTargets;
import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.common.network.ICosmerePacket;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

//mob targets aren't synced, so the server tells the player who is hunting them
public record SyncHostileTargetsMessage(List<Integer> entityIds) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<SyncHostileTargetsMessage> TYPE =
			new CustomPacketPayload.Type<>(Aviar.rl("sync_hostile_targets"));

	public static final StreamCodec<ByteBuf, SyncHostileTargetsMessage> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()),
					SyncHostileTargetsMessage::entityIds,
					SyncHostileTargetsMessage::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() -> HostileTargets.set(entityIds));
	}
}
