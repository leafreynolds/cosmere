/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

//Information related to what a charge of investiture consists of.
//the shards it relates to, the planet it's connected to, whose it is, and the one power it's bound to if any
// ie preservation/scadrial/player/pewter
public record InvestitureKey(ShardSet shards, Optional<Planet> planet, Optional<UUID> identity,
                             Optional<ResourceLocation> power)
{
	public static final Codec<InvestitureKey> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ShardSet.CODEC.fieldOf("shards").forGetter(InvestitureKey::shards),
			Planet.CODEC.optionalFieldOf("planet").forGetter(InvestitureKey::planet),
			UUIDUtil.CODEC.optionalFieldOf("identity").forGetter(InvestitureKey::identity),
			ResourceLocation.CODEC.optionalFieldOf("power").forGetter(InvestitureKey::power)
	).apply(instance, InvestitureKey::new));

	public static final StreamCodec<ByteBuf, InvestitureKey> STREAM_CODEC = StreamCodec.composite(
			ShardSet.STREAM_CODEC, InvestitureKey::shards,
			ByteBufCodecs.optional(Planet.STREAM_CODEC), InvestitureKey::planet,
			ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), InvestitureKey::identity,
			ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), InvestitureKey::power,
			InvestitureKey::new);

	public static InvestitureKey of(ShardSet shards, Planet planet)
	{
		return new InvestitureKey(shards, Optional.of(planet), Optional.empty(), Optional.empty());
	}

	public InvestitureKey withIdentity(UUID owner)
	{
		return new InvestitureKey(shards, planet, Optional.of(owner), power);
	}

	public InvestitureKey withoutIdentity()
	{
		return new InvestitureKey(shards, planet, Optional.empty(), power);
	}

	public InvestitureKey boundTo(ResourceLocation powerId)
	{
		return new InvestitureKey(shards, planet, identity, Optional.of(powerId));
	}

	//blanking identity and connection is the only way to make investiture usable by anyone, anywhere
	public InvestitureKey purified()
	{
		return new InvestitureKey(shards, Optional.empty(), Optional.empty(), power);
	}

	public boolean isUnkeyed()
	{
		return identity.isEmpty();
	}

	public boolean isPurified()
	{
		return identity.isEmpty() && planet.isEmpty();
	}
}
