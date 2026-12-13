package leaf.cosmere.surgebinding.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.client.LashingMarkers;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

//the server owns a radiant's Lashings; their client only needs them to mark them on screen
public record SyncSelfLashings(List<SurgeGravitation.Lashing> lashings) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<SyncSelfLashings> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("sync_self_lashings"));

	private static final StreamCodec<ByteBuf, SurgeGravitation.Lashing> LASHING_CODEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, lashing -> lashing.direction().x,
			ByteBufCodecs.DOUBLE, lashing -> lashing.direction().y,
			ByteBufCodecs.DOUBLE, lashing -> lashing.direction().z,
			ByteBufCodecs.DOUBLE, SurgeGravitation.Lashing::weight,
			(x, y, z, weight) -> new SurgeGravitation.Lashing(new Vec3(x, y, z), weight));

	public static final StreamCodec<ByteBuf, SyncSelfLashings> STREAM_CODEC =
			LASHING_CODEC.apply(ByteBufCodecs.list()).map(SyncSelfLashings::new, SyncSelfLashings::lashings);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() -> LashingMarkers.set(lashings));
	}
}
