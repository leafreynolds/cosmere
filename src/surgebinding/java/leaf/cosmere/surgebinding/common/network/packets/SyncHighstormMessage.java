package leaf.cosmere.surgebinding.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

//everything a client needs to work out the storms itself
public record SyncHighstormMessage(long scheduleSeed, HighstormSettings settings, double offsetDays) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<SyncHighstormMessage> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("sync_highstorm"));

	public static final StreamCodec<ByteBuf, SyncHighstormMessage> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, SyncHighstormMessage::scheduleSeed,
			HighstormSettings.STREAM_CODEC, SyncHighstormMessage::settings,
			ByteBufCodecs.DOUBLE, SyncHighstormMessage::offsetDays,
			SyncHighstormMessage::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	//shadesmar shows signs of a highstorm when its passing through
	public static void send(ServerPlayer player)
	{
		RosharCapability.sky(player.level()).ifPresent(roshar ->
		{
			final HighstormSchedule schedule = roshar.schedule();
			if (schedule != null)
			{
				PacketDistributor.sendToPlayer(player, of(roshar, schedule));
			}
		});
	}

	public static void sendToAll(ServerLevel level)
	{
		RosharCapability.get(level).ifPresent(roshar ->
		{
			final HighstormSchedule schedule = roshar.schedule();
			if (schedule != null)
			{
				final SyncHighstormMessage message = of(roshar, schedule);
				PacketDistributor.sendToPlayersInDimension(level, message);
				final ServerLevel shadesmar = level.getServer().getLevel(SurgebindingDimensions.SHADESMAR_DIM_KEY);
				if (shadesmar != null)
				{
					PacketDistributor.sendToPlayersInDimension(shadesmar, message);
				}
			}
		});
	}

	private static SyncHighstormMessage of(IRoshar roshar, HighstormSchedule schedule)
	{
		return new SyncHighstormMessage(schedule.scheduleSeed(), schedule.settings(), roshar.stormOffsetDays());
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() -> RosharCapability.sky(context.player().level())
				.ifPresent(roshar -> roshar.applySync(scheduleSeed, settings, offsetDays)));
	}
}
