package com.shatteredpixel.shatteredpixeldungeon;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.ArmoredStatue;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GoldenMimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Statue;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Dewdrop;
import com.shatteredpixel.shatteredpixeldungeon.items.EnergyCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap.Type;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CeremonialCandle;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Embers;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.Trinket;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.HeroSelectScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.watabou.utils.Random;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

public class SeedFinder {
	enum Condition {ANY, ALL}
	enum FINDING {STOP,CONTINUE}

	public static FINDING findingStatus = FINDING.STOP;

	public static class Options {
		public static int floors;
		public static Condition condition;
		public static long seed;
	}

	public interface ProgressCallback {
		void onProgress(int testedCount);
	}

	public static class SearchResult {
		public final boolean found;
		public final String seedCode;
		public final long numericSeed;
		public final int testedCount;
		public final String logText;

		public SearchResult(boolean found, String seedCode, long numericSeed, int testedCount, String logText) {
			this.found = found;
			this.seedCode = seedCode;
			this.numericSeed = numericSeed;
			this.testedCount = testedCount;
			this.logText = logText;
		}
	}

	static class HeapItem {
		public Item item;
		public Heap heap;

		public HeapItem(Item item, Heap heap) {
			this.item = item;
			this.heap = heap;
		}
	}

	List<Class<? extends Item>> blacklist;
	ArrayList<String> itemList;
	List<Class<?>> classList;

	private void addTextItems(String caption, ArrayList<HeapItem> items, StringBuilder builder) {
		if (!items.isEmpty()) {
			builder.append(caption).append(":\n");

			for (HeapItem item : items) {
				Item i = item.item;
				Heap h = item.heap;
				String itemName = i.title();

				if (classList != null && classList.contains(i.getClass())) {
					itemName = "_" + itemName + "_";
				} else if (itemList != null && !itemList.isEmpty()) {
					for (int j = 0; j < itemList.size(); j++) {
						String wantingItem = itemList.get(j);
						boolean precise = wantingItem.startsWith("\"")&&wantingItem.endsWith("\"");
						if (precise) {
							wantingItem = wantingItem.replaceAll("\"","");
						} else {
							wantingItem = wantingItem.replaceAll(" ", "");
						}
						if (!precise && i.title().replaceAll(" ","").contains(wantingItem) ||
								precise && i.title().equals(wantingItem)) {
							itemName = "_" + itemName + "_";
						}
					}
				}

				if (((i instanceof Armor && ((Armor) i).hasGoodGlyph()) ||
						(i instanceof Weapon && ((Weapon) i).hasGoodEnchant()) ||
						(i instanceof Ring) || (i instanceof Wand)) && i.cursed) {
					builder.append("- ").append(Messages.get(this, "cursed")).append(" ").append(itemName.toLowerCase());
				} else {
					builder.append("- ").append(itemName.toLowerCase());
				}

				if (h.type != Type.HEAP)
					builder.append(" (").append(h.title().toLowerCase()).append(")");

				builder.append("\n");
			}

			builder.append("\n");
		}
	}

	private void addTextQuest(String caption, ArrayList<Item> items, StringBuilder builder) {
		if (!items.isEmpty()) {
			builder.append(caption).append(":\n");

			for (Item i : items) {
				String itemName = i.title();

				if (classList != null && classList.contains(i.getClass())) {
					itemName = "_" + itemName + "_";
				} else if (itemList != null && !itemList.isEmpty()) {
					for (int j = 0; j < itemList.size(); j++) {
						String wantingItem = itemList.get(j);
						boolean precise = wantingItem.startsWith("\"")&&wantingItem.endsWith("\"");
						if (precise) {
							wantingItem = wantingItem.replaceAll("\"","");
						} else {
							wantingItem = wantingItem.replaceAll(" ", "");
						}
						if (!precise && i.title().replaceAll(" ","").contains(wantingItem) ||
								precise && i.title().equals(wantingItem)) {
							itemName = "_" + itemName + "_";
						}
					}
				}

				if (i.cursed)
					builder.append("- "+ Messages.get(this, "cursed") +" ").append(itemName.toLowerCase()).append("\n");
				else
					builder.append("- ").append(itemName.toLowerCase()).append("\n");
			}

			builder.append("\n");
		}
	}

	public void findSeed(boolean stop){
		if(!stop){
			findingStatus = FINDING.STOP;
		}
	}

	public static void stopFindSeed(){
		findingStatus = FINDING.STOP;
	}

	public String findSeed(String[] wanted, int floor) {
		SearchResult res = findSeedResult(wanted, floor, null);
		return res.logText;
	}

	public SearchResult findSeedResult(String[] wanted, int floor, ProgressCallback progressCallback) {
		itemList = new ArrayList<>();
		if (wanted != null) {
			for (String w : wanted) {
				if (w != null) {
					String trimmed = w.trim();
					if (!trimmed.isEmpty()) {
						itemList.add(trimmed);
					}
				}
			}
		}

		if (itemList.isEmpty()) {
			return new SearchResult(false, "", -1, 0, "NONE");
		}

		String previousCustomSeed = SPDSettings.customSeed();
		findingStatus = FINDING.CONTINUE;
		Options.condition = Condition.ALL;

		String result = "NONE";
		String foundCode = "";
		long foundNumeric = -1;
		boolean found = false;
		int i = 0;

		try {
			for (; i < DungeonSeed.TOTAL_SEEDS && findingStatus == FINDING.CONTINUE && !Thread.currentThread().isInterrupted(); i++) {
				if (progressCallback != null && (i % 10 == 0)) {
					progressCallback.onProgress(i + 1);
				}
				long seed = DungeonSeed.randomSeed();
				if (testSeedALL(Long.toString(seed), floor)) {
					found = true;
					foundNumeric = seed;
					foundCode = DungeonSeed.convertToCode(seed);
					result = logSeedItems(Long.toString(seed), floor);
					i++;
					break;
				}
			}
		} finally {
			SPDSettings.customSeed(previousCustomSeed);
			findingStatus = FINDING.STOP;
		}

		String fullText = result + "\n\n[ " + Messages.get(this, "found", i) + " ]";
		return new SearchResult(found, foundCode, foundNumeric, i, fullText);
	}

	public SearchResult findSeedByClasses(List<Class<?>> wantedClasses, int floor, ProgressCallback progressCallback) {
		classList = new ArrayList<>();
		if (wantedClasses != null) {
			for (Class<?> cls : wantedClasses) {
				if (cls != null && !classList.contains(cls)) {
					classList.add(cls);
				}
			}
		}

		if (classList.isEmpty()) {
			return new SearchResult(false, "", -1, 0, "NONE");
		}

		String previousCustomSeed = SPDSettings.customSeed();
		findingStatus = FINDING.CONTINUE;
		Options.condition = Condition.ALL;

		String result = "NONE";
		String foundCode = "";
		long foundNumeric = -1;
		boolean found = false;
		int i = 0;

		try {
			for (; i < DungeonSeed.TOTAL_SEEDS && findingStatus == FINDING.CONTINUE && !Thread.currentThread().isInterrupted(); i++) {
				if (progressCallback != null && (i % 10 == 0)) {
					progressCallback.onProgress(i + 1);
				}
				long seed = DungeonSeed.randomSeed();
				if (testSeedClasses(Long.toString(seed), floor)) {
					found = true;
					foundNumeric = seed;
					foundCode = DungeonSeed.convertToCode(seed);
					result = logSeedItems(Long.toString(seed), floor);
					i++;
					break;
				}
			}
		} finally {
			SPDSettings.customSeed(previousCustomSeed);
			findingStatus = FINDING.STOP;
		}

		String fullText = result + "\n\n[ " + Messages.get(this, "found", i) + " ]";
		return new SearchResult(found, foundCode, foundNumeric, i, fullText);
	}

	private boolean testSeedClasses(String seed, int floors) {
		SPDSettings.customSeed(seed);
		Dungeon.initSeed();
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		Dungeon.init();

		boolean[] itemsFound = new boolean[classList.size()];
		Arrays.fill(itemsFound, false);

		ArrayList<HeapItem> trinkets = getTrinkets();
		for (int k = 0; k < trinkets.size(); k++) {
			Class<?> cls = trinkets.get(k).item.getClass();
			for (int j = 0; j < classList.size(); j++) {
				if (!itemsFound[j] && classList.get(j) == cls) {
					itemsFound[j] = true;
				}
			}
		}

		for (int i = 0; i < floors; i++) {
			Level l = Dungeon.newLevel();
			ArrayList<Heap> heaps = new ArrayList<>(l.heaps.valueList());
			heaps.addAll(getMobDrops(l));

			if (Ghost.Quest.armor != null) {
				markClassFound(Ghost.Quest.armor.getClass(), itemsFound);
			}
			if (Ghost.Quest.weapon != null) {
				markClassFound(Ghost.Quest.weapon.getClass(), itemsFound);
			}
			if (Wandmaker.Quest.wand1 != null) {
				markClassFound(Wandmaker.Quest.wand1.getClass(), itemsFound);
				markClassFound(Wandmaker.Quest.wand2.getClass(), itemsFound);
			}
			if (Imp.Quest.reward != null) {
				markClassFound(Imp.Quest.reward.getClass(), itemsFound);
			}

			for (Heap h : heaps) {
				for (Item item : h.items) {
					markClassFound(item.getClass(), itemsFound);
				}
			}

			if (areAllTrue(itemsFound)) {
				return true;
			}
			Dungeon.depth++;
		}
		return false;
	}

	private void markClassFound(Class<?> cls, boolean[] itemsFound) {
		for (int j = 0; j < classList.size(); j++) {
			if (!itemsFound[j] && classList.get(j) == cls) {
				itemsFound[j] = true;
			}
		}
	}

	private ArrayList<Heap> getMobDrops(Level l) {
		ArrayList<Heap> heaps = new ArrayList<>();

		for (Mob m : l.mobs) {
			if (m instanceof ArmoredStatue) {
				Heap h = new Heap();
				h.items = new LinkedList<>();
				h.items.add(((ArmoredStatue) m).armor.identify());
				h.items.add(((ArmoredStatue) m).weapon.identify());
				h.type = Type.STATUE;
				heaps.add(h);
			}

			else if (m instanceof Statue) {
				Heap h = new Heap();
				h.items = new LinkedList<>();
				h.items.add(((Statue) m).weapon.identify());
				h.type = Type.STATUE;
				heaps.add(h);
			}

			else if (m instanceof Mimic) {
				Heap h = new Heap();
				h.items = new LinkedList<>();

				for (Item item : ((Mimic) m).items)
					h.items.add(item.identify());

				if (m instanceof GoldenMimic) h.type = Type.GOLDEN_MIMIC;
				else if (m instanceof CrystalMimic) h.type = Type.CRYSTAL_MIMIC;
				else h.type = Type.MIMIC;
				heaps.add(h);
			}
		}

		return heaps;
	}

	private ArrayList<HeapItem> getTrinkets() {
		TrinketCatalyst cata = new TrinketCatalyst();
		final int NUM_TRINKETS = TrinketCatalyst.WndTrinket.NUM_TRINKETS;

		// roll new trinkets if trinkets were not already rolled
		while (cata.rolledTrinkets.size() < NUM_TRINKETS) {
			cata.rolledTrinkets.add((Trinket) Generator.random(Generator.Category.TRINKET));
		}

		ArrayList<HeapItem> trinkets = new ArrayList<>();

		for (int i = 0; i < NUM_TRINKETS; i++) {
			Heap h = new Heap();
			h.type = Heap.Type.CATALYST;
			trinkets.add(new HeapItem(cata.rolledTrinkets.get(i), h));
		}

		return trinkets;
	}

	private boolean testSeedALL(String seed, int floors) {
		SPDSettings.customSeed(seed);
		Dungeon.initSeed();
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		Dungeon.init();

		boolean[] itemsFound = new boolean[itemList.size()];
		Arrays.fill(itemsFound, false);

		ArrayList<HeapItem> trinkets = getTrinkets();
		for (int k = 0; k < trinkets.size(); k++) {
			for (int j = 0; j < itemList.size(); j++) {
				String wantingItem = itemList.get(j);
				boolean precise = wantingItem.startsWith("\"")&&wantingItem.endsWith("\"");
				if(precise){
					wantingItem = wantingItem.replaceAll("\"","");
				}else{
					wantingItem = wantingItem.replaceAll(" ", "");
				}
				String trinketTitle = trinkets.get(k).item.title().toLowerCase();
				if (!precise && trinketTitle.replaceAll(" ","").contains(wantingItem) ||
						precise && trinketTitle.equals(wantingItem)) {
					if (!itemsFound[j]) {
						itemsFound[j] = true;
						break;
					}
				}
			}
		}

		for (int i = 0; i < floors; i++) {
			Level l = Dungeon.newLevel();

			ArrayList<Heap> heaps = new ArrayList<>(l.heaps.valueList());
			heaps.addAll(getMobDrops(l));

			if(Ghost.Quest.armor != null){
				for (int j = 0; j < itemList.size(); j++) {
					String wantingItem = itemList.get(j);
					boolean precise = wantingItem.startsWith("\"")&&wantingItem.endsWith("\"");
					if(precise){
						wantingItem = wantingItem.replaceAll("\"","");
					}else{
						wantingItem = wantingItem.replaceAll(" ", "");
					}
					if (!precise&&Ghost.Quest.armor.identify().title().toLowerCase().replaceAll(" ","").contains(wantingItem) || precise&& Ghost.Quest.armor.identify().title().toLowerCase().equals(wantingItem)) {
						if (!itemsFound[j]) {
							itemsFound[j] = true;
							break;
						}
					}
				}
			}
			if(Wandmaker.Quest.wand1 != null){
				for (int j = 0; j < itemList.size(); j++) {
					String wantingItem = itemList.get(j);
					String wand1 = Wandmaker.Quest.wand1.identify().title().toLowerCase();
					String wand2 = Wandmaker.Quest.wand2.identify().title().toLowerCase();
					boolean precise = wantingItem.startsWith("\"") && wantingItem.endsWith("\"");
					if(precise){
						wantingItem = wantingItem.replaceAll("\"","");
						if (wand1.equals(wantingItem) || wand2.equals(wantingItem)) {
							if (!itemsFound[j]) {
								itemsFound[j] = true;
								break;
							}
						}
					}else{
						wantingItem = wantingItem.replaceAll(" ", "");
						wand1 = wand1.replaceAll(" ","");
						wand2 = wand2.replaceAll(" ","");
						if (wand1.contains(wantingItem) || wand2.contains(wantingItem)) {
							if (!itemsFound[j]) {
								itemsFound[j] = true;
								break;
							}
						}
					}
					if (Wandmaker.Quest.type == 1 && Messages.get(this, "corpsedust").contains(wantingItem.replaceAll(" ",""))){
						if (!itemsFound[j]) {
							itemsFound[j] = true;
							break;
						}
					} else if (Wandmaker.Quest.type == 2 && Messages.get(this, "embers").contains(wantingItem.replaceAll(" ",""))){
						if (!itemsFound[j]) {
							itemsFound[j] = true;
							break;
						}
					} else if (Wandmaker.Quest.type == 3 && Messages.get(this, "rotberry").contains(wantingItem.replaceAll(" ",""))){
						if (!itemsFound[j]) {
							itemsFound[j] = true;
							break;
						}
					}
				}
			}
			if (Imp.Quest.reward != null){
				for (int j = 0; j < itemList.size(); j++) {
					String wantingItem = itemList.get(j);
					boolean precise = wantingItem.startsWith("\"")&&wantingItem.endsWith("\"");
					String ring = Imp.Quest.reward.identify().title().toLowerCase();
					if (!precise&&ring.replaceAll(" ","").contains(wantingItem.replaceAll(" ",""))
							||
							precise&& ring.equals(wantingItem)) {
						if (!itemsFound[j]) {
							itemsFound[j] = true;
							break;
						}
					}
				}
			}

			for (Heap h : heaps) {
				for (Item item : h.items) {
					item.identify();
					String itemName = item.title().toLowerCase();

					for (int j = 0; j < itemList.size(); j++) {
						String wantingItem = itemList.get(j);
						boolean precise = wantingItem.startsWith("\"")&&wantingItem.endsWith("\"");
						if (!precise&&itemName.replaceAll(" ","").contains(wantingItem.replaceAll(" ",""))
								|| precise&& itemName.equals(wantingItem.replaceAll("\"", ""))) {
							if (!itemsFound[j]) {
								itemsFound[j] = true;
								break;
							}
						}
					}
				}
			}

			if (areAllTrue(itemsFound)){
				return true;
			}
			Dungeon.depth++;
		}
		return false;
	}

	private static boolean areAllTrue(boolean[] array)
	{
		for(boolean b : array) if (!b) return false;
		return true;
	}

	public String logSeedItems(String seed, int floors) {
		for (GamesInProgress.Info info : GamesInProgress.checkAll()){
			if (info.seed == DungeonSeed.convertFromText(seed)){
				return Messages.get(this, "already_playing");
			}
		}

		SPDSettings.customSeed(seed);
		Dungeon.initSeed();
		GamesInProgress.selectedClass = HeroClass.WARRIOR;
		Dungeon.init();
		StringBuilder result = new StringBuilder(Messages.get(this, "result", DungeonSeed.convertToCode(Dungeon.seed), Dungeon.seed)+":\n\n");

		blacklist = Arrays.asList(Gold.class, Dewdrop.class, IronKey.class, GoldenKey.class, CrystalKey.class, EnergyCrystal.class,
				CorpseDust.class, Embers.class, CeremonialCandle.class, Pickaxe.class);
		ArrayList<HeapItem> trinkets = getTrinkets();
		addTextItems(appendCaption(Messages.get(this, "trinket")), trinkets, result);

		for (int i = 0; i < floors; i++) {
			result.append("\n_----- ").append(Long.toString(Dungeon.depth)).append(Messages.get(this, "floor")).append(" -----_\n\n");

			Level l = Dungeon.newLevel();
			ArrayList<Heap> heaps = new ArrayList<>(l.heaps.valueList());
			StringBuilder builder = new StringBuilder();

			ArrayList<HeapItem> scrolls = new ArrayList<>();
			ArrayList<HeapItem> potions = new ArrayList<>();
			ArrayList<HeapItem> equipment = new ArrayList<>();
			ArrayList<HeapItem> rings = new ArrayList<>();
			ArrayList<HeapItem> artifacts = new ArrayList<>();
			ArrayList<HeapItem> wands = new ArrayList<>();
			ArrayList<HeapItem> others = new ArrayList<>();
			ArrayList<HeapItem> forSales = new ArrayList<>();

			// list quest rewards
			if (Ghost.Quest.armor != null) {
				ArrayList<Item> rewards = new ArrayList<>();
				rewards.add(Ghost.Quest.armor.identify());
				rewards.add(Ghost.Quest.weapon.identify());
				Ghost.Quest.complete();

				addTextQuest(appendCaption(Messages.get(this, "sad_ghost_reward")), rewards, builder);
			}

			if (Wandmaker.Quest.wand1 != null) {
				ArrayList<Item> rewards = new ArrayList<>();
				rewards.add(Wandmaker.Quest.wand1.identify());
				rewards.add(Wandmaker.Quest.wand2.identify());
				Wandmaker.Quest.complete();

				builder.append(appendCaption(Messages.get(this, "wandmaker_need"))+":\n");


				switch (Wandmaker.Quest.type) {
					case 1: default:
						builder.append(Messages.get(this, "corpsedust")).append("\n\n");
						break;
					case 2:
						builder.append(Messages.get(this, "embers")).append("\n\n");
						break;
					case 3:
						builder.append(Messages.get(this, "rotberry")).append("\n\n");
				}

				addTextQuest(appendCaption(Messages.get(this, "wandmaker_reward")), rewards, builder);
			}

			if (Imp.Quest.reward != null) {
				ArrayList<Item> rewards = new ArrayList<>();
				rewards.add(Imp.Quest.reward.identify());
				Imp.Quest.complete();

				addTextQuest(appendCaption(Messages.get(this, "imp_reward")), rewards, builder);
			}

			heaps.addAll(getMobDrops(l));

			// list items
			for (Heap h : heaps) {
				for (Item item : h.items) {
					item.identify();

					if (h.type == Type.FOR_SALE) forSales.add(new HeapItem(item, h));
					else if (blacklist.contains(item.getClass())) continue;
					else if (item instanceof Scroll) scrolls.add(new HeapItem(item, h));
					else if (item instanceof Potion) potions.add(new HeapItem(item, h));
					else if (item instanceof MeleeWeapon || item instanceof Armor) equipment.add(new HeapItem(item, h));
					else if (item instanceof Ring) rings.add(new HeapItem(item, h));
					else if (item instanceof Artifact) artifacts.add(new HeapItem(item, h));
					else if (item instanceof Wand) wands.add(new HeapItem(item, h));
					else others.add(new HeapItem(item, h));
				}
			}

			addTextItems(appendCaption(Messages.get(this, "scrolls")), 	scrolls, builder);
			addTextItems(appendCaption(Messages.get(this, "potions")), 	potions, builder);
			addTextItems(appendCaption(Messages.get(this, "equipment")), 	equipment, builder);
			addTextItems(appendCaption(Messages.get(this, "rings")), 		rings, builder);
			addTextItems(appendCaption(Messages.get(this, "artifacts")), 	artifacts, builder);
			addTextItems(appendCaption(Messages.get(this, "wands")), 		wands, builder);
			addTextItems(appendCaption(Messages.get(this, "for_sales")), 	forSales, builder);
			addTextItems(appendCaption(Messages.get(this, "others")),		others, builder);

			result.append("\n").append(builder);

			Dungeon.depth++;
		}
		return result.toString();
	}

	private String appendCaption(String str) {
        return "[ " + str + " ]";
	}

	//	private boolean testSeed(String seed, int floors) {
//		SPDSettings.customSeed(seed);
//		GamesInProgress.selectedClass = HeroClass.WARRIOR;
//		Dungeon.init();
//
//		boolean[] itemsFound = new boolean[itemList.size()];
//
//		for (int i = 0; i < floors; i++) {
//			Level l = Dungeon.newLevel();
//
//			ArrayList<Heap> heaps = new ArrayList<>(l.heaps.valueList());
//			heaps.addAll(getMobDrops(l));
//
//			if (Ghost.Quest.armor != null){
//				for (int j = 0; j < itemList.size(); j++) {
//					if (Ghost.Quest.armor.identify().title().toLowerCase().replaceAll(" ","").contains(itemList.get(j).replaceAll(" ",""))) {
//						if (!itemsFound[j]) {
//							itemsFound[j] = true;
//							break;
//						}
//					}
//				}
//			}
//			if (Wandmaker.Quest.wand1 != null) {
//				for (int j = 0; j < itemList.size(); j++) {
//					if (Wandmaker.Quest.wand1.identify().title().toLowerCase().replaceAll(" ","").contains(itemList.get(j).replaceAll(" ","")) || Wandmaker.Quest.wand2.identify().title().toLowerCase().replaceAll(" ","").contains(itemList.get(j).replaceAll(" ",""))) {
//						if (!itemsFound[j]) {
//							itemsFound[j] = true;
//							break;
//						}
//					}
//					if (Wandmaker.Quest.type == 1 && Messages.get(this, "corpsedust").contains(itemList.get(j).replaceAll(" ",""))) {
//						if (!itemsFound[j]) {
//							itemsFound[j] = true;
//							break;
//						}
//					} else if (Wandmaker.Quest.type == 2 && Messages.get(this, "embers").contains(itemList.get(j).replaceAll(" ",""))) {
//						if (!itemsFound[j]) {
//							itemsFound[j] = true;
//							break;
//						}
//					} else if (Wandmaker.Quest.type == 3 && Messages.get(this, "rotberry").contains(itemList.get(j).replaceAll(" ",""))) {
//						if (!itemsFound[j]) {
//							itemsFound[j] = true;
//							break;
//						}
//					}
//				}
//			}
//			if (Imp.Quest.reward != null){
//				for (int j = 0; j < itemList.size(); j++) {
//					if (Imp.Quest.reward.identify().title().toLowerCase().replaceAll(" ","").contains(itemList.get(j).replaceAll(" ",""))) {
//						if (!itemsFound[j]) {
//							itemsFound[j] = true;
//							break;
//						}
//					}
//				}
//			}
//
//			for (Heap h : heaps) {
//				for (Item item : h.items) {
//					item.identify();
//
//					for (int j = 0; j < itemList.size(); j++) {
//						if (item.title().toLowerCase().replaceAll(" ","").contains(itemList.get(j).replaceAll(" ",""))) {
//							if (!itemsFound[j]) {
//								itemsFound[j] = true;
//								break;
//							}
//						}
//					}
//				}
//			}
//
//			Dungeon.depth++;
//		}
//
//		if (Options.condition == Condition.ANY) {
//			for (int i = 0; i < itemList.size(); i++) {
//				if (itemsFound[i])
//					return true;
//			}
//
//			return false;
//		}
//
//		else {
//			for (int i = 0; i < itemList.size(); i++) {
//				if (!itemsFound[i])
//					return false;
//			}
//
//			return true;
//		}
//	}

}