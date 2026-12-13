package redgrid.ui;

import redgrid.model.*;
import redgrid.service.AlertDispatcher;
import redgrid.service.MatchingEngine;
import redgrid.service.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Unified member dashboard — one account can both file emergency requests
 * and receive donor alerts. Tabs: overview (cooldown + alerts + contact
 * exchange), blood request, and profile with district-level address.
 */
public class Dashboard extends JFrame {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM d, yyyy");
    private static final DateTimeFormatter FMT_TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm");

    private User me;
    /** Non-null only when this account is a Donor; recipients get no alerts. */
    private Donor donor;
    private final JLabel statDonorStatus = Theme.label("", Theme.sans(Font.BOLD, 16), Theme.INK);
    private final JLabel statDonorSubtitle = Theme.label("", Theme.mono(11), Theme.MUTED);
    private final JLabel statAlertCount = Theme.label("0", Theme.display(Font.BOLD, 22), Theme.ACCENT);
    private final JLabel statAcceptedDonorCount = Theme.label("0", Theme.display(Font.BOLD, 22), Theme.ACCENT);
    private final JLabel statReqCount = Theme.label("0", Theme.display(Font.BOLD, 22), Theme.INK);
    private final JLabel statReqSubtitle = Theme.label("No active requests", Theme.mono(11), Theme.MUTED);

    private final DefaultListModel<String> myRequests = new DefaultListModel<>();
    private final java.util.Map<String, BloodRequest> myReqById = new java.util.LinkedHashMap<>();
    private final DefaultListModel<String> alertLog = new DefaultListModel<>();
    private final DefaultListModel<String> pendingModel = new DefaultListModel<>();
    private final java.util.Map<String, BloodRequest> pendingById = new java.util.LinkedHashMap<>();
    private final JList<String> pendingList = new JList<>(pendingModel);
    private final JList<String> myReqList = new JList<>(myRequests);
    private final JList<String> historyList = new JList<>(alertLog);
    private final DefaultListModel<String> myAcceptedDonors = new DefaultListModel<>();
    private final DefaultListModel<String> patientContacts = new DefaultListModel<>();
    private final JList<String> myAcceptedDonorsList = new JList<>(myAcceptedDonors);
    private final JList<String> patientContactsList = new JList<>(patientContacts);
    private javax.swing.Timer liveRefresh;
    private String lastDataSignature = "";

    public Dashboard(User me) {
        super("RedGrid — Dashboard");
        this.me = me;
        this.donor = me instanceof Donor d ? d : null;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1020, 700);
        setMinimumSize(new Dimension(1000, 620));
        setLocationRelativeTo(null);

        Runnable logout = () -> {
            stopLiveRefresh();
            if (donor != null) AlertDispatcher.removeObserver(donor);
            dispose();
            new LoginFrame();
        };
        JComponent tabs = TabStrip.build(
            new String[]{"Overview", "Blood Request", "Profile"},
            new JComponent[]{overviewTab(), requestTab(), profileTab()},
            ThemeKits.brandTitle(null),
            ThemeKits.userArea(me.getName(), me.getId(), logout));

        JPanel root = Theme.panel(Theme.BG);
        root.setLayout(new BorderLayout());
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
        installDeselectOnBlank(root);
        refreshStatus();
        refreshRequests();
        if (donor != null) Store.syncAlertsFor(donor);
        refreshAlerts();
        setVisible(true);

        // in-app alert refresh: dispatcher thread nudges the list while logged in
        if (donor != null) {
            AlertDispatcher.notifyObserver(donor, r -> SwingUtilities.invokeLater(this::refreshAlerts));
            AlertDispatcher.start();
        }

        // Live refresh for every role. Previously only donors refreshed; a
        // recipient sat on (0/2) until they acted. Rebuild only on real change.
        lastDataSignature = dataSignature();
        liveRefresh = new javax.swing.Timer(2000, e -> {
            String sig = dataSignature();
            if (sig.equals(lastDataSignature)) return;
            lastDataSignature = sig;
            reloadIdentity();
            refreshStatus();
            refreshRequests();
            if (donor != null) refreshAlerts();
        });
        liveRefresh.start();

        // unregister on close so a disposed dashboard is never refreshed again
        WindowAdapter unregister = new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { stopLiveRefresh(); }
            @Override public void windowClosed(WindowEvent e)  { stopLiveRefresh(); }
        };
        addWindowListener(unregister);
    }

    private void stopLiveRefresh() {
        if (liveRefresh != null) liveRefresh.stop();
        if (donor != null) AlertDispatcher.removeObserver(donor);
    }

    /** Cheap fingerprint of request/user state so the live timer rebuilds only on real change. */
    private String dataSignature() {
        StringBuilder sb = new StringBuilder();
        for (BloodRequest r : Store.getRequests()) {
            sb.append(r.getId()).append('|').append(r.getStatus()).append('|')
              .append(r.acceptedCount()).append('|').append(r.alertedCount()).append('|');
            for (java.util.Map.Entry<String, BloodRequest.Response> e : r.responsesSnapshot().entrySet())
                sb.append(e.getKey()).append(':').append(e.getValue()).append(',');
            sb.append(';');
        }
        for (User u : Store.getUsers())
            sb.append(u.getId()).append(':').append(u.getName()).append(':')
              .append(u.getPhone()).append(':').append(u.getDistrict()).append(',');
        return sb.toString();
    }

    /**
     * Re-resolves this account from the Store. A sync reload replaces every
     * user object, so the dashboard must not keep writing to the old instance.
     */
    private void reloadIdentity() {
        User fresh = Store.findById(me.getId());
        if (fresh == null) return;
        me = fresh;
        donor = fresh instanceof Donor d ? d : null;
    }

    /** Blood group shared by donor and recipient accounts. */
    private BloodGroup myBloodGroup() {
        return donor != null ? donor.getBloodGroup() : ((Recipient) me).getBloodGroup();
    }

    private void setMyBloodGroup(BloodGroup group) {
        if (donor != null) donor.setBloodGroup(group);
        else ((Recipient) me).setBloodGroup(group);
    }

    // ---------- overview ----------

    private JPanel createMetricCard(String kicker, JComponent primary, JComponent secondary) {
        JPanel card = Theme.panel(Theme.SURFACE);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Theme.LINE, 1),
            BorderFactory.createEmptyBorder(16, 18, 16, 18)));
        card.add(Theme.kicker(kicker));
        card.add(Box.createVerticalStrut(10));
        primary.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(primary);
        card.add(Box.createVerticalStrut(4));
        secondary.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(secondary);
        return card;
    }

    private JPanel overviewTab() {
        JPanel body = Theme.panel(Theme.BG);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(24, 48, 32, 48));

        // 1. Top Metric Cards (3 columns)
        JPanel statsGrid = Theme.panel(Theme.BG);
        statsGrid.setLayout(new GridLayout(1, 3, 16, 0));
        statsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        statsGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 115));

        JPanel profileCard = createMetricCard(
                donor != null ? "DONOR PROFILE" : "RECIPIENT PROFILE",
                statDonorStatus, statDonorSubtitle);
        JPanel middleCard = donor != null
                ? createMetricCard("ACTIVE ALERTS IN YOUR DISTRICT", statAlertCount,
                        Theme.label("Matching donors in your district", Theme.mono(11), Theme.MUTED))
                : createMetricCard("DONORS COMING TO HELP", statAcceptedDonorCount,
                        Theme.label("Accepted your requests", Theme.mono(11), Theme.MUTED));
        JPanel reqCountCard = createMetricCard("MY BLOOD REQUESTS", statReqCount, statReqSubtitle);

        statsGrid.add(profileCard);
        statsGrid.add(middleCard);
        statsGrid.add(reqCountCard);

        body.add(statsGrid);
        body.add(Box.createVerticalStrut(20));

        // 2. Urgent Live Alerts Section
        JPanel alertsCard = ThemeKits.card("EMERGENCY REQUESTS IN YOUR DISTRICT");
        alertsCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        pendingList.setFont(Theme.mono(12));
        pendingList.setBackground(Theme.SURFACE);
        pendingList.setForeground(Theme.INK);
        pendingList.setSelectionBackground(Theme.ACCENT_SOFT);
        pendingList.setSelectionForeground(Theme.INK);
        pendingList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scrollAlerts = new JScrollPane(pendingList);
        Theme.hideVerticalScroll(scrollAlerts);
        scrollAlerts.setPreferredSize(new Dimension(760, 115));
        scrollAlerts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        scrollAlerts.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        forwardMouseWheel(scrollAlerts);

        JPanel alertActionRow = Theme.panel(Theme.SURFACE);
        alertActionRow.setLayout(new FlowLayout(FlowLayout.LEFT, 12, 0));
        alertActionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton acceptBtn = Theme.button("Accept Selected", true);
        acceptBtn.setPreferredSize(new Dimension(160, 38));
        acceptBtn.addActionListener(e -> actOnSelected(true));
        alertActionRow.add(acceptBtn);
        JButton declineBtn = Theme.button("Decline", false);
        declineBtn.setPreferredSize(new Dimension(110, 38));
        declineBtn.addActionListener(e -> actOnSelected(false));
        alertActionRow.add(declineBtn);
        JLabel alertHelp = Theme.label("Select a request above to respond as a donor.", Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        alertActionRow.add(alertHelp);

        alertsCard.add(scrollAlerts);
        alertsCard.add(Box.createVerticalStrut(12));
        alertsCard.add(alertActionRow);

        if (donor != null) {
            body.add(alertsCard);
            body.add(Box.createVerticalStrut(20));
        }

        // 3. Two Column Section (My Posted Requests + Activity / Cooldown)
        JPanel twoCol = Theme.panel(Theme.BG);
        twoCol.setLayout(new GridLayout(1, donor != null ? 2 : 1, 16, 0));
        twoCol.setAlignmentX(Component.LEFT_ALIGNMENT);
        twoCol.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));

        // Left Col: My Requests
        JPanel myReqCard = ThemeKits.card("MY POSTED REQUESTS");
        myReqList.setFont(Theme.mono(12));
        myReqList.setBackground(Theme.SURFACE);
        myReqList.setForeground(Theme.INK);
        myReqList.setSelectionBackground(Theme.ACCENT_SOFT);
        myReqList.setSelectionForeground(Theme.INK);
        JScrollPane myReqScroll = new JScrollPane(myReqList);
        Theme.hideVerticalScroll(myReqScroll);
        myReqScroll.setPreferredSize(new Dimension(360, 140));
        myReqScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        forwardMouseWheel(myReqScroll);
        myReqCard.add(myReqScroll);
        myReqCard.add(Box.createVerticalStrut(10));
        JButton closeBtn = Theme.button("Close Selected Request", false);
        closeBtn.addActionListener(e -> closeSelectedRequest());
        myReqCard.add(closeBtn);

        // Right Col: Activity / Cooldown History
        JPanel historyCard = ThemeKits.card("ACTIVITY & DONATION LOG");
        historyList.setFont(Theme.mono(12));
        historyList.setBackground(Theme.SURFACE);
        historyList.setForeground(Theme.INK);
        historyList.setSelectionBackground(Theme.ACCENT_SOFT);
        historyList.setSelectionForeground(Theme.INK);
        JScrollPane histScroll = new JScrollPane(historyList);
        Theme.hideVerticalScroll(histScroll);
        histScroll.setPreferredSize(new Dimension(360, 140));
        histScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        forwardMouseWheel(histScroll);
        historyCard.add(histScroll);

        twoCol.add(myReqCard);
        if (donor != null) twoCol.add(historyCard);

        body.add(twoCol);
        body.add(Box.createVerticalStrut(20));

        // 4. Contact exchange: donors see the patient, recipients see their donors.
        if (donor != null) {
            body.add(patientContactCard());
            body.add(Box.createVerticalStrut(20));
        }
        body.add(acceptedDonorContactCard());
        body.add(Box.createVerticalStrut(20));

        return wrapTab(body);
    }

    /** Read-only card listing the donors who accepted the current user's requests. */
    private JPanel acceptedDonorContactCard() {
        JPanel card = ThemeKits.card("DONORS COMING TO HELP — CONTACT");
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        styleContactList(myAcceptedDonorsList);
        JScrollPane scroll = new JScrollPane(myAcceptedDonorsList);
        Theme.hideVerticalScroll(scroll);
        scroll.setPreferredSize(new Dimension(760, 105));
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        forwardMouseWheel(scroll);
        card.add(scroll);
        card.add(Box.createVerticalStrut(8));
        JLabel help = Theme.label("Name, phone and address of each accepted donor appear here.",
                Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        help.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(help);
        return card;
    }

    /** Read-only card listing the patients whose requests the current donor accepted. */
    private JPanel patientContactCard() {
        JPanel card = ThemeKits.card("PATIENTS YOU ACCEPTED — CONTACT");
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        styleContactList(patientContactsList);
        JScrollPane scroll = new JScrollPane(patientContactsList);
        Theme.hideVerticalScroll(scroll);
        scroll.setPreferredSize(new Dimension(760, 105));
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        forwardMouseWheel(scroll);
        card.add(scroll);
        card.add(Box.createVerticalStrut(8));
        JLabel help = Theme.label("Call the patient's attendant to coordinate your arrival.",
                Theme.sans(Font.PLAIN, 12), Theme.MUTED);
        help.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(help);
        return card;
    }

    private void styleContactList(JList<String> list) {
        list.setFont(Theme.mono(12));
        list.setBackground(Theme.SURFACE);
        list.setForeground(Theme.INK);
        list.setSelectionBackground(Theme.ACCENT_SOFT);
        list.setSelectionForeground(Theme.INK);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    }

    private void forwardMouseWheel(JScrollPane childScroll) {
        childScroll.addMouseWheelListener(e -> {
            JScrollPane parent = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, childScroll);
            if (parent != null) {
                // If child cannot scroll further in that direction, dispatch to parent scrollpane
                JScrollBar bar = childScroll.getVerticalScrollBar();
                int val = bar.getValue();
                int min = bar.getMinimum();
                int max = bar.getMaximum() - bar.getVisibleAmount();
                if ((e.getWheelRotation() < 0 && val <= min) || (e.getWheelRotation() > 0 && val >= max)) {
                    parent.dispatchEvent(SwingUtilities.convertMouseEvent(childScroll, e, parent));
                }
            }
        });
    }

    private void refreshStatus() {
        reloadIdentity();
        if (donor == null) {
            statDonorStatus.setText(myBloodGroup().label() + " · Recipient Account");
            statDonorStatus.setForeground(Theme.INK);
            statDonorSubtitle.setText("Post blood requests from the Blood Request tab");
            return;
        }
        if (!donor.isAvailableAsDonor()) {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · Alerts Disabled");
            statDonorStatus.setForeground(Theme.DIM);
            statDonorSubtitle.setText("Enable donor alerts in Profile");
            return;
        }

        if (donor.getDistrict() == null || donor.getDistrict().isBlank()
                || "—".equals(donor.getDistrict())) {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · District Needed");
            statDonorStatus.setForeground(Theme.ACCENT);
            statDonorSubtitle.setText("Set your district in Profile");
            return;
        }

        if (donor.isEligible()) {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · Eligible to Donate");
            statDonorStatus.setForeground(Theme.SUCCESS);
            statDonorSubtitle.setText(donor.getLastDonation() == null
                ? "Ready for emergency calls"
                : "Last donated " + FMT.format(donor.getLastDonation()));
        } else {
            statDonorStatus.setText(donor.getBloodGroup().label() + " · Resting (" + donor.daysUntilEligible() + "d left)");
            statDonorStatus.setForeground(Theme.ACCENT);
            statDonorSubtitle.setText("90-day recovery active · " + donor.getDistrict());
        }
    }

    /** Shared by the profile preview and its post-save refresh. */
    private void updateProfileStatusLabels(JLabel pStatus, JLabel pDonorStatus) {
        if (donor == null) {
            pStatus.setText("Account Type:  Recipient (blood requester)");
            pStatus.setForeground(Theme.INK);
            pDonorStatus.setText("Donor Alerts:  Recipient accounts do not receive alerts");
            pDonorStatus.setForeground(Theme.DIM);
            return;
        }
        if (!donor.isAvailableAsDonor()) {
            pStatus.setText("Donation Status:  Donor mode off");
            pStatus.setForeground(Theme.DIM);
        } else {
            pStatus.setText("Donation Status:  " + (donor.isEligible()
                ? "Eligible to Donate"
                : "Cooldown (" + donor.daysUntilEligible() + " days left)"));
            pStatus.setForeground(donor.isEligible() ? Theme.SUCCESS : Theme.ACCENT);
        }
        pDonorStatus.setText(donor.isAvailableAsDonor()
            ? "Donor Alerts:  Active — you will receive emergency alerts"
            : "Donor Alerts:  Off — enable in Edit Profile to receive alerts");
        pDonorStatus.setForeground(donor.isAvailableAsDonor() ? Theme.SUCCESS : Theme.DIM);
    }

    private void refreshRequests() {
        reloadIdentity();
        myRequests.clear();
        myReqById.clear();
        int openCount = 0;
        int totalCount = 0;
        for (BloodRequest r : Store.getRequests()) {
            if (!r.getRecipientId().equals(me.getId())) continue;
            totalCount++;
            if (r.getStatus() == BloodRequest.Status.OPEN) openCount++;
            String flag = r.isUrgent() ? "URGENT" : "NORMAL";
            String row = String.format("%s [%s] %s x%d  %s | %s (%d/%d)",
                r.getId(), flag, r.getBloodGroup(), r.getBags(),
                r.getHospital(), r.getStatus(), r.acceptedCount(), r.getBags());
            myRequests.addElement(row);
            myReqById.put(row, r);
        }
        if (myRequests.isEmpty()) {
            myRequests.addElement("No requests posted by you.");
            statReqCount.setText("0");
            statReqSubtitle.setText("No requests posted yet");
        } else {
            statReqCount.setText(String.valueOf(totalCount));
            statReqSubtitle.setText(openCount + " open");
        }
        refreshContacts();
    }

    /** Rebuilds both contact cards: my accepted donors and the patients I accepted. */
    private void refreshContacts() {
        myAcceptedDonors.clear();
        java.util.Set<String> acceptedDonorIds = new java.util.LinkedHashSet<>();
        for (BloodRequest r : Store.getRequests()) {
            if (!r.getRecipientId().equals(me.getId())) continue;
            if (r.getStatus() == BloodRequest.Status.CLOSED) continue;
            for (Donor d : Store.acceptedDonors(r)) {
                acceptedDonorIds.add(d.getId());
                myAcceptedDonors.addElement(String.format("%s  ·  %s  ·  %s  ·  %s",
                    r.getId(), d.getName(), d.getPhone(), contactAddress(d)));
            }
        }
        statAcceptedDonorCount.setText(String.valueOf(acceptedDonorIds.size()));
        if (myAcceptedDonors.isEmpty())
            myAcceptedDonors.addElement("No donor has accepted your requests yet.");

        patientContacts.clear();
        if (donor != null) {
            for (BloodRequest r : Store.getRequests()) {
                if (r.responseOf(donor.getId()) != BloodRequest.Response.ACCEPTED) continue;
                if (r.getStatus() == BloodRequest.Status.CLOSED) continue;
                User patient = Store.findById(r.getRecipientId());
                String phone = patient != null ? patient.getPhone() : "—";
                String addr = r.getFullAddress() != null
                    ? r.getFullAddress().getFormattedAddress()
                    : r.getHospital() + ", " + r.getDistrict();
                patientContacts.addElement(String.format("%s  ·  %s  ·  %s  ·  %s",
                    r.getId(), r.getRecipientName(), phone, addr));
            }
        }
        if (patientContacts.isEmpty())
            patientContacts.addElement("You have not accepted any request yet.");
    }

    private static String contactAddress(Donor d) {
        if (d.getFullAddress() != null && !d.getFullAddress().getFormattedAddress().isBlank())
            return d.getFullAddress().getFormattedAddress();
        String district = d.getDistrict();
        return (district == null || district.isBlank() || "—".equals(district)) ? "—" : district;
    }

    /** Closes the request selected in the recipient's own-request list. */
    private void closeSelectedRequest() {
        reloadIdentity();
        String selected = myReqList.getSelectedValue();
        BloodRequest req = selected == null ? null : myReqById.get(selected);
        if (req == null) {
            ThemeKits.error(this, "Select one of your open requests first.");
            return;
        }
        for (BloodRequest fresh : Store.getRequests()) {
            if (fresh.getId().equals(req.getId())) { req = fresh; break; }
        }
        String err = Store.closeRequest(req, me);
        if (err != null) { ThemeKits.error(this, err); return; }
        refreshRequests();
        ThemeKits.info(this, req.getId() + " closed — donors will no longer see it.");
    }

    // ---------- request tab ----------

    private JPanel requestTab() {
        String[] labels = new String[]{"Select Blood Group", "O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};
        JComboBox<String> group = Theme.comboBox(labels);
        group.setSelectedIndex(0);

        SpinnerNumberModel bagsModel = new SpinnerNumberModel(1, 1, 10, 1);
        JSpinner bags = new JSpinner(bagsModel);
        bags.setFont(Theme.sans(Font.PLAIN, 14));
        bags.setPreferredSize(new Dimension(300, 42));
        bags.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        AddressSelectorPanel addressSelector = new AddressSelectorPanel(true, "Hospital / Clinic Name");

        JCheckBox urgent = new JCheckBox("Urgent (Critical / Emergency requirement)");
        urgent.setFont(Theme.sans(Font.BOLD, 14));
        urgent.setBackground(Theme.SURFACE);
        urgent.setForeground(Theme.ACCENT);
        JButton submit = Theme.button("Broadcast Request", true);
        submit.setPreferredSize(new Dimension(240, 46));

        submit.addActionListener(e -> {
            try {
                reloadIdentity();
                if (group.getSelectedIndex() <= 0) {
                    ThemeKits.error(this, "Please select a valid blood group.");
                    return;
                }

                redgrid.model.location.Address addr = addressSelector.getSelectedAddress();
                if (addr.getDistrict().isEmpty()) {
                    ThemeKits.error(this, "Please select a district.");
                    return;
                }
                if (addr.getUpazila().isEmpty()) {
                    ThemeKits.error(this, "Please select an upazila / thana.");
                    return;
                }
                if (addr.getHospitalOrDetail().isEmpty()) {
                    ThemeKits.error(this, "Please enter the hospital or clinic name.");
                    return;
                }

                BloodGroup bg = BloodGroup.fromLabel((String) group.getSelectedItem());
                int n = (Integer) bags.getValue();
                redgrid.model.location.District d = addressSelector.getSelectedDistrict();
                GeoPoint geo = (d != null && d.getLat() != 0) ? new GeoPoint(d.getLat(), d.getLon()) : me.getLocation();

                BloodRequest req = Store.createRequest(me, bg, n, addr, geo, urgent.isSelected());
                int matched = req.alertedCount();
                ThemeKits.info(this, "Request " + req.getId() + " broadcasted successfully!\nAlerted "
                        + matched + " eligible donor" + (matched == 1 ? "" : "s")
                        + " in " + addr.getDistrict() + ".");
                refreshRequests();
            } catch (Throwable t) {
                // Never fail silently: surface the real reason to the user.
                t.printStackTrace();
                ThemeKits.error(this, "Could not broadcast the request.\n\n"
                        + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        });

        JPanel form = ThemeKits.card("Emergency Blood Request");
        form.add(Theme.label("Specify blood details and patient hospital location accurately.",
                Theme.sans(Font.PLAIN, 14), Theme.MUTED));
        form.add(Box.createVerticalStrut(18));
        ThemeKits.formRow(form, "Blood Group Needed *", group);
        ThemeKits.formRow(form, "Bags Required (1-10) *", bags);
        form.add(Box.createVerticalStrut(8));
        form.add(addressSelector);
        form.add(Box.createVerticalStrut(14));
        form.add(urgent);
        form.add(Box.createVerticalStrut(18));
        form.add(submit);

        JPanel body = Theme.panel(Theme.BG);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(28, 56, 36, 56));
        body.add(form);
        body.add(Box.createVerticalGlue());
        return wrapTab(body);
    }

    // ---------- profile tab ----------

    private JPanel profileTab() {
        JPanel container = Theme.panel(Theme.BG);
        CardLayout cardLayout = new CardLayout();
        container.setLayout(cardLayout);

        // --- PREVIEW MODE PANEL ---
        JPanel previewCard = ThemeKits.card("User Profile");

        // Identity Badge + Basic info row (BorderLayout keeps height tight in BoxLayout card)
        JPanel idRow = Theme.panel(Theme.SURFACE);
        idRow.setLayout(new BorderLayout(16, 0));
        idRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        idRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

        JLabel bloodBadge = Theme.label(myBloodGroup().label(), Theme.display(Font.BOLD, 32), Theme.ACCENT);
        idRow.add(bloodBadge, BorderLayout.WEST);

        JPanel nameBox = Theme.panel(Theme.SURFACE);
        nameBox.setLayout(new BoxLayout(nameBox, BoxLayout.Y_AXIS));
        nameBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        JLabel nameLabel = Theme.label(me.getName(), Theme.sans(Font.BOLD, 17), Theme.INK);
        JLabel metaLabel = Theme.label("ID: " + me.getId() + "  ·  " + me.getRole(), Theme.mono(12), Theme.DIM);
        nameBox.add(nameLabel);
        nameBox.add(Box.createVerticalStrut(2));
        nameBox.add(metaLabel);
        idRow.add(nameBox, BorderLayout.CENTER);

        previewCard.add(idRow);
        previewCard.add(Box.createVerticalStrut(20));

        // Details list
        JLabel pName = Theme.label("Full Name:  " + me.getName(), Theme.sans(Font.PLAIN, 14), Theme.INK);
        pName.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pPhone = Theme.label("Phone Number:  " + me.getPhone(), Theme.sans(Font.PLAIN, 14), Theme.INK);
        pPhone.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pBlood = Theme.label("Blood Group:  " + myBloodGroup().label(), Theme.sans(Font.PLAIN, 14), Theme.INK);
        pBlood.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pAddress = Theme.label(
            "Registered Location:  " + (me.getFullAddress() != null ? me.getFullAddress().toString() : "No location set yet"),
            Theme.sans(Font.PLAIN, 14), Theme.INK
        );
        pAddress.setAlignmentX(Component.LEFT_ALIGNMENT);
        final JLabel pStatus = Theme.label("", Theme.sans(Font.BOLD, 14), Theme.INK);
        pStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        final JLabel pDonorStatus = Theme.label("", Theme.sans(Font.PLAIN, 13), Theme.DIM);
        pDonorStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        updateProfileStatusLabels(pStatus, pDonorStatus);

        previewCard.add(pName);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pPhone);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pBlood);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pAddress);
        previewCard.add(Box.createVerticalStrut(10));
        previewCard.add(pStatus);
        previewCard.add(Box.createVerticalStrut(6));
        previewCard.add(pDonorStatus);
        previewCard.add(Box.createVerticalStrut(22));

        JButton editBtn = Theme.button("Edit Profile", true);
        editBtn.setPreferredSize(new Dimension(140, 42));
        editBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewCard.add(editBtn);

        JPanel previewBody = Theme.panel(Theme.BG);
        previewBody.setLayout(new BoxLayout(previewBody, BoxLayout.Y_AXIS));
        previewBody.setBorder(BorderFactory.createEmptyBorder(28, 56, 36, 56));
        previewBody.add(previewCard);
        previewBody.add(Box.createVerticalGlue());

        // --- EDIT MODE PANEL ---
        JPanel editCard = ThemeKits.card("Edit Profile");
        editCard.add(Theme.label("Update your personal details and location.", Theme.sans(Font.PLAIN, 13), Theme.MUTED));
        editCard.add(Box.createVerticalStrut(16));

        JTextField nameField = Theme.textField();
        nameField.setText(me.getName());

        JTextField phoneField = Theme.textField();
        phoneField.setText(me.getPhone());

        String[] groups = new String[]{"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};
        JComboBox<String> bloodCombo = Theme.comboBox(groups);
        bloodCombo.setSelectedItem(myBloodGroup().label());

        ThemeKits.formRow(editCard, "Full Name *", nameField);
        ThemeKits.formRow(editCard, "Phone Number *", phoneField);
        ThemeKits.formRow(editCard, "Blood Group *", bloodCombo);

        // Donor opt-in checkbox — donors only
        final JCheckBox donorToggle = donor != null
            ? new JCheckBox("Available as Donor — receive emergency blood requests near me")
            : null;
        if (donorToggle != null) {
            donorToggle.setFont(Theme.sans(Font.BOLD, 13));
            donorToggle.setBackground(Theme.SURFACE);
            donorToggle.setForeground(Theme.INK);
            donorToggle.setAlignmentX(Component.LEFT_ALIGNMENT);
            donorToggle.setSelected(donor.isAvailableAsDonor());
            editCard.add(Box.createVerticalStrut(8));
            editCard.add(donorToggle);
        }

        editCard.add(Box.createVerticalStrut(6));
        AddressSelectorPanel addressSelector = new AddressSelectorPanel(false);
        editCard.add(addressSelector);
        editCard.add(Box.createVerticalStrut(20));

        JButton saveBtn = Theme.button("Save Changes", true);
        saveBtn.setPreferredSize(new Dimension(150, 42));

        JButton cancelBtn = Theme.button("Cancel", false);
        cancelBtn.setPreferredSize(new Dimension(120, 42));

        JPanel btnRow = Theme.panel(Theme.SURFACE);
        btnRow.setLayout(new FlowLayout(FlowLayout.LEFT, 12, 0));
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRow.add(saveBtn);
        btnRow.add(cancelBtn);
        editCard.add(btnRow);

        JPanel editBody = Theme.panel(Theme.BG);
        editBody.setLayout(new BoxLayout(editBody, BoxLayout.Y_AXIS));
        editBody.setBorder(BorderFactory.createEmptyBorder(28, 56, 36, 56));
        editBody.add(editCard);
        editBody.add(Box.createVerticalGlue());

        // Switch to Edit Mode
        editBtn.addActionListener(e -> {
            reloadIdentity();
            nameField.setText(me.getName());
            phoneField.setText(me.getPhone());
            bloodCombo.setSelectedItem(myBloodGroup().label());
            if (donorToggle != null) donorToggle.setSelected(donor.isAvailableAsDonor());
            if (me.getFullAddress() != null) addressSelector.setSelectedAddress(me.getFullAddress());
            cardLayout.show(container, "edit");
        });

        // Cancel
        cancelBtn.addActionListener(e -> cardLayout.show(container, "preview"));

        // Save
        saveBtn.addActionListener(e -> {
            reloadIdentity();
            String newName = nameField.getText().trim();
            String newPhone = phoneField.getText().trim();
            if (newName.isEmpty()) {
                ThemeKits.error(this, "Name cannot be empty.");
                return;
            }
            if (!newPhone.matches("^01[3-9]\\d{8}$")) {
                ThemeKits.error(this, "Phone must be a valid 11-digit Bangladeshi number (e.g. 01712345678).");
                return;
            }
            if (Store.phoneTakenByOther(newPhone, me.getId())) {
                ThemeKits.error(this, "This phone number is already registered to another account.");
                return;
            }

            BloodGroup newBg = BloodGroup.fromLabel((String) bloodCombo.getSelectedItem());
            me.setName(newName);
            me.setPhone(newPhone);
            setMyBloodGroup(newBg);
            if (donorToggle != null) donor.setAvailableAsDonor(donorToggle.isSelected());

            redgrid.model.location.Address addr = addressSelector.getSelectedAddress();
            if (addr != null && !addr.getDistrict().isEmpty()) {
                me.setDistrict(addr.getDistrict());
                me.setFullAddress(addr);
                redgrid.model.location.District d = addressSelector.getSelectedDistrict();
                if (d != null && d.getLat() != 0) {
                    me.setLocation(new GeoPoint(d.getLat(), d.getLon()));
                }
            }

            Store.saveUsers();
            if (donor != null) Store.syncAlertsFor(donor);
            refreshStatus();
            refreshAlerts();

            // Update preview labels
            nameLabel.setText(me.getName());
            metaLabel.setText("ID: " + me.getId() + "  ·  " + me.getRole());
            bloodBadge.setText(myBloodGroup().label());
            pName.setText("Full Name:  " + me.getName());
            pPhone.setText("Phone Number:  " + me.getPhone());
            pBlood.setText("Blood Group:  " + myBloodGroup().label());
            pAddress.setText("Registered Location:  " + (me.getFullAddress() != null ? me.getFullAddress().toString() : "No location set yet"));
            updateProfileStatusLabels(pStatus, pDonorStatus);

            ThemeKits.info(this, "Profile updated successfully!");
            cardLayout.show(container, "preview");
        });

        container.add(previewBody, "preview");
        container.add(editBody, "edit");
        cardLayout.show(container, "preview");

        return wrapTab(container);
    }

    private JPanel wrapTab(JComponent inner) {
        JScrollPane scroll = new JScrollPane();
        ScrollablePanel view = new ScrollablePanel(new BorderLayout());
        view.setBackground(Theme.BG);
        view.add(inner, BorderLayout.CENTER);
        scroll.setViewportView(view);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.BG);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        Theme.hideVerticalScroll(scroll);

        JPanel wrap = Theme.panel(Theme.BG);
        wrap.setLayout(new BorderLayout());
        wrap.add(scroll, BorderLayout.CENTER);
        return wrap;
    }

    /**
     * Lets the tab content shrink to the viewport width instead of keeping its
     * wide preferred size (which clipped the right side on small windows) while
     * still growing tall enough to scroll vertically.
     */
    private static final class ScrollablePanel extends JPanel implements Scrollable {
        ScrollablePanel(LayoutManager layout) { super(layout); }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) { return visibleRect.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // ---------- selection cleanup ----------

    /**
     * Clears list selection when the user clicks anywhere outside a list, and
     * also when they click a list's empty area, so a highlighted row never
     * lingers after the interaction is over.
     */
    private void installDeselectOnBlank(Component c) {
        if (c instanceof JList<?> list) {
            list.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    int idx = list.locationToIndex(e.getPoint());
                    Rectangle bounds = idx >= 0 ? list.getCellBounds(idx, idx) : null;
                    if (bounds == null || !bounds.contains(e.getPoint())) list.clearSelection();
                }
            });
            return;
        }
        if (c instanceof AbstractButton || c instanceof JComboBox
                || c instanceof javax.swing.text.JTextComponent) return;
        c.addMouseListener(blankClickDeselect);
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) installDeselectOnBlank(child);
        }
    }

    private final MouseAdapter blankClickDeselect = new MouseAdapter() {
        @Override public void mousePressed(MouseEvent e) {
            pendingList.clearSelection();
            myReqList.clearSelection();
            historyList.clearSelection();
        }
    };

    // ---------- alerts ----------

    /** Rebuilds the in-app pending alert list (no pop-ups). */
    public void refreshAlerts() {
        reloadIdentity();
        String selected = pendingList.getSelectedValue();
        String selectedId = selected == null ? null : selected.split("  ")[0];

        pendingModel.clear();
        pendingById.clear();
        if (donor == null) {
            statAlertCount.setText("0");
            return;
        }
        int alertCount = 0;
        for (BloodRequest req : Store.getRequests()) {
            if (req.getStatus() != BloodRequest.Status.OPEN) continue;
            if (req.responseOf(donor.getId()) != BloodRequest.Response.PENDING) continue;
            // Show matching requests even when alerts are off; accepting will
            // offer to enable them. A resting donor still cannot help.
            if (!donor.isEligible()) continue;
            if (!MatchingEngine.evaluateABO_Rh(donor.getBloodGroup(), req.getBloodGroup())) continue;
            if (!MatchingEngine.sameDistrict(donor, req)) continue;
            pendingById.put(req.getId(), req);
            alertCount++;
            pendingModel.addElement(String.format("%s  %s%s x%d  %s, %s  ·  %s",
                req.getId(), req.isUrgent() ? "URGENT " : "", req.getBloodGroup(),
                req.getBags(), req.getHospital(), req.getDistrict(),
                req.getRecipientName()));
        }
        statAlertCount.setText(String.valueOf(alertCount));
        if (pendingModel.isEmpty()) {
            pendingModel.addElement("No emergency alerts in your district right now.");
        } else if (selectedId != null) {
            for (int i = 0; i < pendingModel.size(); i++) {
                if (pendingModel.get(i).startsWith(selectedId + "  ")) {
                    pendingList.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private void actOnSelected(boolean accept) {
        reloadIdentity();
        if (donor == null) return;
        String id = pendingList.getSelectedValue();
        if (id == null) { ThemeKits.error(this, "Select an alert from the list first."); return; }
        BloodRequest req = pendingById.get(id.split("  ")[0]);
        if (req == null) return;
        for (BloodRequest fresh : Store.getRequests()) {
            if (fresh.getId().equals(req.getId())) { req = fresh; break; }
        }

        if (!accept) {
            String err = Store.setResponse(req, donor, BloodRequest.Response.DECLINED);
            if (err != null) { ThemeKits.error(this, err); return; }
            alertLog.add(0, String.format("DECLINED   %s  %s x%d  %s",
                req.getId(), req.getBloodGroup(), req.getBags(), req.getHospital()));
            refreshAlerts();
            ThemeKits.info(this, "Alert declined — you won't be prompted for this request again.");
            return;
        }

        if (!donor.isAvailableAsDonor()) {
            int enable = JOptionPane.showConfirmDialog(this,
                "Donor alerts are currently off. Enable them and accept this request?",
                "Enable donor alerts", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (enable != JOptionPane.YES_OPTION) return;
            donor.setAvailableAsDonor(true);
            Store.saveUsers();
            refreshStatus();
        }

        int confirm = JOptionPane.showConfirmDialog(this,
            "Confirm helping this request at " + req.getHospital() + ", " + req.getDistrict() + ".\n"
                + "The patient needs " + req.getBags() + " bag(s) of " + req.getBloodGroup() + ".\n"
                + "Your acceptance logs one donation and starts your 90-day rest period.",
            "Confirm donation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        String err = Store.setResponse(req, donor, BloodRequest.Response.ACCEPTED);
        if (err != null) {
            ThemeKits.error(this, err);
            refreshAlerts();
            refreshStatus();
            return;
        }
        alertLog.add(0, String.format("ACCEPTED   %s  %s x%d  %s",
            req.getId(), req.getBloodGroup(), req.getBags(), req.getHospital()));
        refreshAlerts();
        refreshStatus();
        refreshRequests();
        User patient = Store.findById(req.getRecipientId());
        String phone = patient != null ? patient.getPhone() : "—";
        String addr = req.getFullAddress() != null
            ? req.getFullAddress().getFormattedAddress()
            : req.getHospital() + ", " + req.getDistrict();
        ThemeKits.info(this, "Thank you — your acceptance is recorded.\n\n"
            + "Patient: " + req.getRecipientName() + "\n"
            + "Phone: " + phone + "\n"
            + "Place: " + addr + "\n\n"
            + "Call the patient's attendant to coordinate your arrival.");
    }
}
