package leaf.cosmere.sandmastery.common.network.packets;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.manifestation.MasteryBuilding;
import leaf.cosmere.sandmastery.common.utils.BuildGuide;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

//the whole build guide as edited in its screen
public record SetBuildGuideMessage(CompoundTag guide) implements ICosmerePacket
{
	//parts further than this from the master are dropped from where they were placed
	private static final double MAX_ANCHOR_DISTANCE = 64;

	public static final CustomPacketPayload.Type<SetBuildGuideMessage> TYPE =
			new CustomPacketPayload.Type<>(Sandmastery.rl("set_build_guide"));

	public static final StreamCodec<ByteBuf, SetBuildGuideMessage> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.COMPOUND_TAG, SetBuildGuideMessage::guide,
					SetBuildGuideMessage::new);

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
		context.enqueueWork(() -> SpiritwebCapability.get(sender).ifPresent(spiritweb ->
		{
			SandmasterySpiritwebSubmodule submodule = SandmasterySpiritwebSubmodule.get(spiritweb);
			submodule.setBuildGuide(validate(sender, submodule.getBuildGuide(), BuildGuide.Guide.load(guide), submodule.getAllocated(Taldain.Mastery.BUILDING)));
			spiritweb.syncToClients(null);
		}));
	}

	//the client's guide, kept to what the master's ribbons allow; it only moves parts it could see, and the server keeps the dimension
	public static BuildGuide.Guide validate(ServerPlayer sender, BuildGuide.Guide current, BuildGuide.Guide incoming, int ribbons)
	{
		boolean sameDimension = MasteryBuilding.inGuideDimension(sender, current);
		List<BuildGuide.Part> parts = new ArrayList<>();
		for (BuildGuide.Part part : incoming.parts())
		{
			boolean keep = part.placed() && sameDimension && part.anchor().distToCenterSqr(sender.position()) <= MAX_ANCHOR_DISTANCE * MAX_ANCHOR_DISTANCE;
			parts.add(keep ? part : part.placedAt(null, part.facing()));
		}
		BuildGuide.Guide guide = new BuildGuide.Guide(List.copyOf(parts), incoming.selected(), incoming.mode(), current.dimension());
		return BuildGuide.clamp(guide, ribbons);
	}
}
