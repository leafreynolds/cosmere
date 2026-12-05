/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.items.ShardbladeSummons;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;


//the summon key going down or coming up, a dead blade needs it held
public record SummonShardblade(boolean held) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<SummonShardblade> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("summon_shardblade"));

	public static final SummonShardblade PRESS = new SummonShardblade(true);
	public static final SummonShardblade RELEASE = new SummonShardblade(false);

	public static final StreamCodec<ByteBuf, SummonShardblade> STREAM_CODEC =
			ByteBufCodecs.BOOL.map(SummonShardblade::new, SummonShardblade::held);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		if (context.player() instanceof ServerPlayer sender)
		{
			context.enqueueWork(() ->
			{
				if (held)
				{
					ShardbladeSummons.press(sender);
				}
				else
				{
					ShardbladeSummons.release(sender);
				}
			});
		}
	}
}
