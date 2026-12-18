package leaf.cosmere.surgebinding.common.network.packets;

import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

//client -> server
public record ActivateOathgateMessage(BlockPos keyhole, String target) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<ActivateOathgateMessage> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("activate_oathgate"));

	public static final StreamCodec<FriendlyByteBuf, ActivateOathgateMessage> STREAM_CODEC = StreamCodec.of(
			(buf, msg) ->
			{
				buf.writeBlockPos(msg.keyhole);
				buf.writeUtf(msg.target);
			},
			buf -> new ActivateOathgateMessage(buf.readBlockPos(), buf.readUtf()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		if (context.player() instanceof ServerPlayer player)
		{
			context.enqueueWork(() -> OathgateTravel.activate(player, keyhole, target, true));
		}
	}
}
