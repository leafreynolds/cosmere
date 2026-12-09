package leaf.cosmere.sandmastery.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

//moves ribbons between dormant and a power (by ordinal) or the reserve
public record AllocateRibbonsMessage(int target, int delta) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<AllocateRibbonsMessage> TYPE =
			new CustomPacketPayload.Type<>(Sandmastery.rl("allocate_ribbons"));

	public static final StreamCodec<ByteBuf, AllocateRibbonsMessage> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, AllocateRibbonsMessage::target,
					ByteBufCodecs.VAR_INT, AllocateRibbonsMessage::delta,
					AllocateRibbonsMessage::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		if (!(context.player() instanceof ServerPlayer sender)
				|| target < SandmasterySpiritwebSubmodule.RESERVE
				|| target >= SandmasterySpiritwebSubmodule.POWERS.length)
		{
			return;
		}
		context.enqueueWork(() -> SpiritwebCapability.get(sender).ifPresent(spiritweb ->
				SandmasterySpiritwebSubmodule.get(spiritweb).allocate(target, Mth.clamp(delta, -64, 64), SandmasterySpiritwebSubmodule.getTotalRibbons(sender))));
	}
}
