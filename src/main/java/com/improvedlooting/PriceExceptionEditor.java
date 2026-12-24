package com.improvedlooting;

import com.improvedlooting.PriceException.Group;
import com.improvedlooting.PriceException.Target;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.swing.*;

final class PriceExceptionEditor extends JPanel
{
	private final LootPreferences preferences;
	private final Long profile;
	private long revision;
	private JDialog dialog;
	private final JPanel tierRow;
	private boolean closed;
	private final DefaultListModel<PriceException> model = new DefaultListModel<>();
	final JList<PriceException> rules = new JList<>(model);
	final JComboBox<Group> group = new JComboBox<>(Group.values());
	final JComboBox<Target> minimum = new JComboBox<>();
	final ItemPicker picker;
	final JTextField hide = new JTextField();
	final JTextField show = new JTextField();
	final JButton save = new JButton("Save rule");
	final JButton remove = new JButton("Remove");
	final JButton add = new JButton("New rule");
	final JLabel status = new JLabel(" ");

	PriceExceptionEditor(ItemSearch search, LootPreferences preferences)
	{
		super(new BorderLayout(0, 10));
		this.preferences = preferences;
		profile = ProfileIdentity.current(preferences.configs);
		picker = new ItemPicker(search, 3);
		setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		rules.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		rules.setVisibleRowCount(4);
		rules.setFixedCellHeight(24);
		rules.addListSelectionListener(e ->
		{
			if (!e.getValueIsAdjusting())
				edit(rules.getSelectedValue());
		});
		JPanel saved = new JPanel(new BorderLayout(0, 5));
		saved.add(SidebarStyle.title("SAVED EXCEPTIONS"), BorderLayout.NORTH);
		saved.add(new JScrollPane(rules), BorderLayout.CENTER);
		JPanel actions = new JPanel(new GridLayout(1, 2, 6, 0));
		actions.add(add);
		actions.add(remove);
		saved.add(actions, BorderLayout.SOUTH);
		add(saved, BorderLayout.CENTER);

		JPanel form = new JPanel();
		form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
		row(form, "Applies to", group);
		picker.setAlignmentX(LEFT_ALIGNMENT);
		form.add(picker);
		tierRow = row(form, "Minimum tier", minimum);
		minimum.setToolTipText("Includes equal or higher base Prayer XP in this group.");
		row(form, "Hide up to", hide);
		row(form, "Show at least", show);
		hide.setToolTipText("Hide this many or fewer, even above the GP minimum.");
		show.setToolTipText("Keep the label and Take at this quantity or higher, even for unowned items below the GP minimum.");
		form.add(new JLabel("Blank uses your GP minimum. Exact items override groups."));
		JPanel footer = new JPanel(new BorderLayout(0, 5));
		footer.add(status, BorderLayout.NORTH);
		footer.add(save, BorderLayout.SOUTH);
		JPanel editor = new JPanel(new BorderLayout(0, 8));
		editor.add(form, BorderLayout.CENTER);
		editor.add(footer, BorderLayout.SOUTH);
		add(editor, BorderLayout.SOUTH);
		for (JButton b : new JButton[] { add, remove, save })
			SidebarStyle.control(b);
		group.addActionListener(e -> updateTarget());
		add.addActionListener(e ->
		{
			rules.clearSelection();
			edit(null);
		});
		save.addActionListener(e -> update(false));
		remove.addActionListener(e -> update(true));
		show.addActionListener(e -> save.doClick());
		hide.addActionListener(e -> save.doClick());
		reload();
	}

	private static JPanel row(JPanel form, String label, JComponent field)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setAlignmentX(LEFT_ALIGNMENT);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
		row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		JLabel text = new JLabel(label);
		text.setPreferredSize(new Dimension(112, 28));
		row.add(text, BorderLayout.WEST);
		row.add(field, BorderLayout.CENTER);
		form.add(row);
		return row;
	}

	private void updateTarget()
	{
		Group selected = (Group) group.getSelectedItem();
		picker.setVisible(selected == Group.ITEM);
		minimum.removeAllItems();
		for (Target tier : Target.values())
			if (tier.group == selected)
				minimum.addItem(tier);
		tierRow.setVisible(selected == Group.BONES || selected == Group.ASHES);
		revalidate();
		repaint();
	}

	private void reload()
	{
		revision = preferences.revision();
		model.clear();
		model.addAll(preferences.snapshot().priceExceptions);
		edit(null);
	}

	private void edit(PriceException rule)
	{
		remove.setEnabled(rule != null);
		save.setText(rule == null ? "Save rule" : "Update rule");
		group.setSelectedItem(rule == null ? Group.ITEM : rule.target.group);
		if (rule != null)
			minimum.setSelectedItem(rule.target);
		picker.select(rule != null && rule.target == Target.ITEM ? new ItemSearch.Choice(rule.itemId, rule.name) : null);
		hide.setText(rule == null || rule.hideUpTo == 0 ? "" : Integer.toString(rule.hideUpTo));
		show.setText(rule == null || rule.showAtLeast == 0 ? "" : Integer.toString(rule.showAtLeast));
		status.setText(" ");
	}

	private int quantity(JTextField field)
	{
		String text = field.getText().trim();
		if (text.isEmpty())
			return 0;
		try
		{
			int value = Integer.parseInt(text);
			if (value <= 0)
				throw new IllegalArgumentException("Use a positive quantity or leave the field blank.");
			return value;
		}
		catch (NumberFormatException ex)
		{
			throw new IllegalArgumentException("Use a whole number from 1 to 2,147,483,647.");
		}
	}

	private void update(boolean delete)
	{
		if (closed || !Objects.equals(profile, ProfileIdentity.current(preferences.configs)))
			return;
		List<PriceException> next = new ArrayList<>(preferences.snapshot().priceExceptions);
		int index = rules.getSelectedIndex();
		try
		{
			if (revision != preferences.revision())
				throw new IllegalArgumentException("Loot rules changed. Reopen this window.");
			if (delete)
				next.remove(index);
			else
			{
				Target target = (Target) minimum.getSelectedItem();
				ItemSearch.Choice item = target == Target.ITEM ? picker.selected() : null;
				PriceException rule = new PriceException(target, item == null ? 0 : item.id,
						item == null ? null : item.name, quantity(hide), quantity(show));
				if (index < 0)
					next.add(rule);
				else
					next.set(index, rule);
			}
			preferences.setPriceExceptions(revision, next);
			reload();
			status.setForeground(SidebarStyle.ACCENT);
			status.setText(delete ? "Rule removed." : "Rule saved.");
		}
		catch (IllegalArgumentException ex)
		{
			status.setForeground(new Color(255, 152, 122));
			status.setText(ex.getMessage());
		}
	}

	boolean isOpen()
	{
		return dialog != null && dialog.isDisplayable();
	}

	void open(Component parent)
	{
		if (isOpen())
		{
			dialog.toFront();
			return;
		}
		dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "Price exceptions");
		dialog.setContentPane(this);
		dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		dialog.addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowClosed(WindowEvent e)
			{
				close();
			}
		});
		dialog.setMinimumSize(new Dimension(425, 485));
		dialog.setSize(490, 574);
		dialog.setLocationRelativeTo(dialog.getOwner());
		dialog.setVisible(true);
	}

	void close()
	{
		closed = true;
		picker.close();
		if (isOpen())
			dialog.dispose();
	}
}
