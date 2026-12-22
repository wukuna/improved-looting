package com.improvedlooting;

import java.awt.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.*;
import net.runelite.client.ui.PluginPanel;

final class ImprovedLootingPanel extends PluginPanel
{
	private final ItemIcons icons;
	private final LegacyImport migration;
	private final java.util.List<Runnable> refreshers = new ArrayList<>();
	private final javax.swing.Timer timer;
	private FilterEditor editor;
	private ItemIconEditor assets;
	private PriceTierEditor tierEditor;
	private LootBrowser browser;
	private PriceExceptionEditor priceExceptions;
	private LootProfilesEditor presets;
	private boolean syncing, closed;
	final JTabbedPane page = new JTabbedPane();

	ImprovedLootingPanel(ItemIcons icons, ImprovedLootingConfig config, GroundLoot loot, LegacyImport migration,
			net.runelite.client.callback.ClientThread thread, LootPreferences preferences, LootProfiles profiles)
	{
		super(false);
		this.icons = icons;
		this.migration = migration;
		setLayout(new BorderLayout(0, 6));
		setBackground(SidebarStyle.BACKGROUND);
		setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
		JPanel header = new JPanel(new BorderLayout(0, 8));
		header.setOpaque(false);
		header.add(SidebarStyle.title("IMPROVED LOOTING"), BorderLayout.NORTH);
		add(header, BorderLayout.NORTH);
		JPanel rules = column(), display = column(), appearance = column(), tiers = column(), alerts = column(), sounds = column(),
				tools = column();
		JLabel status = help(icons.filters.status());
		rules.add(status);
		JLabel ruleGround = help(loot.status());
		rules.add(ruleGround);
		button(rules, "Nearby loot / inspector", () ->
		{
			if (browser != null)
				browser.close();
			browser = new LootBrowser(loot, icons, thread, preferences);
			browser.open(this);
		});
		section(tools, "Settings and assets");
		hint(button(tools, "Settings…", () -> openProfiles(profiles)),
				"Export or import your complete setup, manage saved setups and choose a starter in one window.");
		button(rules, "Edit rules", () ->
		{
			if (editor != null && editor.isOpen())
			{
				editor.focus();
				return;
			}
			editor = new FilterEditor(icons);
			editor.open(this);
		});
		button(tools, "Icons and filter files…", () ->
		{
			if (assets != null)
				assets.close();
			assets = new ItemIconEditor(icons);
			assets.open(this);
		});
		hint(button(tools, "Copy Right-Clicks setup", this::copyLegacy),
				"Copy your filter and images here; the original setup is preserved.");
		JPanel basic = SidebarStyle.section(display, "Display", true);
		hint(toggle(basic, "Show ground labels", "lootOverlay", config::lootOverlay),
				"Show this plugin's ground display. Disable overlapping ground labels in other plugins.");
		JLabel ground = help(loot.status());
		basic.add(ground);
		choice(basic, "Display style", "groundStyle", ImprovedLootingConfig.GroundStyle.values(),
				config::groundStyle);
		JComboBox<ImprovedLootingConfig.CardTheme> cardTheme = choice(basic, "Card theme", "cardTheme",
				ImprovedLootingConfig.CardTheme.values(), config::cardTheme);
		hint(cardTheme,
				"Native: rounded cards. OSRS: square bronze edges and RuneScape lettering. Applies to Cards only.");
		JPanel details = disclosure(display, "Label details…");
		hint(toggle(details, "Pictures only (with quantity)", "lootCompact", config::lootCompact),
				"Show the picture and quantity; hide names, prices and text timers. Supplies an item picture if no rule does.");
		JComboBox<ImprovedLootingConfig.DetailMode> prices = choice(details, "Prices", "priceDisplay",
				ImprovedLootingConfig.DetailMode.values(), config::priceDisplay);
		hint(choice(details, "Price source", "priceSource", ImprovedLootingConfig.PriceSource.values(),
				config::priceSource),
				"Use GE or High Alchemy for displayed values, built-in tier colors/sounds/beams, value limits and ordering. Explicit GE/HA filter rules keep their meaning.");
		JComboBox<ImprovedLootingConfig.DetailMode> timers = choice(details, "Text timer", "timerDisplay",
				ImprovedLootingConfig.DetailMode.values(), config::timerDisplay);
		hint(prices, "Hidden: no prices. Follow rules: use your filter. Always: show known values.");
		hint(timers, "Hidden: no text timer. Follow rules: use your filter. Always: show known despawn times.");
		JCheckBox shortPrices = toggle(details, "Short prices (8.3k gp)", "cardShortPrices", config::cardShortPrices);
		hint(toggle(details, "Fade picture as loot expires", "iconDespawnFade", config::iconDespawnFade),
				"Fade pictures when the despawn time is known. Independent of the text timer.");
		hint(toggle(details, "Color strip despawn timer", "railDespawnTimer", config::railDespawnTimer),
				"Drain the left color strip from top to bottom. Cards only; independent of the picture fade and text timer.");
		JPanel visibility = disclosure(display, "Visibility and menus…");
		hint(toggle(visibility, "Only show owned drops", "onlyShowOwnedDrops", config::onlyShowOwnedDrops),
				"Show your drops and shared Group Ironman loot, using the game's ownership flag. Public/unowned and other-player drops are hidden, including beams and alerts. Hold Alt to reveal hidden labels temporarily.");
		hint(number(visibility, "Minimum value to appear (gp)", "minimumLabelValue", config::minimumLabelValue, 0,
				Integer.MAX_VALUE),
				"Minimum value for the visible stack using your selected Price source. 0 shows all values; manually shown items bypass the minimum.");
		hint(button(visibility, "Price exceptions…", () ->
		{
			if (priceExceptions == null || !priceExceptions.isOpen())
				priceExceptions = new PriceExceptionEditor(icons.search, preferences);
			priceExceptions.open(this);
		}), "Show low-value stacks or hide small drops by item, rune, bone or ash type.");
		hint(toggle(visibility, "Keep untradeables visible", "keepUntradeablesVisible",
				config::keepUntradeablesVisible),
				"Untradeable items bypass the minimum value, including items with no GE price. Your ownership filter and explicit hide rules still apply.");
		color(visibility, "Untradeable color", "untradeableColor", config::untradeableColor, new Color(0xff5555),
				"Default color for untradeable names and card accents. Explicit rule colors take priority.");
		hint(toggle(visibility, "Hide filtered items in menus", "hideHiddenMenuItems", config::hideHiddenMenuItems),
				"Default for hidden tags without an item or rule menu choice. Item choices override matching rules; rules override this checkbox. Alt reveals ordinary actions. Targeting and custom actions are preserved.");
		hint(button(rules, "Edit conditional menu rules", () ->
		{
			if (editor != null && editor.isOpen())
			{
				editor.focus();
				return;
			}
			editor = new FilterEditor(icons);
			editor.menuOnly();
			editor.open(this);
		}), "Choose item names, stack value, ownership and optional region. For an exact item override, use Nearby loot / hidden labels.");
		JLabel shortcuts = help("Alt: reveal hidden<br>Alt-click: hide/show item");
		visibility.add(shortcuts);
		hint(shortcuts,
				"Alt-click toggles every copy of that item. Showing a hidden item also bypasses the minimum value. The optional menu filter also hides ordinary ground actions; Alt reveals them.");
		button(visibility, "Nearby loot / hidden labels", () ->
		{
			if (browser != null)
				browser.close();
			browser = new LootBrowser(loot, icons, thread, preferences);
			browser.open(this);
		});
		JPanel ordering = disclosure(display, "Pile order and range…");
		toggle(ordering, "Group matching stacks on a tile", "groupStacks", config::groupStacks);
		hint(toggle(ordering, "Prioritize valuable loot", "prioritizeLoot", config::prioritizeLoot),
				"Visible loot comes before hidden loot. Within each group: normal loot by total value using your selected Price source, bones/ashes, then untradeables. Applies to cards, labels and left/right-click Take order. Overrides Item order and filter menu sorting while enabled. Other actions and item/spell targeting retain their priority.");
		hint(choice(ordering, "Item order", "labelOrder", ImprovedLootingConfig.LabelOrder.values(),
				config::labelOrder), "Used when Prioritize valuable loot is off.");
		choice(ordering, "Alignment at the pile", "labelAlignment", ImprovedLootingConfig.LabelAlignment.values(),
				config::labelAlignment);
		number(ordering, "Range (tiles)", "labelRange", config::labelRange, 1, 64);
		number(ordering, "Maximum labels", "maxLabels", config::maxLabels, 10, 1000);
		section(appearance, "Text and pictures - both styles");
		number(appearance, "Text size (0: default)", "labelFontSize", config::labelFontSize, 0, 32);
		number(appearance, "Space between rows (pixels)", "labelSpacing", config::labelSpacing, 0, 16);
		toggle(appearance, "Avoid enlarging pictures", "originalImages", config::originalImages);
		JPanel cardStyle = column();
		section(cardStyle, "Cards only");
		appearance.add(cardStyle);
		toggle(cardStyle, "Card background", "cardBackground", config::cardBackground);
		JButton backgroundColor = backgroundColor(cardStyle, config);
		JButton resetColor = new JButton("Use theme background color");
		cardStyle.add(resetColor);
		resetColor.addActionListener(
				e -> icons.configs.unsetConfiguration(ImprovedLootingConfig.GROUP, "cardBackgroundColor"));
		toggle(cardStyle, "Thin card border", "cardBorder", config::cardBorder);
		JSpinner opacity = number(cardStyle, "Background opacity (%)", "cardOpacity", config::cardOpacity, 0, 100);
		JCheckBox autoWidth = toggle(cardStyle, "Fit full item names", "cardAutoWidth", config::cardAutoWidth);
		JCheckBox individualWidth = toggle(cardStyle, "Fit each card separately", "cardIndividualWidth",
				config::cardIndividualWidth);
		hint(individualWidth,
				"When fitting names, size each card to its own contents. Off aligns every card to the longest line in its pile.");
		JSpinner manualWidth = number(cardStyle, "Manual width (pixels)", "cardWidth", config::cardWidth, 120, 2048);
		hint(autoWidth, "Fit the full line inside the game view. Pictures-only cards always fit their contents.");
		hint(number(cardStyle, "Height (0: fit text)", "cardHeight", config::cardHeight, 0, 96),
				"Minimum card height; pictures scale with it. 0 fits the text.");
		hint(number(cardStyle, "Rows before expanding (0: all)", "cardRows", config::cardRows, 0, 20),
				"Rows shown per pile; hover to expand. 0 shows all rows that fit.");
		JPanel labelStyle = column();
		section(labelStyle, "Labels only");
		appearance.add(labelStyle);
		hint(number(labelStyle, "Picture size (pixels)", "iconSize", config::iconSize, 12, 96),
				"Labels mode only. Rules select the picture, border and background.");

		hint(button(tiers, "Edit tiers and sounds…", () ->
		{
			if (tierEditor != null)
				tierEditor.close();
			tierEditor = new PriceTierEditor(icons.tiers, icons.audio);
			tierEditor.open(this);
		}), "Set seven price tiers and Special drops: untradeables, collection logs, pets, clue difficulties and item sound overrides.");
		hint(toggle(tiers, "Loot beams", "lootBeams", config::lootBeams),
				"Show beams enabled by your rules or price tiers.");
		hint(toggle(tiers, "Tier animations and sounds", "priceTiersEnabled", config::priceTiersEnabled),
				"Adds tier effects. Colors, bold and beams work independently. Tier audio needs both this switch and Drop sounds below.");
		hint(toggle(sounds, "Drop sounds", "lootSounds", config::lootSounds),
				"Play sounds requested by rules or enabled tiers for new drops. Choose price-tier and special-drop sounds in Edit tiers and sounds above.");
		number(sounds, "Sound volume (%)", "alertVolume", config::alertVolume, 0, 100);
		number(sounds, "Sound cooldown (s)", "soundCooldown", config::soundCooldown, 0, 60);
		section(rules, "Menu integration");
		hint(toggle(rules, "Connect menu icons", "shareMenuIcons", config::shareMenuIcons),
				"Share resolved menu settings with compatible plugins. In Improved Right-Clicks, choose Custom icon provider for icons independently of this switch. Alt-click hiding and minimum value stay local to ground labels.");
		refreshers.add(() ->
		{
			boolean cards = config.groundStyle() == ImprovedLootingConfig.GroundStyle.CARDS;
			cardStyle.setVisible(cards);
			enableControls(cardStyle, cards);
			labelStyle.setVisible(!cards);
			enableControls(labelStyle, !cards);
			cardTheme.setEnabled(cards);
			manualWidth.setEnabled(cards && !config.cardAutoWidth() && !config.lootCompact());
			prices.setEnabled(!config.lootCompact());
			timers.setEnabled(!config.lootCompact());
			shortPrices.setEnabled(
					!config.lootCompact() && config.priceDisplay() != ImprovedLootingConfig.DetailMode.HIDDEN);
			individualWidth.setEnabled(cards && (config.cardAutoWidth() || config.lootCompact()));
			autoWidth.setEnabled(cards && !config.lootCompact());
			opacity.setEnabled(cards && config.cardBackground());
			backgroundColor.setEnabled(cards && config.cardBackground());
			resetColor.setEnabled(cards && config.cardBackground() && config.cardBackgroundColor() != null);
		});
		hint(toggle(alerts, "Drop notifications", "lootNotifications", config::lootNotifications),
				"Notify for new drops requested by rules. Existing piles stay silent.");
		toggle(alerts, "Notification cards", "notificationCards", config::notificationCards);
		color(alerts, "Notification text", "notificationTextColor", config::notificationTextColor, new Color(231, 181, 70),
				"Text color for notification cards.");
		toggle(alerts, "Despawn warnings", "despawnWarnings", config::despawnWarnings);
		number(alerts, "Warning time (s)", "despawnSeconds", config::despawnSeconds, 1, 120);
		number(alerts, "Minimum stack value", "despawnMinimum", config::despawnMinimum, 0, Integer.MAX_VALUE);
		disclosure(display, "Colors and size", appearance);
		JPanel tierPage = column(), soundPage = column();
		SidebarStyle.section(tierPage, "Values and tiers", tiers, true);
		SidebarStyle.section(soundPage, "Drop sounds", sounds, true);
		SidebarStyle.section(soundPage, "Notifications", alerts, false);
		page.addTab("Labels", scroll(display));
		page.addTab("Tiers", scroll(tierPage));
		page.addTab("Sounds", scroll(soundPage));
		page.addTab("Rules", scroll(rules));
		page.addTab("Tools", scroll(tools));
		SidebarStyle.tabs(page);
		add(page, BorderLayout.CENTER);
		syncing = true;
		refreshers.forEach(Runnable::run);
		syncing = false;
		timer = new javax.swing.Timer(500, e ->
		{
			if (isShowing())
			{
				syncing = true;
				refreshers.forEach(Runnable::run);
				syncing = false;
				status.setText(html(icons.filters.status()));
				ground.setText(html(loot.status()));
				ruleGround.setText(html(loot.status()));
			}
		});
		timer.start();
	}

	private void openProfiles(LootProfiles profiles)
	{
		if (presets != null && presets.isOpen())
		{
			presets.open(this);
			return;
		}
		presets = new LootProfilesEditor(profiles);
		presets.open(this);
	}

	private static JPanel disclosure(JPanel parent, String title)
	{
		JPanel content = column();
		disclosure(parent, title, content);
		return content;
	}

	private static void disclosure(JPanel parent, String title, JPanel content)
	{
		SidebarStyle.section(parent, title.replace("…", ""), content, false);
	}

	private void copyLegacy()
	{
		Object profile = icons.configs.getProfile();
		new SwingWorker<Map<String, String>, Void>()
		{
			protected Map<String, String> doInBackground()
			{
				return migration.prepare();
			}

			protected void done()
			{
				if (closed)
					return;
				try
				{
					if (!Objects.equals(profile, icons.configs.getProfile()))
						throw new IllegalArgumentException("Profile changed. Try again in the intended profile.");
					Map<String, String> copy = get();
					if (copy.isEmpty())
					{
						JOptionPane.showMessageDialog(ImprovedLootingPanel.this,
								"No Right-Clicks loot setup exists in this RuneLite profile.");
						return;
					}
					migration.apply(copy);
					JOptionPane.showMessageDialog(ImprovedLootingPanel.this,
							"Copied. Your original setup is unchanged.");
				}
				catch (Exception ex)
				{
					JOptionPane.showMessageDialog(ImprovedLootingPanel.this,
							ex.getCause() == null ? ex.getMessage() : ex.getCause().getMessage(), "Setup not copied",
							JOptionPane.WARNING_MESSAGE);
				}
			}
		}.execute();
	}

	private void color(JPanel parent, String label, String key, Supplier<Color> value, Color fallback, String tooltip)
	{
		parent.add(new JLabel(label));
		JButton control = new JButton();
		parent.add(control);
		control.setOpaque(true);
		hint(control, tooltip);
		refreshers.add(() ->
		{
			Color color = value.get();
			if (color == null)
				color = fallback;
			control.setText(String.format(Locale.ROOT, "Choose: #%06X", color.getRGB() & 0xffffff));
			control.setBackground(color);
			control.setForeground(
					color.getRed() * 299 + color.getGreen() * 587 + color.getBlue() * 114 > 145000 ? Color.BLACK
							: Color.WHITE);
		});
		control.addActionListener(e ->
		{
			Object profile = icons.configs.getProfile();
			Color before = value.get();
			Color chosen = JColorChooser.showDialog(this, label,
					before == null ? fallback : before);
			if (chosen != null && !closed && Objects.equals(profile, icons.configs.getProfile())
					&& Objects.equals(before, value.get()))
				icons.configs.setConfiguration(ImprovedLootingConfig.GROUP, key,
						new Color(chosen.getRGB()));
		});
	}

	private JButton backgroundColor(JPanel parent, ImprovedLootingConfig config)
	{
		parent.add(new JLabel("Background color"));
		JButton control = new JButton();
		parent.add(control);
		control.setOpaque(true);
		hint(control, "Choose a custom card background. Reset uses the theme default; Native follows RuneLite. Opacity is controlled separately.");
		refreshers.add(() ->
		{
			Color color = LootCardPainter.background(config, icons.configs.getConfig(net.runelite.client.config.RuneLiteConfig.class));
			control.setText(String.format(Locale.ROOT, "Choose: #%06X", color.getRGB() & 0xffffff));
			control.setBackground(color);
			control.setForeground(
					color.getRed() * 299 + color.getGreen() * 587 + color.getBlue() * 114 > 145000 ? Color.BLACK
							: Color.WHITE);
		});
		control.addActionListener(e ->
		{
			Object profile = icons.configs.getProfile();
			Color before = config.cardBackgroundColor();
			ImprovedLootingConfig.CardTheme theme = config.cardTheme();
			Color chosen = JColorChooser.showDialog(this, "Card background color",
					LootCardPainter.background(config, icons.configs.getConfig(net.runelite.client.config.RuneLiteConfig.class)));
			if (chosen != null && !closed && Objects.equals(profile, icons.configs.getProfile())
					&& Objects.equals(before, config.cardBackgroundColor()) && theme == config.cardTheme())
				icons.configs.setConfiguration(ImprovedLootingConfig.GROUP, "cardBackgroundColor",
						new Color(chosen.getRGB()));
		});
		return control;
	}

	private JCheckBox toggle(JPanel parent, String label, String key, BooleanSupplier value)
	{
		JCheckBox control = new JCheckBox(label, value.getAsBoolean());
		control.setName(key);
		SidebarStyle.control(control);
		parent.add(control);
		refreshers.add(() -> control.setSelected(value.getAsBoolean()));
		control.addActionListener(e ->
		{
			if (!syncing)
				icons.configs.setConfiguration(ImprovedLootingConfig.GROUP, key, control.isSelected());
		});
		return control;
	}

	private JSpinner number(JPanel parent, String label, String key, IntSupplier value, int min, int max)
	{
		JSpinner input = new JSpinner(
				new SpinnerNumberModel(Math.max(min, Math.min(max, value.getAsInt())), min, max, 1));
		input.setName(key);
		SidebarStyle.row(parent, label, input);
		input.addChangeListener(e ->
		{
			if (!syncing)
			{
				int n = (Integer) input.getValue();
				if (key.equals("labelFontSize") && n > 0 && n < 8)
					n = 8;
				icons.configs.setConfiguration(ImprovedLootingConfig.GROUP, key, n);
			}
		});
		refreshers.add(() -> input.setValue(Math.max(min, Math.min(max, value.getAsInt()))));
		return input;
	}

	private <T extends Enum<T>> JComboBox<T> choice(JPanel parent, String label, String key, T[] values,
			Supplier<T> value)
	{
		JComboBox<T> input = new JComboBox<>(values);
		input.setSelectedItem(value.get());
		input.setName(key);
		SidebarStyle.row(parent, label, input);
		input.addActionListener(e ->
		{
			if (!syncing)
				icons.configs.setConfiguration(ImprovedLootingConfig.GROUP, key, input.getSelectedItem());
		});
		refreshers.add(() -> input.setSelectedItem(value.get()));
		return input;
	}

	private static void section(JPanel parent, String title)
	{
		JLabel label = new JLabel(title);
		label.setFont(label.getFont().deriveFont(Font.BOLD));
		label.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
		parent.add(label);
	}

	private static void enableControls(Container parent, boolean enabled)
	{
		for (Component child : parent.getComponents())
		{
			child.setEnabled(enabled);
			if (child instanceof Container)
				enableControls((Container) child, enabled);
		}
	}

	private static JPanel column()
	{
		return SidebarStyle.column();
	}

	private static JScrollPane scroll(JPanel panel)
	{
		return SidebarStyle.scroll(panel);
	}

	private static String html(String text)
	{
		return "<html><body style='width:150px'>" + text + "</body></html>";
	}

	private static JLabel help(String text)
	{
		return new JLabel(html(text));
	}

	private static void hint(JComponent control, String text)
	{
		String tooltip = html(text);
		control.setToolTipText(tooltip);
		if (control instanceof JSpinner)
		{
			JComponent editor = ((JSpinner) control).getEditor();
			editor.setToolTipText(tooltip);
			if (editor instanceof JSpinner.DefaultEditor)
				((JSpinner.DefaultEditor) editor).getTextField().setToolTipText(tooltip);
		}
	}

	private JButton button(JPanel p, String text, Runnable action)
	{
		JButton b = new JButton(text);
		SidebarStyle.control(b);
		b.setAlignmentX(0);
		b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		b.addActionListener(e -> action.run());
		p.add(b);
		return b;
	}

	void close()
	{
		closed = true;
		timer.stop();
		if (browser != null)
			browser.close();
		if (priceExceptions != null)
			priceExceptions.close();
		if (presets != null)
			presets.close();
		if (editor != null)
			editor.close();
		if (assets != null)
			assets.close();
		if (tierEditor != null)
			tierEditor.close();
	}
}
