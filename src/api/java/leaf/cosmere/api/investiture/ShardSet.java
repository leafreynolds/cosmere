/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.EnumSet;
import java.util.List;

//one shard or a blend of them, kept as a bitmask of Shard bit ids
public record ShardSet(long bits)
{
	public static final ShardSet NONE = new ShardSet(0L);

	//merged shards are just blends
	public static final ShardSet HARMONY = of(Shard.PRESERVATION, Shard.RUIN);
	public static final ShardSet RETRIBUTION = of(Shard.HONOR, Shard.ODIUM);

	//before the shattering, every shard was part of ado
	public static final ShardSet ADONALSIUM = of(Shard.values());

	//saves as a list of names so datapacks can write ["preservation", "ruin"]
	public static final Codec<ShardSet> CODEC = Shard.CODEC.listOf().xmap(
			list -> of(list.toArray(Shard[]::new)),
			set -> List.copyOf(set.toEnumSet()));
	public static final StreamCodec<ByteBuf, ShardSet> STREAM_CODEC = ByteBufCodecs.VAR_LONG.map(ShardSet::new, ShardSet::bits);

	public static ShardSet of(Shard... shards)
	{
		long bits = 0L;
		for (Shard shard : shards)
		{
			bits |= shard.mask();
		}
		return new ShardSet(bits);
	}

	public boolean contains(Shard shard)
	{
		return (bits & shard.mask()) != 0;
	}

	//a store or device built for some shards accepts any blend that includes them
	//not 100% sure yet if devices should just work with any investiture, but players definitely need access first.
	public boolean containsAll(ShardSet other)
	{
		return (bits & other.bits) == other.bits;
	}

	public boolean isEmpty()
	{
		return bits == 0L;
	}

	public ShardSet with(ShardSet other)
	{
		return new ShardSet(bits | other.bits);
	}

	public EnumSet<Shard> toEnumSet()
	{
		EnumSet<Shard> set = EnumSet.noneOf(Shard.class);
		for (Shard shard : Shard.values())
		{
			if (contains(shard))
			{
				set.add(shard);
			}
		}
		return set;
	}
}
