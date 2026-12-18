package leaf.cosmere.surgebinding.common.highstorm;

//one trip of the storm round the planet, times in roshar days
public record Lap(int index, double start, double gap, double end, boolean forced, boolean active, double hours, double power)
{
	//how long a place spends inside the storm
	public double days()
	{
		return hours / 20.0;
	}
}
