/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

//how well a whole gem was cut, rolled at the cutting station
public enum GemCut implements StringRepresentable
{
	FLAWED(0.5),
	FINE(1),
	//never leaks
	PERFECT(0);

	public static final Codec<GemCut> CODEC = StringRepresentable.fromEnum(GemCut::values);
	public static final StreamCodec<ByteBuf, GemCut> STREAM_CODEC =
			ByteBufCodecs.idMapper(i -> values()[i], GemCut::ordinal);

	private final double leakTimeScale;

	GemCut(double leakTimeScale)
	{
		this.leakTimeScale = leakTimeScale;
	}

	public double leakTimeScale()
	{
		return leakTimeScale;
	}

	@Override
	public String getSerializedName()
	{
		return name().toLowerCase(Locale.ROOT);
	}
}
