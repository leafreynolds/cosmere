package leaf.cosmere.surgebinding.common.highstorm;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

//the few named places storms care about
//reads sites.json alone so the client never loads the whole map
public final class StormSites
{
	private static final String PATH = "/data/surgebinding/worldgen/roshar_map/sites.json";

	private StormSites()
	{
	}

	private static final class Lazy
	{
		private static final JsonObject PHYSICAL = read();
		public static final BlockPos URITHIRU = site("urithiru");
		private static final BlockPos AKINAH = site("akinah");
		private static final BlockPos KHARBRANTH = site("kharbranth");
		private static final BlockPos THAYLEN_CITY = site("thaylen_city");

		@Nullable
		private static BlockPos site(String name)
		{
			final JsonElement e = PHYSICAL == null ? null : PHYSICAL.get(name);
			if (e == null)
			{
				return null;
			}
			final JsonObject p = e.getAsJsonObject();
			return new BlockPos(p.get("x").getAsInt(), 0, p.get("z").getAsInt());
		}
	}

	@Nullable
	public static BlockPos urithiru()
	{
		return Lazy.URITHIRU;
	}

	@Nullable
	public static BlockPos akinah()
	{
		return Lazy.AKINAH;
	}

	@Nullable
	public static BlockPos kharbranth()
	{
		return Lazy.KHARBRANTH;
	}

	@Nullable
	public static BlockPos thaylenCity()
	{
		return Lazy.THAYLEN_CITY;
	}

	@Nullable
	private static JsonObject read()
	{
		try (InputStream in = StormSites.class.getResourceAsStream(PATH))
		{
			if (in == null)
			{
				return null;
			}
			final JsonObject root = JsonParser.parseReader(
					new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			final JsonElement physical = root.get("physical");
			return physical == null ? null : physical.getAsJsonObject();
		}
		catch (Exception e)
		{
			return null;
		}
	}
}
