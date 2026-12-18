/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum OathgateKind implements StringRepresentable
{
	CITY(false, false),
	URITHIRU(true, false),
	SHADESMAR_CITY(false, true),
	SHADESMAR_URITHIRU(true, true);

	public static final Codec<OathgateKind> CODEC = StringRepresentable.fromEnum(OathgateKind::values);

	private final boolean urithiru;
	private final boolean cognitive;

	private OathgateKind(boolean urithiru, boolean cognitive)
	{
		this.urithiru = urithiru;
		this.cognitive = cognitive;
	}

	public boolean urithiru()
	{
		return urithiru;
	}

	public boolean cognitive()
	{
		return cognitive;
	}

	@Override
	public String getSerializedName()
	{
		return name().toLowerCase(Locale.ROOT);
	}
}
