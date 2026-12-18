package leaf.cosmere.surgebinding.common.network.packets;

import leaf.cosmere.common.network.ICosmerePacket;
import leaf.cosmere.surgebinding.client.gui.OathgateScreen;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.OathgateLampBlock;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record OpenOathgateScreenMessage(BlockPos keyhole, Component gate, String here, boolean shadesmar,
                                  List<Lamp> lamps, List<Option> options) implements ICosmerePacket
{
	public static final CustomPacketPayload.Type<OpenOathgateScreenMessage> TYPE =
			new CustomPacketPayload.Type<>(Surgebinding.rl("open_oathgate_screen"));

	public static final StreamCodec<RegistryFriendlyByteBuf, OpenOathgateScreenMessage> STREAM_CODEC =
			StreamCodec.of(OpenOathgateScreenMessage::write, OpenOathgateScreenMessage::read);

	public record Lamp(int gem, int light)
	{
	}

	public record Option(String target, int problem, long available, long cost, long drain)
	{
		public boolean reachable()
		{
			return problem < 0;
		}

		public boolean canGo()
		{
			return reachable() && available >= cost;
		}
	}

	public static OpenOathgateScreenMessage of(ServerLevel level, BlockPos keyhole, String here, int ideal)
	{
		List<Option> options = new ArrayList<>();
		OathgateTravel.Frame frame = null;
		for (String target : OathgateSites.LOCATIONS)
		{
			OathgateTravel.Plan plan = OathgateTravel.plan(level, keyhole, target, true, ideal, true);
			frame = plan.from() != null ? plan.from() : frame;
			int problem = plan.problem() == null ? -1 : plan.problem().ordinal();
			options.add(new Option(target, problem, plan.available(), plan.cost(), plan.drain()));
		}
		List<Lamp> lamps = new ArrayList<>();
		if (frame != null)
		{
			for (BlockPos p : frame.lamps())
			{
				BlockState state = level.getBlockState(p);
				if (state.hasProperty(OathgateLampBlock.GEM))
				{
					lamps.add(new Lamp(state.getValue(OathgateLampBlock.GEM), state.getValue(OathgateLampBlock.LIGHT)));
				}
			}
		}
		boolean shadesmar = level.dimension() == SurgebindingDimensions.SHADESMAR_DIM_KEY;
		return new OpenOathgateScreenMessage(keyhole, OathgateTravel.gateName(level, keyhole), here, shadesmar,
				List.copyOf(lamps), List.copyOf(options));
	}

	public Option option(String target)
	{
		return options.stream().filter(o -> o.target.equals(target)).findFirst().orElseThrow();
	}

	private static void write(RegistryFriendlyByteBuf buf, OpenOathgateScreenMessage msg)
	{
		buf.writeBlockPos(msg.keyhole);
		ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, msg.gate);
		buf.writeUtf(msg.here);
		buf.writeBoolean(msg.shadesmar);
		buf.writeVarInt(msg.lamps.size());
		for (Lamp l : msg.lamps)
		{
			buf.writeVarInt(l.gem);
			buf.writeVarInt(l.light);
		}
		buf.writeVarInt(msg.options.size());
		for (Option o : msg.options)
		{
			buf.writeUtf(o.target);
			buf.writeVarInt(o.problem);
			buf.writeVarLong(o.available);
			buf.writeVarLong(o.cost);
			buf.writeVarLong(o.drain);
		}
	}

	private static OpenOathgateScreenMessage read(RegistryFriendlyByteBuf buf)
	{
		BlockPos keyhole = buf.readBlockPos();
		Component gate = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
		String here = buf.readUtf();
		boolean shadesmar = buf.readBoolean();
		int lampCount = buf.readVarInt();
		List<Lamp> lamps = new ArrayList<>(lampCount);
		for (int i = 0; i < lampCount; i++)
		{
			lamps.add(new Lamp(buf.readVarInt(), buf.readVarInt()));
		}
		int n = buf.readVarInt();
		List<Option> options = new ArrayList<>(n);
		for (int i = 0; i < n; i++)
		{
			options.add(new Option(buf.readUtf(), buf.readVarInt(), buf.readVarLong(),
					buf.readVarLong(), buf.readVarLong()));
		}
		return new OpenOathgateScreenMessage(keyhole, gate, here, shadesmar, List.copyOf(lamps), List.copyOf(options));
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
	{
		return TYPE;
	}

	@Override
	public void handle(IPayloadContext context)
	{
		context.enqueueWork(() -> OathgateScreen.open(this));
	}
}
