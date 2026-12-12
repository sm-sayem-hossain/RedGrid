package redgrid.ui;

import redgrid.model.*;
import redgrid.persistence.FilePersistenceManager;
import redgrid.service.Store;

import javax.swing.*;
import java.awt.*;

/**
 * Entry window: deck-style hero on the left ("Red" in ink, "Grid" in accent)
 * and a login card on the right. Registering an account logs straight in.
 */
public class LoginFrame extends JFrame {

    private static final String[] GROUPS = {"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};

    public LoginFrame() {
        super("");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(980, 640);
        setMinimumSize(new Dimension(920, 620));
        setLocationRelativeTo(null);

        setContentPane(buildHero());
        setVisible(true);
    }

    private JPanel buildHero() {
        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());

        // left — display type
        JPanel left = Theme.panel(Theme.BG);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBorder(BorderFactory.createEmptyBorder(0, 72, 120, 30));

        JLabel kicker = Theme.kicker("Real-Time Blood Donor Network");
        kicker.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel title = new JPanel(false);
        title.setBackground(Theme.BG);
        title.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel red = Theme.label("Red", Theme.display(Font.PLAIN, 92), Theme.ACCENT);
        JLabel grid = Theme.label("Grid", Theme.display(Font.BOLD, 92), Theme.INK);
        title.add(red);
        title.add(grid);

        JTextArea sub = new JTextArea(
            "Bridge the gap between emergency recipients and\nvoluntary donors — instant matching, real-time alerts,\nand systematic 90-day donor cooldown tracking.");
        sub.setEditable(false);
        sub.setLineWrap(false);
        sub.setFont(Theme.sans(Font.PLAIN, 16));
        sub.setForeground(Theme.MUTED);
        sub.setBackground(Theme.BG);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        left.add(Box.createVerticalGlue());
        left.add(kicker);
        left.add(Box.createVerticalStrut(18));
        left.add(title);
        left.add(Box.createVerticalStrut(24));
        left.add(sub);
        left.add(Box.createVerticalGlue());

        // right — login card
        JPanel right = Theme.panel(Theme.BG);
        right.setLayout(new GridBagLayout());
        right.setBorder(BorderFactory.createEmptyBorder(40, 30, 40, 72));
        right.add(loginCard());

        root.add(left, BorderLayout.CENTER);
        root.add(right, BorderLayout.EAST);
        return root;
    }

    private JPanel loginCard() {
        JTextField idField = Theme.textField();
        JPasswordField passField = Theme.passwordField();
        JButton login = Theme.button("Log in", true);
        JButton register = Theme.button("Register", false);

        login.addActionListener(e -> {
            String idText = idField.getText().trim();
            String passText = new String(passField.getPassword()).trim();
            User u = Store.verifyCredentials(idText, passText);
            if (u == null) {
                if (!Store.accountExists(idText)) {
                    ThemeKits.error(this, "No account found for \"" + idText + "\".\n"
                            + "Click Register to create an account first.");
                } else {
                    ThemeKits.error(this, "Wrong password for this account. Please try again.");
                }
                return;
            }
            dispose();
            openConsole(u);
        });

        register.addActionListener(e -> showRegisterDialog());

        JPanel card = Theme.panel(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE, 1),
            BorderFactory.createEmptyBorder(32, 32, 32, 32)));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        card.add(Box.createVerticalGlue());
        card.add(Theme.kicker("Authentication"));
        card.add(Box.createVerticalStrut(14));
        card.add(Theme.label("Welcome back", Theme.display(Font.BOLD, 26), Theme.INK));
        card.add(Box.createVerticalStrut(24));

        ThemeKits.formRow(card, "ID / Phone", idField);
        ThemeKits.formRow(card, "Password", passField);

        card.add(Box.createVerticalStrut(10));
        card.add(ThemeKits.row(login, register));
        card.add(Box.createVerticalStrut(14));

        JLabel hint = Theme.label("New here? Click Register to create an account.",
                Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(hint);
        card.add(Box.createVerticalStrut(6));

        JLabel sync = Theme.label(syncStatusText(), Theme.mono(10), syncStatusColor());
        sync.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(sync);
        card.add(Box.createVerticalGlue());
        return card;
    }

    /** Tells the user which data source login is checking, so stale/offline data is obvious. */
    private String syncStatusText() {
        if (FilePersistenceManager.isLocalMode()) return "● LOCAL MODE — data stays on this computer";
        return FilePersistenceManager.lastSyncOk()
                ? "● CONNECTED — synced with the RedGrid server"
                : "● OFFLINE — using local data; accounts registered elsewhere may be missing";
    }

    private Color syncStatusColor() {
        if (FilePersistenceManager.isLocalMode()) return Theme.MUTED;
        return FilePersistenceManager.lastSyncOk() ? Theme.SUCCESS : Theme.ACCENT;
    }

    /** Minimal sign-up: name, phone, password, blood group — then straight in. */
    private void showRegisterDialog() {
        JDialog d = new JDialog(this, "Register — RedGrid", true);
        d.setSize(430, 540);
        d.setLocationRelativeTo(this);

        JTextField name = Theme.textField();
        JTextField phone = Theme.textField();
        JPasswordField pass = Theme.passwordField();
        JComboBox<String> group = Theme.comboBox(GROUPS);
        JComboBox<String> roleBox = Theme.comboBox(new String[]{"Donor", "Recipient"});
        JButton create = Theme.button("Create account", true);
        JButton cancel = Theme.button("Cancel", false);

        create.addActionListener(e -> {
            BloodGroup bg = BloodGroup.fromLabel((String) group.getSelectedItem());
            User.Role role = "Recipient".equals(roleBox.getSelectedItem())
                    ? User.Role.RECIPIENT : User.Role.DONOR;
            String err = Store.registerUser(name.getText(), phone.getText().trim(),
                    new String(pass.getPassword()), bg, role);
            if (err != null) { ThemeKits.error(d, err); return; }
            User u = Store.verifyCredentials(phone.getText().trim(),
                    new String(pass.getPassword()));
            d.dispose();
            dispose();
            openConsole(u);
        });
        cancel.addActionListener(e -> d.dispose());

        JPanel body = Theme.panel(Theme.SURFACE);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));
        body.add(Theme.kicker("Registration"));
        body.add(Box.createVerticalStrut(16));
        ThemeKits.formRow(body, "Full name", name);
        ThemeKits.formRow(body, "Phone (01XXXXXXXXX)", phone);
        ThemeKits.formRow(body, "Password", pass);
        ThemeKits.formRow(body, "Account type", roleBox);
        ThemeKits.formRow(body, "Blood group", group);
        body.add(Box.createVerticalStrut(4));
        body.add(ThemeKits.row(create, cancel));

        d.setContentPane(body);
        d.setVisible(true);
    }

    private void openConsole(User u) {
        if (u instanceof Admin admin) {
            new AdminConsole(admin);
        } else {
            new Dashboard(u); // donor or recipient — the dashboard adapts by role
        }
    }
}
