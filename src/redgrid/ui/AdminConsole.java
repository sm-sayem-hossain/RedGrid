package redgrid.ui;

import redgrid.model.*;
import redgrid.service.Store;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/**
 * Admin console: registry audit (users), request monitor, and donation log
 * in deck-styled tables with mono headers. Requests can be closed and
 * non-admin accounts removed from here.
 */
public class AdminConsole extends JFrame {

    public AdminConsole(Admin me) {
        super("RedGrid — Admin Console");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 680);
        setMinimumSize(new Dimension(880, 600));
        setLocationRelativeTo(null);

        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());
        root.add(ThemeKits.headerBar("Admin console", me.getName(), me.getId(),
                () -> { dispose(); new LoginFrame(); }), BorderLayout.NORTH);

        JComponent tabs = TabStrip.build(
            new String[]{"User registry", "Emergency requests", "Donation log"},
            new JComponent[]{registryAudit(), requestMonitor(), donationLog()});

        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
        setVisible(true);
    }

    private JPanel registryAudit() {
        String[] cols = {"ID", "Name", "Phone", "District", "Role", "Blood group", "Status"};
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (User u : Store.getUsers()) {
            String group = "—", status = "—";
            if (u instanceof Donor d) {
                group = d.getBloodGroup().label();
                status = d.eligibilityText();
            } else if (u instanceof Recipient r) {
                group = r.getBloodGroup().label();
            }
            rows.add(new String[]{u.getId(), u.getName(), u.getPhone(),
                    u.getDistrict(), u.getRole().name(), group, status});
        }
        DefaultTableModel model = readOnlyModel(rows, cols);
        JTable table = styledTable(model);

        JButton remove = Theme.button("Remove Selected Account", false);
        remove.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { ThemeKits.error(this, "Select an account to remove."); return; }
            String id = String.valueOf(table.getValueAt(row, 0));
            User target = Store.findById(id);
            if (target == null) { model.removeRow(row); return; }
            int ok = JOptionPane.showConfirmDialog(this,
                "Remove " + target.getName() + " (" + id + ")?",
                "Confirm removal", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (ok != JOptionPane.YES_OPTION) return;
            String err = Store.removeAccount(target);
            if (err != null) { ThemeKits.error(this, err); return; }
            model.removeRow(row);
        });

        return wrapTable(table, actionRow(remove));
    }

    private JPanel requestMonitor() {
        String[] cols = {"ID", "Group", "Bags", "Hospital", "District", "Urgent",
                         "Accepted", "Alerted", "Status"};
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (BloodRequest r : Store.getRequests()) {
            rows.add(new String[]{r.getId(), r.getBloodGroup().label(),
                    String.valueOf(r.getBags()), r.getHospital(), r.getDistrict(),
                    r.isUrgent() ? "YES" : "no",
                    r.acceptedCount() + "/" + r.getBags(),
                    String.valueOf(r.alertedCount()),
                    r.getStatus().name()});
        }
        DefaultTableModel model = readOnlyModel(rows, cols);
        JTable table = styledTable(model);

        JButton close = Theme.button("Close Selected Request", false);
        close.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { ThemeKits.error(this, "Select a request to close."); return; }
            String id = String.valueOf(table.getValueAt(row, 0));
            BloodRequest req = null;
            for (BloodRequest r : Store.getRequests()) if (r.getId().equals(id)) { req = r; break; }
            if (req == null) { model.removeRow(row); return; }
            String err = Store.adminCloseRequest(req);
            if (err != null) { ThemeKits.error(this, err); return; }
            model.setValueAt(req.getStatus().name(), row, 8);
        });

        return wrapTable(table, actionRow(close));
    }

    private JPanel donationLog() {
        String[] cols = {"ID", "Donor", "Recipient", "Group", "Hospital", "District", "Date"};
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        for (DonationRecord d : Store.getRecords()) {
            rows.add(new String[]{d.getId(), d.getDonorName(), d.getRecipientName(),
                    d.getBloodGroup().label(), d.getHospital(), d.getDistrict(),
                    d.getDate().toString()});
        }
        JTable table = styledTable(readOnlyModel(rows, cols));
        table.setEnabled(false);
        return wrapTable(table, null);
    }

    private DefaultTableModel readOnlyModel(java.util.List<String[]> rows, String[] cols) {
        return new DefaultTableModel(rows.toArray(new String[0][]), cols) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    private JTable styledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        Theme.styleTable(table);
        table.setRowSelectionAllowed(true);
        return table;
    }

    private JPanel actionRow(JButton button) {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 10));
        footer.setOpaque(false);
        footer.add(button);
        return footer;
    }

    private JPanel wrapTable(JTable table, JComponent footer) {
        JPanel panel = Theme.panel(Theme.BG);
        panel.setLayout(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));
        JScrollPane scroll = new JScrollPane(table);
        Theme.hideVerticalScroll(scroll);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        panel.add(scroll, BorderLayout.CENTER);
        if (footer != null) panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }
}
