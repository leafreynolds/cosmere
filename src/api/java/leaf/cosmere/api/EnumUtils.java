/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api;

import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collector;
import java.util.stream.Collectors;

//constant static enum arrays for enums in api that get used often. Save memory allocation where possible
public class EnumUtils
{
	//cosmere
	public static final Metals.MetalType[] METAL_TYPES = Metals.MetalType.values();

	//roshar
	public static final Roshar.RadiantOrder[] RADIANT_ORDERS = Roshar.RadiantOrder.values();
	public static final Roshar.Gemstone[] GEMSTONE_TYPES = Roshar.Gemstone.values();
	public static final Roshar.Gemstone[] GEMSTONE_TYPES_ORE = {Roshar.Gemstone.SMOKESTONE, Roshar.Gemstone.RUBY, Roshar.Gemstone.DIAMOND, Roshar.Gemstone.GARNET, Roshar.Gemstone.ZIRCON, Roshar.Gemstone.TOPAZ, Roshar.Gemstone.HELIODOR};
	public static final Roshar.GemSize[] GEM_SIZES = Roshar.GemSize.values();
	public static final Roshar.Surges[] SURGES = Roshar.Surges.values();

	//yes I know it's a vanilla enum
	public static final Direction[] DIRECTIONS = Direction.values();

	//enum hash codes change every launch, a plain toMap made registration and datagen order random
	//so instead we do this, so that datagen doesn't change the ordering in json files every time we run it
	public static <K extends Enum<K>, V> Collector<K, ?, Map<K, V>> toEnumMap(
			Class<K> type,
			Function<K, V> value)
	{
		return Collectors.toMap(Function.identity(), value, (a, b) -> a, () -> new EnumMap<>(type));
	}
}
