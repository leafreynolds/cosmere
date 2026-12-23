/*
 * File created ~ 23 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.AllomancySpiritwebSubmodule;
import leaf.cosmere.allomancy.common.utils.SteelFlightHelper;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.network.ICosmerePacket;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Collections;
import java.util.List;

public record SyncSteelFlightMessage(
		boolean flightModeActive,
		boolean pushing,
		Vec3 desiredDir,
		List<Vec3> blockAnchors,
		List<Integer> entityAnchors,
		int weight) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<SyncSteelFlightMessage> TYPE =
			new CustomPacketPayload.Type<>(Allomancy.rl("sync_steel_flight"));

	private static final StreamCodec<ByteBuf, Vec3> VEC3_CODEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, Vec3::x,
			ByteBufCodecs.DOUBLE, Vec3::y,
			ByteBufCodecs.DOUBLE, Vec3::z,
			Vec3::new);

	public static final StreamCodec<ByteBuf, SyncSteelFlightMessage> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SyncSteelFlightMessage::flightModeActive,
			ByteBufCodecs.BOOL, SyncSteelFlightMessage::pushing,
			VEC3_CODEC, SyncSteelFlightMessage::desiredDir,
			VEC3_CODEC.apply(ByteBufCodecs.list(SteelFlightHelper.MAX_SYNCED_ANCHORS)), SyncSteelFlightMessage::blockAnchors,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(SteelFlightHelper.MAX_SYNCED_ANCHORS)), SyncSteelFlightMessage::entityAnchors,
			ByteBufCodecs.VAR_INT, SyncSteelFlightMessage::weight,
			SyncSteelFlightMessage::new);

	public static SyncSteelFlightMessage inactive()
	{
		return new SyncSteelFlightMessage(false, false, Vec3.ZERO, Collections.emptyList(), Collections.emptyList(), 1);
	}

	public static SyncSteelFlightMessage idleActive()
	{
		return new SyncSteelFlightMessage(true, false, Vec3.ZERO, Collections.emptyList(), Collections.emptyList(), 1);
	}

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
		context.enqueueWork(() ->
				SpiritwebCapability.get(sender).ifPresent(cap ->
				{
					AllomancySpiritwebSubmodule allo = AllomancySpiritwebSubmodule.getSubmodule(cap);
					if (allo == null)
					{
						return;
					}
					allo.setSteelFlightState(
							flightModeActive,
							pushing,
							desiredDir,
							blockAnchors,
							entityAnchors,
							weight);
				}));
	}
}
