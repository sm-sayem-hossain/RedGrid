package redgrid.ui;

import javax.swing.*;
import java.awt.*;

/**
 * Flat rectangular tab strip built from theme buttons — selected tab is an
 * accent-filled button, the rest are hairline outlines. No platform tab UI.
 * The bar can carry a leading brand/title and a trailing user area so the
 * whole navigation stays on a single horizontal row.
 */
public final class TabStrip {

    public record Strip(JComponent view, Runnable[] nothing) {}

    private TabStrip() {}

    public static JComponent build(String[] labels, JComponent[] pages) {
        return build(labels, pages, null, null);
    }

    /**
     * Builds a single-row navbar: {@code leading} on the left, the tab buttons
     * beside it, and {@code trailing} on the right, above the card deck.
     */
    public static JComponent build(String[] labels, JComponent[] pages,
                                   JComponent leading, JComponent trailing) {
        JPanel bar = Theme.panel(Theme.SURFACE);
        bar.setLayout(new BorderLayout());
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE),
            BorderFactory.createEmptyBorder(12, 28, 12, 28)));

        CardLayout cards = new CardLayout();
        JPanel deck = Theme.panel(Theme.BG);
        deck.setLayout(cards);

        JPanel tabs = new JPanel();
        tabs.setOpaque(false);
        tabs.setLayout(new BoxLayout(tabs, BoxLayout.X_AXIS));

        JButton[] buttons = new JButton[labels.length];
        tabs.add(Box.createHorizontalGlue());
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            JButton b = Theme.button(labels[i], i == 0);
            b.setFont(Theme.sans(Font.PLAIN, 13));
            b.setPreferredSize(new Dimension(150, 40));
            b.setMaximumSize(new Dimension(150, 40));
            b.setAlignmentY(Component.CENTER_ALIGNMENT);
            b.addActionListener(e -> {
                for (int j = 0; j < buttons.length; j++) applyStyle(buttons[j], j == idx);
                cards.show(deck, "page" + idx);
            });
            buttons[i] = b;
            if (i > 0) tabs.add(Box.createHorizontalStrut(8));
            tabs.add(b);
            deck.add(pages[i], "page" + i);
        }
        tabs.add(Box.createHorizontalGlue());

        if (leading != null) bar.add(leading, BorderLayout.WEST);
        bar.add(tabs, BorderLayout.CENTER);
        if (trailing != null) bar.add(trailing, BorderLayout.EAST);

        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());
        root.add(bar, BorderLayout.NORTH);
        root.add(deck, BorderLayout.CENTER);
        SwingUtilities.invokeLater(() -> applyStyle(buttons[0], true));
        return root;
    }

    private static void applyStyle(JButton b, boolean selected) {
        if (selected) {
            b.setBackground(Theme.ACCENT);
            b.setForeground(Theme.SURFACE);
            b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.ACCENT, 1, false),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        } else {
            b.setBackground(Theme.SURFACE);
            b.setForeground(Theme.INK);
            b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE_STRONG, 1, false),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        }
        b.repaint();
    }
}
