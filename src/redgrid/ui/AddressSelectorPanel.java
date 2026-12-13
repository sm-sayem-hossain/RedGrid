package redgrid.ui;

import redgrid.model.location.Address;
import redgrid.model.location.District;
import redgrid.model.location.Postcode;
import redgrid.model.location.Union;
import redgrid.model.location.Upazila;
import redgrid.service.LocationDataManager;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Reusable cascading dropdown panel for selecting location:
 * District -> Upazila -> Union -> Postcode -> Hospital / Clinic.
 */
public class AddressSelectorPanel extends JPanel {

    private final JComboBox<Object> districtCombo = new JComboBox<>();
    private final JComboBox<Object> upazilaCombo = new JComboBox<>();
    private final JComboBox<Object> unionCombo = new JComboBox<>();
    private final JComboBox<Object> postcodeCombo = new JComboBox<>();
    private final JTextField hospitalField = Theme.textField();
    private final boolean showHospitalField;

    private static final String PLACEHOLDER_DISTRICT = "Select District";
    private static final String PLACEHOLDER_UPAZILA  = "Select Upazila / Thana";
    private static final String PLACEHOLDER_UNION    = "Select Union / Ward";
    private static final String PLACEHOLDER_POSTCODE = "Select Postcode";

    public AddressSelectorPanel(boolean showHospitalField, String hospitalLabelText) {
        this.showHospitalField = showHospitalField;

        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        setupComboBoxStyles();
        buildUI(hospitalLabelText != null ? hospitalLabelText : "Hospital / Clinic Name");
        initListeners();
        loadDistricts();
    }

    public AddressSelectorPanel(boolean showHospitalField) {
        this(showHospitalField, "Hospital / Clinic Name");
    }

    private void setupComboBoxStyles() {
        styleCombo(districtCombo);
        styleCombo(upazilaCombo);
        styleCombo(unionCombo);
        styleCombo(postcodeCombo);
    }

    private void styleCombo(JComboBox<?> box) {
        Theme.styleComboBox(box);
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private void buildUI(String hospitalLabelText) {
        add(createSectionLabel("District *"));
        add(Box.createVerticalStrut(6));
        add(districtCombo);
        add(Box.createVerticalStrut(14));

        add(createSectionLabel("Upazila / Thana *"));
        add(Box.createVerticalStrut(6));
        add(upazilaCombo);
        add(Box.createVerticalStrut(14));

        add(createSectionLabel("Union / Ward (Optional)"));
        add(Box.createVerticalStrut(6));
        add(unionCombo);
        add(Box.createVerticalStrut(14));

        add(createSectionLabel("Postcode (Optional)"));
        add(Box.createVerticalStrut(6));
        add(postcodeCombo);

        if (showHospitalField) {
            add(Box.createVerticalStrut(14));
            add(createSectionLabel(hospitalLabelText + " *"));
            add(Box.createVerticalStrut(6));
            hospitalField.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(hospitalField);
        }
    }

    private JLabel createSectionLabel(String text) {
        JLabel l = Theme.label(text, Theme.sans(Font.BOLD, 13), Theme.INK);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void initListeners() {
        districtCombo.addActionListener(e -> onDistrictSelected());
        upazilaCombo.addActionListener(e -> onUpazilaSelected());
    }

    private void loadDistricts() {
        districtCombo.removeAllItems();
        districtCombo.addItem(PLACEHOLDER_DISTRICT);
        List<District> list = LocationDataManager.getInstance().getDistricts();
        for (District d : list) {
            districtCombo.addItem(d);
        }
        districtCombo.setSelectedIndex(0);
        resetUpazilas();
    }

    private void resetUpazilas() {
        upazilaCombo.removeAllItems();
        upazilaCombo.addItem(PLACEHOLDER_UPAZILA);
        upazilaCombo.setSelectedIndex(0);
        resetUnions();
        resetPostcodes();
    }

    private void resetUnions() {
        unionCombo.removeAllItems();
        unionCombo.addItem(PLACEHOLDER_UNION);
        unionCombo.setSelectedIndex(0);
    }

    private void resetPostcodes() {
        postcodeCombo.removeAllItems();
        postcodeCombo.addItem(PLACEHOLDER_POSTCODE);
        postcodeCombo.setSelectedIndex(0);
    }

    private void onDistrictSelected() {
        Object item = districtCombo.getSelectedItem();
        resetUpazilas();

        if (item instanceof District selected) {
            List<Upazila> upazilas = LocationDataManager.getInstance().getUpazilas(selected.getId());
            for (Upazila u : upazilas) {
                upazilaCombo.addItem(u);
            }
            loadPostcodes(selected.getId(), null);
        }
    }

    private void onUpazilaSelected() {
        Object item = upazilaCombo.getSelectedItem();
        resetUnions();
        resetPostcodes();

        District selectedDistrict = getSelectedDistrict();
        String distId = selectedDistrict != null ? selectedDistrict.getId() : null;

        if (item instanceof Upazila selectedUpazila) {
            List<Union> unions = LocationDataManager.getInstance().getUnions(selectedUpazila.getId());
            for (Union u : unions) {
                unionCombo.addItem(u);
            }
            loadPostcodes(distId, selectedUpazila.getId());
        } else if (distId != null) {
            loadPostcodes(distId, null);
        }
    }

    private void loadPostcodes(String districtId, String upazilaId) {
        postcodeCombo.removeAllItems();
        postcodeCombo.addItem(PLACEHOLDER_POSTCODE);
        List<Postcode> list = LocationDataManager.getInstance().getPostcodes(districtId, upazilaId);
        for (Postcode p : list) {
            postcodeCombo.addItem(p);
        }
        postcodeCombo.setSelectedIndex(0);
    }

    /** Preselects a saved address (best effort by display name / postcode code). */
    public void setSelectedAddress(Address address) {
        if (address == null) return;
        selectByName(districtCombo, address.getDistrict());
        selectByName(upazilaCombo, address.getUpazila());
        selectByName(unionCombo, address.getUnion());
        selectPostcode(address.getPostcode());
        if (showHospitalField) hospitalField.setText(address.getHospitalOrDetail());
    }

    private void selectByName(JComboBox<Object> box, String name) {
        if (name == null || name.isBlank()) return;
        for (int i = 0; i < box.getItemCount(); i++) {
            Object item = box.getItemAt(i);
            if (item != null && item.toString().equals(name)) {
                box.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectPostcode(String code) {
        if (code == null || code.isBlank()) return;
        for (int i = 0; i < postcodeCombo.getItemCount(); i++) {
            Object item = postcodeCombo.getItemAt(i);
            if (item instanceof Postcode p && p.getCode().equals(code)) {
                postcodeCombo.setSelectedIndex(i);
                return;
            }
        }
    }

    // ---------- Public Getters ----------

    public Address getSelectedAddress() {
        District d = getSelectedDistrict();
        Upazila u = getSelectedUpazila();
        Union un = getSelectedUnion();
        Postcode pc = getSelectedPostcode();

        String distName = d != null ? d.getName() : "";
        String upName = u != null ? u.getName() : "";
        String unionName = un != null ? un.getName() : "";
        String pcCode = pc != null ? pc.getCode() : "";
        String detail = showHospitalField ? hospitalField.getText().trim() : "";

        return new Address(distName, upName, unionName, pcCode, detail);
    }

    public District getSelectedDistrict() {
        Object item = districtCombo.getSelectedItem();
        return (item instanceof District) ? (District) item : null;
    }

    public Upazila getSelectedUpazila() {
        Object item = upazilaCombo.getSelectedItem();
        return (item instanceof Upazila) ? (Upazila) item : null;
    }

    public Union getSelectedUnion() {
        Object item = unionCombo.getSelectedItem();
        return (item instanceof Union) ? (Union) item : null;
    }

    public Postcode getSelectedPostcode() {
        Object item = postcodeCombo.getSelectedItem();
        return (item instanceof Postcode) ? (Postcode) item : null;
    }

    public JTextField getHospitalField() {
        return hospitalField;
    }
}
