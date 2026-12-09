/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.patchouli;

import leaf.cosmere.patchouli.data.BookStuff;

import java.util.ArrayList;
import java.util.List;

public class PatchouliAviarCategory
{
	public static void collect(List<BookStuff.Category> categories, List<BookStuff.Entry> entries)
	{
		BookStuff.Category aviar = new BookStuff.Category(
				"aviar",
				"Of Birds and Bonds.$(br)" +
						"In this section, I shall explain all I have discovered about Aviar. While not typically found on this planet, world hoppers have been known to travel with these as companions, bringing knowledge of these creatures with them.",
				"aviar:fruit_of_patji");
		aviar.sortnum = 10;
		aviar.secret = false;
		categories.add(aviar);

		//Start a page list.
		List<BookStuff.Page> pages = new ArrayList<>();

		//aviar basics entry
		{
			BookStuff.Entry entry = new BookStuff.Entry("aviar_basics", aviar, "minecraft:book").setDisplayTitle("Aviar (Terminology)");
			entry.priority = true;
			entry.sortnum = 1;

			BookStuff.Page terminologyPage = new BookStuff.TextPage();
			terminologyPage.setTitle("Terminology");
			terminologyPage.setText("Some terminology:"
					+ "$(li) Aviar: A bird who has bonded a symbiote native to the planet 'First of the Sun', in the Drominad system.."
					+ "$(li) Fruit of Patji: A fruit from off world. Contains the symbiote that grants birds their abilities, turning them into Aviar."
					+ "$(li) Aviar Bond: A bond between an Aviar and a human. This bond allows the human to gain access to the Aviar's abilities."
			);
			pages.add(terminologyPage);
			pages.add(new BookStuff.EntityPage("", "", "aviar:aviar{Variant:0}"));
			entry.pages = pages.toArray(BookStuff.Page[]::new);
			pages.clear();
			entries.add(entry);
		}

		//Parrot Conversion
		{
			BookStuff.Entry entry = new BookStuff.Entry("how_to_get_aviar", aviar, "aviar:fruit_of_patji").setDisplayTitle("Fruit of Patji");
			entry.priority = false;
			entry.sortnum = 2;

			pages.add(
					new BookStuff.SpotlightPage(
							"A very rare fruit, native to the planet 'First of the Sun', in the Drominad system. It is said that the fruit contains a symbiote that can bond with a human, granting them their companions wondrous abilities." +
									"$(br)As this is not that planet, they're very hard to come by, with only the occaisional world hopper bringing them to this world." +
									"$(br)It is worth noting that the Fruit of Patji will not effect already tame parrots, rather you have to feed it to a parrot then tame the creature.",
							"aviar:fruit_of_patji"
					)
			);

			pages.add(new BookStuff.EntityPage(
					"For the cost of some emeralds (and a nether star), a wandering trader may be convinced to part with the rare fruit of Patji.",
					"Wandering Trader",
					"minecraft:wandering_trader"));


			entry.pages = pages.toArray(BookStuff.Page[]::new);
			pages.clear();
			entries.add(entry);
		}

		{
			BookStuff.Entry entry = new BookStuff.Entry("breed_abilities", aviar, "minecraft:writable_book").setDisplayTitle("Breed Abilities");
			entry.priority = false;
			entry.sortnum = 3;


			BookStuff.Page textPage = new BookStuff.TextPage();
			//the first page title is ignored
			//textPage.setTitle("Breeds");

			textPage.setText(
					"Strangely, the parrots around here appear to be compatible with the symbiote found within the fruit of Patji. $(br)$(br)" +
							"There are only a few known breeds nearby, but it seems that each different breed manifests a different ability."
			);
			pages.add(textPage);

			pages.add(new BookStuff.EntityPage("Grants Cognitive Concealment, hiding you from magic detection such as alllomantic bronze and white sand.", "", "aviar:aviar{Variant:0}"));
			pages.add(new BookStuff.EntityPage("Grants increased fortune and looting (but not chest loot luck)", "", "aviar:aviar{Variant:1}"));
			pages.add(new BookStuff.EntityPage("Grants doubled experience gain.", "", "aviar:aviar{Variant:2}"));
			pages.add(new BookStuff.EntityPage("Decreases incoming damage.", "", "aviar:aviar{Variant:3}"));
			pages.add(new BookStuff.EntityPage("Allows you to detect when mobs are targeting you.", "", "aviar:aviar{Variant:4}"));

			entry.pages = pages.toArray(BookStuff.Page[]::new);
			pages.clear();
			entries.add(entry);
		}

		//keeping a bonded bird safe
		{
			BookStuff.Entry entry = new BookStuff.Entry("aviar_care", aviar, "aviar:oak_aviar_perch").setDisplayTitle("Caring for Aviar");
			entry.priority = false;
			entry.sortnum = 4;

			BookStuff.Page knockoutPage = new BookStuff.TextPage();
			knockoutPage.setTitle("Knocked Out");
			knockoutPage.setText(
					"A bonded Aviar is hardier than it looks. A blow that would kill a common bird only knocks it out, and it lies still until it wakes.$(br)$(br)" +
							"Feed it seeds to help it recover, or carry it and it will come round in time. Only its owner can wake it or lift it. A sleeping Aviar grants no bond."
			);
			pages.add(knockoutPage);

			BookStuff.Page shoulderPage = new BookStuff.TextPage();
			shoulderPage.setTitle("On the Shoulder");
			shoulderPage.setText(
					"Aviar are well trained. They never hop onto your shoulder by itself. Sneak and use it with an empty main hand to lift it, and sneak and use a block with an empty main hand to set it down there.$(br)$(br)" +
							"Once carried it holds on through falls, water and blows, and only lets go when you sleep or take to the air."
			);
			pages.add(shoulderPage);

			pages.add(new BookStuff.CraftingPage(
					"A perch holds one bird safe from harm. Sneak and use it with an empty main hand to perch the bird on your shoulder, and again to take it back. A perched bird heals, wakes faster and still grants its bond nearby.",
					"aviar:oak_aviar_perch"));

			BookStuff.Page homePage = new BookStuff.TextPage();
			homePage.setTitle("A Place to Return");
			homePage.setText(
					"The last perch a bird sat on becomes its home. Any wood will do.$(br)$(br)" +
							"A knocked out bird returns to it when its owner is far away or logs off, if teleporting home is enabled in the config.$(br)$(br)" +
							"Breaking a perch, however it happens, sets its bird down where the perch stood, unharmed."
			);
			pages.add(homePage);

			entry.pages = pages.toArray(BookStuff.Page[]::new);
			pages.clear();
			entries.add(entry);
		}
	}
}
