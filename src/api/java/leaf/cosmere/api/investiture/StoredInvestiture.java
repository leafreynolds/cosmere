/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * amount is in InvestitureUnits.
 *
 * @see leaf.cosmere.api.investiture.InvestitureUnits
 */
public record StoredInvestiture(InvestitureKey key, long amount)
{
	public static final Codec<StoredInvestiture> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			InvestitureKey.CODEC.fieldOf("key").forGetter(StoredInvestiture::key),
			Codec.LONG.fieldOf("amount").forGetter(StoredInvestiture::amount)
	).apply(instance, StoredInvestiture::new));

	public static final StreamCodec<ByteBuf, StoredInvestiture> STREAM_CODEC = StreamCodec.composite(
			InvestitureKey.STREAM_CODEC, StoredInvestiture::key,
			ByteBufCodecs.VAR_LONG, StoredInvestiture::amount,
			StoredInvestiture::new);

	public static final Codec<List<StoredInvestiture>> LIST_CODEC = CODEC.listOf();
	public static final StreamCodec<ByteBuf, List<StoredInvestiture>> LIST_STREAM_CODEC = STREAM_CODEC.apply(ByteBufCodecs.list());

	public StoredInvestiture withAmount(long newAmount)
	{
		return new StoredInvestiture(key, newAmount);
	}
}
