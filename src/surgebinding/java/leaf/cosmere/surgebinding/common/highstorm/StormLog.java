package leaf.cosmere.surgebinding.common.highstorm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

//storms a ledger's holder saw, oldest first
public record StormLog(List<Entry> entries)
{
	public static final int MAX_ENTRIES = 128;
	public static final StormLog EMPTY = new StormLog(List.of());

	//day is when the wall reached x, z
	public record Entry(double day, int x, int z)
	{
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.DOUBLE.fieldOf("day").forGetter(Entry::day),
				Codec.INT.fieldOf("x").forGetter(Entry::x),
				Codec.INT.fieldOf("z").forGetter(Entry::z)
		).apply(i, Entry::new));

		public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.DOUBLE, Entry::day,
				ByteBufCodecs.VAR_INT, Entry::x,
				ByteBufCodecs.VAR_INT, Entry::z,
				Entry::new);
	}

	public static final Codec<StormLog> CODEC = Entry.CODEC.listOf()
			.xmap(StormLog::new, StormLog::entries);

	public static final StreamCodec<ByteBuf, StormLog> STREAM_CODEC =
			Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES))
					.map(StormLog::new, StormLog::entries);

	public StormLog
	{
		entries = List.copyOf(entries);
	}

	public int size()
	{
		return entries.size();
	}

	public boolean isEmpty()
	{
		return entries.isEmpty();
	}

	public Entry last()
	{
		return entries.get(entries.size() - 1);
	}

	//oldest dropped past the cap
	public StormLog with(Entry entry)
	{
		List<Entry> next = new ArrayList<>(entries);
		next.add(entry);
		next.sort((a, b) -> Double.compare(a.day(), b.day()));
		while (next.size() > MAX_ENTRIES)
		{
			next.remove(0);
		}
		return new StormLog(next);
	}

	public boolean hasSince(double day)
	{
		return !entries.isEmpty() && last().day() >= day;
	}
}
