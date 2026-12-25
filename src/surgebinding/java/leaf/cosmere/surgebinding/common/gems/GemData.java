/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.api.Roshar;

import java.util.Arrays;
import java.util.Locale;

//what makes an item a gem, volume is counted in chips of gem
//{ "gem": "emerald", "form": "uncut", "volume": 180 }
public record GemData(Roshar.Gemstone gem, GemForm form, int volume)
{
	public static final Codec<Roshar.Gemstone> GEMSTONE_CODEC = Codec.STRING.comapFlatMap(
			name -> Arrays.stream(Roshar.Gemstone.values())
					.filter(gem -> gem.getName().equals(name.toLowerCase(Locale.ROOT)))
					.findFirst()
					.map(DataResult::success)
					.orElseGet(() -> DataResult.error(() -> "Unknown gem " + name)),
			Roshar.Gemstone::getName);

	public static final Codec<GemData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			GEMSTONE_CODEC.fieldOf("gem").forGetter(GemData::gem),
			GemForm.CODEC.fieldOf("form").forGetter(GemData::form),
			Codec.intRange(1, Integer.MAX_VALUE).fieldOf("volume").forGetter(GemData::volume)
	).apply(instance, GemData::new));
}
