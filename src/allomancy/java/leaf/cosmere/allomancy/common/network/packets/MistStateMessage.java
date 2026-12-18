package leaf.cosmere.allomancy.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.common.network.ICosmerePacket;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record MistStateMessage(long mistSeed, byte override) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<MistStateMessage> TYPE =
			new CustomPacketPayload.Type<>(Allomancy.rl("mist_state"));

	public static final StreamCodec<ByteBuf, MistStateMessage> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, MistStateMessage::mistSeed,
			ByteBufCodecs.BYTE, MistStateMessage::override,
			MistStateMessage::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() ->
				//local player level is the client level
				ScadrialCapability.get(context.player().level()).ifPresent(scadrial ->
				{
					if (scadrial instanceof ScadrialCapability capability)
					{
						capability.applyState(mistSeed, ScadrialCapability.overrideFrom(override));
					}
				}));
	}
}
