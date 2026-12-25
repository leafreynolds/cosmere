package leaf.cosmere.sandmastery.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

//a master's ribbon state, for their own HUD and for everyone drawing their ribbons
public record SyncRibbonsMessage(int entityId, CompoundTag ribbons) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<SyncRibbonsMessage> TYPE =
			new CustomPacketPayload.Type<>(Sandmastery.rl("sync_ribbons"));

	public static final StreamCodec<ByteBuf, SyncRibbonsMessage> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, SyncRibbonsMessage::entityId,
					ByteBufCodecs.COMPOUND_TAG, SyncRibbonsMessage::ribbons,
					SyncRibbonsMessage::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() ->
		{
			//the master named in the message, which is not always us
			if (context.player().level().getEntity(entityId) instanceof LivingEntity master)
			{
				SpiritwebCapability.get(master).ifPresent(spiritweb -> SandmasterySpiritwebSubmodule.get(spiritweb).readRibbonSync(ribbons));
			}
		});
	}
}
