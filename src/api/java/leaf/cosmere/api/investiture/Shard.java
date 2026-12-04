/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

//bit ids go over the network inside ShardSet, so don't change any numbers pls
public enum Shard implements StringRepresentable
{
	PRESERVATION(0),
	RUIN(1),
	ENDOWMENT(2),
	HONOR(3),
	ODIUM(4),
	CULTIVATION(5),
	DOMINION(6),
	DEVOTION(7),
	AUTONOMY(8),
	AMBITION(9),
	INVENTION(10),
	MERCY(11),
	VALOR(12),
	VIRTUOSITY(13),
	WHIMSY(14),
	REASON(15);

	public static final Codec<Shard> CODEC = StringRepresentable.fromEnum(Shard::values);

	private final int bit;

	Shard(int bit)
	{
		this.bit = bit;
	}

	public int getBit()
	{
		return bit;
	}

	public long mask()
	{
		return 1L << bit;
	}

	@Override
	public String getSerializedName()
	{
		return name().toLowerCase(Locale.ROOT);
	}
}
