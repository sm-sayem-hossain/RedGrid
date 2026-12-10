package redgrid.ui;

import javax.swing.*;
import java.awt.*;

/** Shared little helpers for the RedGrid forms and dialogs. */
final class ThemeKits {

    private ThemeKits() {}

    /** Adds one labelled form row to a vertical BoxLayout panel. */
    static void formRow(JPanel box, String labelText, JComponent field) {
        JPanel wrap = Theme.panel(box.getBackground());
        wrap.setLayout(new BoxLayout(wrap, BoxLayout.Y_AXIS));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = Theme.label(labelText, Theme.mono(10), Theme.DIM);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        wrap.add(l);
        wrap.add(Box.createVerticalStrut(5));
        wrap.add(field);
        box.add(wrap);
        box.add(Box.createVerticalStrut(14));
    }

    /** Horizontal row of components, left aligned inside a BoxLayout panel. */
    static JPanel row(JComponent... items) {
        JPanel p = Theme.panel(new Color(0, 0, 0, 0));
        p.setOpaque(false);
        p.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 0));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (JComponent c : items) p.add(c);
        return p;
    }

    /** Brand for the left side of the navbar, with an optional page title beside it. */
    static JPanel brandTitle(String roleTitle) {
        JPanel left = Theme.panel(Theme.SURFACE);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        JLabel brand = Theme.label("RedGrid", Theme.sans(Font.BOLD, 17), Theme.ACCENT);
        brand.setAlignmentY(Component.CENTER_ALIGNMENT);
        left.add(brand);
        if (roleTitle != null && !roleTitle.isBlank()) {
            JLabel sep = Theme.label("/", Theme.sans(Font.PLAIN, 16), Theme.DIM);
            JLabel title = Theme.label(roleTitle, Theme.sans(Font.BOLD, 18), Theme.INK);
            sep.setAlignmentY(Component.CENTER_ALIGNMENT);
            title.setAlignmentY(Component.CENTER_ALIGNMENT);
            left.add(Box.createHorizontalStrut(10));
            left.add(sep);
            left.add(Box.createHorizontalStrut(10));
            left.add(title);
        }
        return left;
    }

    /** Right side of the navbar: phone · id on top, logout below. */
    static JPanel userArea(String userName, String userId, Runnable onLogout) {
        JPanel right = Theme.panel(Theme.SURFACE);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));

        JLabel meta = Theme.label(userName + " · " + userId, Theme.mono(11), Theme.MUTED);
        meta.setAlignmentX(Component.RIGHT_ALIGNMENT);

        JButton out = Theme.button("Log out", false);
        out.setFont(Theme.sans(Font.PLAIN, 12));
        out.setPreferredSize(new Dimension(90, 30));
        out.setMaximumSize(new Dimension(90, 30));
        out.setAlignmentX(Component.RIGHT_ALIGNMENT);
        out.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE_STRONG, 1, false),
            BorderFactory.createEmptyBorder(5, 16, 5, 16)));
        out.addActionListener(e -> onLogout.run());

        right.add(meta);
        right.add(Box.createVerticalStrut(6));
        right.add(out);
        return right;
    }

    /** Deck-styled card: surface, hairline border, kicker header. */
    static JPanel card(String kickerText) {
        JPanel p = Theme.panel(Theme.SURFACE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE, 1),
            BorderFactory.createEmptyBorder(24, 28, 24, 28)));
        p.add(Theme.kicker(kickerText));
        p.add(Box.createVerticalStrut(16));
        return p;
    }

    static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "RedGrid", JOptionPane.ERROR_MESSAGE);
    }

    static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "RedGrid", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Builds a styled JTable from a two-dimensional snapshot. */
    static JTable table(String[] cols, String[][] rows) {
        JTable t = new JTable(rows, cols);
        Theme.styleTable(t);
        t.setEnabled(false);
        return t;
    }
}
