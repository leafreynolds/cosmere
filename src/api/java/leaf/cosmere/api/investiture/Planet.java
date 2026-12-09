/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum Planet implements StringRepresentable
{
	SCADRIAL(0),
	ROSHAR(1),
	SEL(2),
	NALTHIS(3),
	TALDAIN(4),
	FIRST_OF_THE_SUN(5),
	THRENODY(6),
	CANTICLE(7),
	LUMAR(8),
	YOLEN(9);

	public static final Codec<Planet> CODEC = StringRepresentable.fromEnum(Planet::values);
	public static final StreamCodec<ByteBuf, Planet> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(Planet::byId, Planet::getId);

	private final int id;

	Planet(int id)
	{
		this.id = id;
	}

	public int getId()
	{
		return id;
	}

	public static Planet byId(int id)
	{
		for (Planet planet : values())
		{
			if (planet.id == id)
			{
				return planet;
			}
		}
		return SCADRIAL;
	}

	@Override
	public String getSerializedName()
	{
		return name().toLowerCase(Locale.ROOT);
	}
}
