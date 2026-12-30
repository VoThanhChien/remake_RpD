/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2023 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.scenes;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Chrome;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.SeedFinder;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.ui.Archs;
import com.shatteredpixel.shatteredpixeldungeon.ui.ExitButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollingGridPane;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput;
import com.watabou.noosa.Camera;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.RectF;
import com.watabou.utils.Reflection;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Objects;

public class SeedFindScene extends PixelScene {

	private static final Catalog[] EQUIP_PICKER_CATALOGS = {
			Catalog.RINGS,
			Catalog.ARTIFACTS,
			Catalog.TRINKETS,
			Catalog.WANDS,
			Catalog.MELEE_WEAPONS,
			Catalog.ARMOR,
			Catalog.THROWN_WEAPONS,
			Catalog.SPELLBOOKS
	};

	private static final Catalog[] CONSUM_PICKER_CATALOGS = {
			Catalog.POTIONS,
			Catalog.SCROLLS,
			Catalog.PILLS,
			Catalog.SEEDS,
			Catalog.STONES,
			Catalog.BOMBS,
			Catalog.FOOD
	};

	private Thread seedThread;

	// Picker UI
	private Group pickerGroup;
	private StyledButton btnTabEquip;
	private StyledButton btnTabConsum;
	private RedButton btnFloorMinus;
	private RedButton btnFloorValue;
	private RedButton btnFloorPlus;
	private RenderedTextBlock selectedInfo;
	private ScrollingGridPane pickerGrid;
	private RedButton btnFind;
	private RedButton btnClear;
	private RedButton btnTextMode;
	private int currentTab = 0; // 0 = equip, 1 = consumables
	private final HashMap<Class<?>, ScrollingGridPane.GridItem> gridItemMap = new HashMap<>();

	// Search & Result UI
	private ScrollPane resultList;
	private Group actionBar;

	// Persisted selection across scene switches
	private static final ArrayList<Class<?>> selectedClasses = new ArrayList<>();
	private static int selectedFloor = 10;
	private static String[] lastItemList = null;
	private static String lastInputText = null;
	private boolean usingClassSearch = true;

	@Override
	public void create() {
		super.create();

		int w = Camera.main.width;
		int h = Camera.main.height;

		Archs archs = new Archs();
		archs.setSize(w, h);
		add(archs);

		add(new ColorBlock(w, h, 0x88000000));

		// Result scroll pane (hidden in picker mode)
		resultList = new ScrollPane(new Component());
		add(resultList);
		resultList.setRect(0, 0, w, h);
		resultList.visible = false;
		resultList.active = false;

		actionBar = new Group();
		actionBar.visible = false;
		add(actionBar);

		// Picker UI
		createPickerUI(w, h);

		ExitButton btnExit = new ExitButton() {
			@Override
			protected void onClick() {
				stopSearchThread();
				if (Game.scene() instanceof TitleScene) {
					Game.instance.finish();
				} else {
					ShatteredPixelDungeon.switchNoFade(HeroSelectScene.class);
				}
			}
		};
		btnExit.setPos(w - btnExit.width(), 0);
		add(btnExit);
	}

	private void createPickerUI(int w, int h) {
		pickerGroup = new Group();
		add(pickerGroup);

		int margin = 4;
		int topY = 2;
		int exitReserve = 20;
		int availTopW = w - exitReserve - margin * 2;

		// Row 1: Category tabs + Floor selector
		float tabW = Math.min(62, availTopW * 0.28f);
		btnTabEquip = new StyledButton(Chrome.Type.GREY_BUTTON_TR, Messages.get(this, "tab_equip"), 6) {
			@Override
			protected void onClick() {
				if (currentTab != 0) {
					currentTab = 0;
					populatePickerGrid();
				}
			}
		};
		btnTabEquip.icon(new ItemSprite(ItemSpriteSheet.WEAPON_HOLDER));
		btnTabEquip.setRect(margin, topY, tabW, 18);
		pickerGroup.add(btnTabEquip);

		btnTabConsum = new StyledButton(Chrome.Type.GREY_BUTTON_TR, Messages.get(this, "tab_consum"), 6) {
			@Override
			protected void onClick() {
				if (currentTab != 1) {
					currentTab = 1;
					populatePickerGrid();
				}
			}
		};
		btnTabConsum.icon(new ItemSprite(ItemSpriteSheet.POTION_HOLDER));
		btnTabConsum.setRect(btnTabEquip.right() + 2, topY, tabW, 18);
		pickerGroup.add(btnTabConsum);

		// Floor controls: [-][10F][+]
		float floorBtnW = 14;
		float floorValW = 28;
		float floorX = btnTabConsum.right() + 4;
		if (floorX + floorBtnW * 2 + floorValW > w - exitReserve) {
			floorX = w - exitReserve - (floorBtnW * 2 + floorValW + 2);
		}

		btnFloorMinus = new RedButton("-", 7) {
			@Override
			protected void onClick() {
				selectedFloor = Math.max(1, selectedFloor - 1);
				updateFloorLabel();
			}
		};
		btnFloorMinus.setRect(floorX, topY, floorBtnW, 18);
		pickerGroup.add(btnFloorMinus);

		btnFloorValue = new RedButton("", 6) {
			@Override
			protected void onClick() {
				if (selectedFloor < 10) selectedFloor = 10;
				else if (selectedFloor < 15) selectedFloor = 15;
				else if (selectedFloor < 25) selectedFloor = 25;
				else if (selectedFloor < 31) selectedFloor = 31;
				else selectedFloor = 5;
				updateFloorLabel();
			}
		};
		btnFloorValue.setRect(btnFloorMinus.right() + 1, topY, floorValW, 18);
		pickerGroup.add(btnFloorValue);

		btnFloorPlus = new RedButton("+", 7) {
			@Override
			protected void onClick() {
				selectedFloor = Math.min(31, selectedFloor + 1);
				updateFloorLabel();
			}
		};
		btnFloorPlus.setRect(btnFloorValue.right() + 1, topY, floorBtnW, 18);
		pickerGroup.add(btnFloorPlus);
		updateFloorLabel();

		// Row 2: Selected items summary
		selectedInfo = PixelScene.renderTextBlock(6);
		selectedInfo.maxWidth(w - margin * 2);
		selectedInfo.setPos(margin, btnTabEquip.bottom() + 3);
		pickerGroup.add(selectedInfo);

		// Bottom bar: [Find (N)] [Clear] [Text]
		int barH = 20;
		int barY = h - barH - 2;
		int gap = 3;
		float btnW = Math.min(95f, (w - margin * 2 - gap * 2) / 3f);
		float startX = (w - (btnW * 3 + gap * 2)) / 2f;

		btnFind = new RedButton(Messages.get(this, "find"), 6) {
			@Override
			protected void onClick() {
				if (!selectedClasses.isEmpty()) {
					usingClassSearch = true;
					startClassSearch(new ArrayList<>(selectedClasses), selectedFloor);
				}
			}
		};
		btnFind.setRect(startX, barY, btnW, barH);
		pickerGroup.add(btnFind);

		btnClear = new RedButton(Messages.get(this, "clear"), 6) {
			@Override
			protected void onClick() {
				selectedClasses.clear();
				refreshSelectionVisuals();
			}
		};
		btnClear.setRect(btnFind.right() + gap, barY, btnW, barH);
		pickerGroup.add(btnClear);

		btnTextMode = new RedButton(Messages.get(this, "text_mode"), 6) {
			@Override
			protected void onClick() {
				openTextSearchDialog();
			}
		};
		btnTextMode.setRect(btnClear.right() + gap, barY, btnW, barH);
		pickerGroup.add(btnTextMode);

		// Middle grid
		pickerGrid = new ScrollingGridPane();
		pickerGroup.add(pickerGrid);

		updateSelectedSummary();
		float gridTop = Math.max(btnTabEquip.bottom() + 18, selectedInfo.bottom() + 3);
		pickerGrid.setRect(margin, gridTop, w - margin * 2, barY - gridTop - 3);
		populatePickerGrid();
	}

	private void updateFloorLabel() {
		btnFloorValue.text(Messages.get(this, "floor_label", selectedFloor));
	}

	private void populatePickerGrid() {
		pickerGrid.clear();
		gridItemMap.clear();

		btnTabEquip.textColor(currentTab == 0 ? Window.TITLE_COLOR : 0xFFFFFF);
		btnTabConsum.textColor(currentTab == 1 ? Window.TITLE_COLOR : 0xFFFFFF);

		Catalog[] catalogs = (currentTab == 0) ? EQUIP_PICKER_CATALOGS : CONSUM_PICKER_CATALOGS;
		for (Catalog catalog : catalogs) {
			pickerGrid.addHeader("_" + Messages.titleCase(catalog.title()) + "_");
			addPickerItems(catalog.items());
		}

		pickerGrid.setSize(pickerGrid.width(), pickerGrid.height());
		pickerGrid.scrollTo(0, 0);
	}

	private void addPickerItems(Collection<Class<?>> classes) {
		for (final Class<?> itemClass : classes) {
			if (!Item.class.isAssignableFrom(itemClass)) continue;

			final Item item = (Item) Reflection.newInstance(itemClass);
			if (item instanceof Ring) {
				((Ring) item).anonymize();
			} else if (item instanceof Potion) {
				((Potion) item).anonymize();
			} else if (item instanceof Scroll) {
				((Scroll) item).anonymize();
			}

			ItemSprite sprite = new ItemSprite(item.image, item.glowing());
			if (item instanceof MagesStaff) {
				RectF frame = sprite.frame();
				frame.top += frame.height() / 8f;
				sprite.frame(frame);
			}

			final String itemTitle = Messages.titleCase(item.name());
			final ScrollingGridPane.GridItem gridItem = new ScrollingGridPane.GridItem(sprite) {
				@Override
				public boolean onClick(float x, float y) {
					if (!inside(x, y)) return false;

					if (selectedClasses.contains(itemClass)) {
						selectedClasses.remove(itemClass);
					} else {
						selectedClasses.add(itemClass);
					}
					refreshSelectionVisuals();
					showLastTappedItem(itemTitle);
					return true;
				}
			};

			if (item.icon != -1) {
				Image secondIcon = new Image(Assets.Sprites.ITEM_ICONS);
				secondIcon.frame(ItemSpriteSheet.Icons.film.get(item.icon));
				gridItem.addSecondIcon(secondIcon);
			}

			applyGridItemHighlight(gridItem, selectedClasses.contains(itemClass));
			gridItemMap.put(itemClass, gridItem);
			pickerGrid.addItem(gridItem);
		}
	}

	private void applyGridItemHighlight(ScrollingGridPane.GridItem gridItem, boolean selected) {
		if (selected) {
			gridItem.hardLightBG(0.5f, 1.8f, 0.5f);
		} else {
			gridItem.hardLightBG(1f, 1f, 1f);
		}
	}

	private void refreshSelectionVisuals() {
		for (Class<?> cls : gridItemMap.keySet()) {
			applyGridItemHighlight(gridItemMap.get(cls), selectedClasses.contains(cls));
		}
		updateSelectedSummary();
	}

	private void showLastTappedItem(String itemTitle) {
		updateSelectedSummary(itemTitle);
	}

	private void updateSelectedSummary() {
		updateSelectedSummary(null);
	}

	private void updateSelectedSummary(String lastTapped) {
		if (selectedClasses.isEmpty()) {
			String text = lastTapped != null
					? lastTapped + " - " + Messages.get(this, "selected_none")
					: Messages.get(this, "selected_none");
			selectedInfo.text(text);
			btnFind.text(Messages.get(this, "find"));
			btnFind.enable(false);
		} else {
			StringBuilder names = new StringBuilder();
			for (int i = 0; i < selectedClasses.size(); i++) {
				if (i > 0) names.append(", ");
				Item temp = (Item) Reflection.newInstance(selectedClasses.get(i));
				names.append(Messages.titleCase(temp.name()));
			}
			selectedInfo.text(Messages.get(this, "selected_items", selectedClasses.size(), names.toString()));
			btnFind.text(Messages.get(this, "find") + " (" + selectedClasses.size() + ")");
			btnFind.enable(true);
		}
	}

	private void showPickerMode() {
		stopSearchThread();
		resultList.visible = false;
		resultList.active = false;
		actionBar.clear();
		actionBar.visible = false;

		pickerGroup.visible = true;
		pickerGroup.active = true;
		refreshSelectionVisuals();
	}

	private void stopSearchThread() {
		if (!Objects.isNull(seedThread) && seedThread.isAlive()) {
			SeedFinder.stopFindSeed();
			seedThread.interrupt();
		}
	}

	private void openTextSearchDialog() {
		String defaultText = lastInputText != null ? lastInputText : Messages.get(this, "initial_value") + "\n";
		ShatteredPixelDungeon.scene().addToFront(new WndTextInput(
				Messages.get(this, "title"),
				Messages.get(this, "body"),
				defaultText,
				1000,
				true,
				Messages.get(this, "find"),
				Messages.get(HeroSelectScene.class, "custom_seed_clear")) {
			@Override
			public void onSelect(boolean positive, String text) {
				if (!positive || text == null || text.trim().isEmpty()) {
					return;
				}

				lastInputText = text;
				String normalized = text.toLowerCase().replaceAll(" ", "");
				String[] rawLines = normalized.split("\n");

				int floor = 10;
				int startIndex = 0;

				if (rawLines.length > 0) {
					String firstLine = rawLines[0];
					String upToFloor = (Messages.lang() == Languages.KOREAN) ? "층까지" : "floorend";
					String strFloor = (Messages.lang() == Languages.KOREAN) ? "층" : "floor";
					if (firstLine.contains(upToFloor) || firstLine.contains(strFloor)) {
						startIndex = 1;
						String digits = firstLine.split(strFloor)[0].replaceAll("[^0-9]", "");
						if (!digits.isEmpty()) {
							try {
								floor = Math.max(1, Math.min(31, Integer.parseInt(digits)));
							} catch (NumberFormatException ignored) {
							}
						}
					}
				}

				ArrayList<String> items = new ArrayList<>();
				for (int i = startIndex; i < rawLines.length; i++) {
					String item = rawLines[i].trim();
					if (!item.isEmpty()) {
						items.add(item);
					}
				}

				if (items.isEmpty()) {
					return;
				}

				usingClassSearch = false;
				lastItemList = items.toArray(new String[0]);
				selectedFloor = floor;
				updateFloorLabel();
				startTextSearch(lastItemList, selectedFloor, text);
			}
		});
	}

	private void startClassSearch(final ArrayList<Class<?>> classes, final int floor) {
		runSearch(new SearchTask() {
			@Override
			public SeedFinder.SearchResult execute(SeedFinder finder, SeedFinder.ProgressCallback cb) {
				return finder.findSeedByClasses(classes, floor, cb);
			}
		}, "");
	}

	private void startTextSearch(final String[] itemList, final int floor, final String rawInput) {
		runSearch(new SearchTask() {
			@Override
			public SeedFinder.SearchResult execute(SeedFinder finder, SeedFinder.ProgressCallback cb) {
				return finder.findSeedResult(itemList, floor, cb);
			}
		}, rawInput);
	}

	private interface SearchTask {
		SeedFinder.SearchResult execute(SeedFinder finder, SeedFinder.ProgressCallback cb);
	}

	private void runSearch(final SearchTask task, final String rawInput) {
		stopSearchThread();

		pickerGroup.visible = false;
		pickerGroup.active = false;
		resultList.visible = true;
		resultList.active = true;

		final float colWidth = Math.min(220, Camera.main.width - 16);
		final float fullWidth = Camera.main.width;
		int w = Camera.main.width;
		int h = Camera.main.height;

		actionBar.clear();
		actionBar.visible = false;
		resultList.setRect(0, 0, w, h);

		Component content = resultList.content();
		content.clear();

		final CreditsBlock alertMsg = new CreditsBlock(true,
				Window.TITLE_COLOR,
				Messages.get(SeedFinder.class, "seedfind_warning"));
		alertMsg.setRect((w - colWidth) / 2f, (h - 24) / 2f, colWidth, 0);
		content.add(alertMsg);
		content.setSize(fullWidth, h);
		resultList.scrollTo(0, 0);

		seedThread = new Thread(new Runnable() {
			@Override
			public void run() {
				SeedFinder.SearchResult searchResult;
				String errorText = null;
				try {
					searchResult = task.execute(new SeedFinder(), new SeedFinder.ProgressCallback() {
						@Override
						public void onProgress(final int testedCount) {
							Gdx.app.postRunnable(new Runnable() {
								@Override
								public void run() {
									if (!(ShatteredPixelDungeon.scene() instanceof SeedFindScene)) return;
									if (alertMsg.parent != null) {
										alertMsg.body.text(Messages.get(SeedFinder.class, "seedfind_warning")
												+ "\n\n" + Messages.get(SeedFindScene.class, "searching_count", testedCount));
										alertMsg.setRect((w - colWidth) / 2f, (h - 36) / 2f, colWidth, 0);
									}
								}
							});
						}
					});
				} catch (Exception e) {
					StringWriter sw = new StringWriter();
					PrintWriter pw = new PrintWriter(sw);
					e.printStackTrace(pw);
					errorText = Messages.get(SeedFinder.class, "error", rawInput, sw.toString());
					searchResult = null;
				}

				final SeedFinder.SearchResult finalRes = searchResult;
				final String finalErr = errorText;
				Gdx.app.postRunnable(new Runnable() {
					@Override
					public void run() {
						if (!(ShatteredPixelDungeon.scene() instanceof SeedFindScene)) return;
						String display = finalErr != null ? finalErr : finalRes.logText;

						content.remove(alertMsg);
						CreditsBlock txt = new CreditsBlock(true, Window.TITLE_COLOR, display);
						txt.setRect((w - colWidth) / 2f, 12, colWidth, 0);
						content.add(txt);

						int barHeight = 24;
						resultList.setRect(0, 0, w, h - barHeight - 4);
						content.setSize(fullWidth, txt.bottom() + 10);
						resultList.scrollTo(0, 0);

						buildActionBar(finalRes);
					}
				});
			}
		});
		seedThread.start();
	}

	private void buildActionBar(final SeedFinder.SearchResult result) {
		actionBar.clear();
		actionBar.visible = true;

		int w = Camera.main.width;
		int h = Camera.main.height;
		int btnHeight = 20;
		int y = h - btnHeight - 2;
		int gap = 2;

		boolean hasSeed = result != null && result.found && !result.seedCode.isEmpty();
		int count = hasSeed ? 4 : 2;
		float btnW = Math.min(90f, (w - gap * (count + 1)) / (float) count);
		float totalW = count * btnW + (count - 1) * gap;
		float startX = (w - totalW) / 2f;

		if (hasSeed) {
			RedButton btnUse = new RedButton(Messages.get(this, "use_seed"), 6) {
				@Override
				protected void onClick() {
					SPDSettings.customSeed(result.seedCode);
					ShatteredPixelDungeon.switchNoFade(HeroSelectScene.class);
				}
			};
			btnUse.setRect(startX, y, btnW, btnHeight);
			actionBar.add(btnUse);
			startX += btnW + gap;

			RedButton btnCopy = new RedButton(Messages.get(this, "copy_seed"), 6) {
				@Override
				protected void onClick() {
					Gdx.app.getClipboard().setContents(result.seedCode);
					text(Messages.get(SeedFindScene.class, "copied"));
				}
			};
			btnCopy.setRect(startX, y, btnW, btnHeight);
			actionBar.add(btnCopy);
			startX += btnW + gap;
		}

		RedButton btnNext = new RedButton(Messages.get(this, "next_seed"), 6) {
			@Override
			protected void onClick() {
				if (usingClassSearch && !selectedClasses.isEmpty()) {
					startClassSearch(new ArrayList<>(selectedClasses), selectedFloor);
				} else if (lastItemList != null) {
					startTextSearch(lastItemList, selectedFloor, lastInputText);
				}
			}
		};
		btnNext.setRect(startX, y, btnW, btnHeight);
		actionBar.add(btnNext);
		startX += btnW + gap;

		RedButton btnBackPicker = new RedButton(Messages.get(this, "back_picker"), 6) {
			@Override
			protected void onClick() {
				showPickerMode();
			}
		};
		btnBackPicker.setRect(startX, y, btnW, btnHeight);
		actionBar.add(btnBackPicker);
	}

	@Override
	protected void onBackPressed() {
		if (resultList != null && resultList.visible) {
			showPickerMode();
			return;
		}
		stopSearchThread();
		ShatteredPixelDungeon.switchScene(HeroSelectScene.class);
	}

	private void addLine(float y, Group content) {
		ColorBlock line = new ColorBlock(Camera.main.width, 1, 0xFF333333);
		line.y = y;
		content.add(line);
	}

	public static class CreditsBlock extends Component {

		boolean large;

		RenderedTextBlock body;

		public CreditsBlock(boolean large, int highlight, String body) {
			super();

			this.large = large;

			this.body = PixelScene.renderTextBlock(body, 6);
			if (highlight != -1)
				this.body.setHightlighting(true, highlight);
			if (large)
				this.body.align(RenderedTextBlock.CENTER_ALIGN);
			add(this.body);
		}

		@Override
		protected void layout() {
			super.layout();

			float topY = top();

			if (large) {
				body.maxWidth((int) width());
				body.setPos(x + (width() - body.width()) / 2f, topY);
			} else {
				topY += 1;
				body.maxWidth((int) width());
				body.setPos(x, topY);
			}

			topY += body.height();

			height = Math.max(height, topY - top());
		}
	}
}
