package leaf.cosmere.surgebinding.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record LashSelf(SurgeGravitation.LashAction action, int turn, float snapDegrees) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<LashSelf> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("lash_self"));

	private static final SurgeGravitation.LashAction[] ACTIONS = SurgeGravitation.LashAction.values();

	public static final StreamCodec<ByteBuf, LashSelf> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, packet -> packet.action().ordinal(),
					ByteBufCodecs.VAR_INT, LashSelf::turn,
					ByteBufCodecs.FLOAT, LashSelf::snapDegrees,
					(id, turn, snapDegrees) -> new LashSelf(ACTIONS[id], turn, snapDegrees));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		if (!(context.player() instanceof ServerPlayer sender))
		{
			return;
		}
		context.enqueueWork(() -> SpiritwebCapability.get(sender).ifPresent(spiritweb -> SurgeGravitation.lashSelf(spiritweb, action, turn, snapDegrees)));
	}
}
