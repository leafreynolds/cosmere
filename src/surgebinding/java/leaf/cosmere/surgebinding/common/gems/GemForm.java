/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

//a sphere is a sliver of gem in a glass marble,
// uncut is a whole stone,
// cut is a whole stone cut properly
public enum GemForm implements StringRepresentable
{
	SPHERE,
	UNCUT,
	CUT;

	public static final Codec<GemForm> CODEC = StringRepresentable.fromEnum(GemForm::values);

	@Override
	public String getSerializedName()
	{
		return name().toLowerCase(Locale.ROOT);
	}
}
