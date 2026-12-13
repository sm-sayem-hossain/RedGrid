package redgrid.service;

import redgrid.model.*;
import redgrid.persistence.FilePersistenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

/**
 * Central in-memory registry of every RedGrid entity, backed by the
 * FilePersistenceManager. The UI always reads from / mutates through here.
 */
public final class Store {

    // Copy-on-write lists: the alert dispatcher thread reads them while the
    // EDT adds users/requests, so iteration must never throw CME.
    private static final List<User> users = new CopyOnWriteArrayList<>();
    private static final List<BloodRequest> requests = new CopyOnWriteArrayList<>();
    private static final List<DonationRecord> records = new CopyOnWriteArrayList<>();

    private static int nextUserId = 1;
    private static int nextRequestId = 1;
    private static int nextRecordId = 1;

    private static final Pattern PHONE = Pattern.compile("^01[3-9]\\d{8}$");

    static {
        load();
        FilePersistenceManager.subscribe(Store::reload);
    }

    private Store() {}

    // ---------- boot ----------

    public static synchronized void reload() {
        List<User> loadedUsers = (List<User>) (List<?>) FilePersistenceManager.read("users.txt");
        List<BloodRequest> loadedReq = (List<BloodRequest>) (List<?>) FilePersistenceManager.read("requests.txt");
        List<DonationRecord> loadedRec = (List<DonationRecord>) (List<?>) FilePersistenceManager.read("records.txt");
        users.clear();
        users.addAll(loadedUsers);
        requests.clear();
        requests.addAll(loadedReq);
        records.clear();
        records.addAll(loadedRec);
        bumpCounters();
    }

    @SuppressWarnings("unchecked")
    private static void load() {
        List<User> loadedUsers = (List<User>) (List<?>) FilePersistenceManager.read("users.txt");
        users.addAll(loadedUsers);
        List<BloodRequest> loadedReq = (List<BloodRequest>) (List<?>) FilePersistenceManager.read("requests.txt");
        requests.addAll(loadedReq);
        List<DonationRecord> loadedRec = (List<DonationRecord>) (List<?>) FilePersistenceManager.read("records.txt");
        records.addAll(loadedRec);
        bumpCounters();
        if (users.stream().noneMatch(u -> u.getRole() == User.Role.ADMIN)) seedAdmin();
    }

    private static void bumpCounters() {
        nextUserId = maxSequence(users.stream().map(User::getId).toList(), "U-") + 1;
        nextRequestId = maxSequence(requests.stream().map(BloodRequest::getId).toList(), "RQ-") + 1;
        nextRecordId = maxSequence(records.stream().map(DonationRecord::getId).toList(), "DN-") + 1;
    }

    /** Highest numeric suffix among ids that start with {@code prefix} (0 when none). */
    private static int maxSequence(List<String> ids, String prefix) {
        int max = 0;
        for (String id : ids) {
            if (id == null || !id.startsWith(prefix)) continue;
            try {
                max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
            } catch (NumberFormatException ignored) {
                // malformed id — just skip it rather than crash the loader
            }
        }
        return max;
    }

    /** Built-in administrator so the admin console is reachable on first run. */
    private static void seedAdmin() {
        Admin a = new Admin("A-0001", "System Admin", "01700000000", "admin", "Dhaka");
        a.setLocation(new GeoPoint(23.7259, 90.3973));
        users.add(a);
        saveUsers();
    }

    // ---------- persistence ----------

    public static void saveUsers()    { FilePersistenceManager.write("users.txt", users); }
    public static void saveRequests() { FilePersistenceManager.write("requests.txt", requests); }
    public static void saveRecords()  { FilePersistenceManager.write("records.txt", records); }
    public static void saveAll()      { saveUsers(); saveRequests(); saveRecords(); }

    // ---------- users ----------

    public static List<User> getUsers()      { return Collections.unmodifiableList(users); }
    public static List<BloodRequest> getRequests() { return Collections.unmodifiableList(requests); }
    public static List<DonationRecord> getRecords() { return Collections.unmodifiableList(records); }

    public static List<Donor> donors() {
        List<Donor> list = new ArrayList<>();
        for (User u : users) if (u instanceof Donor d) list.add(d);
        return list;
    }

    public static Donor findDonor(String id) {
        for (User u : users) if (u.getId().equals(id) && u instanceof Donor d) return d;
        return null;
    }

    public static User findById(String id) {
        for (User u : users) if (u.getId().equals(id)) return u;
        return null;
    }

    /** Donors who accepted this request, in the order they responded. */
    public static List<Donor> acceptedDonors(BloodRequest req) {
        List<Donor> result = new ArrayList<>();
        for (String id : req.acceptedDonorIds()) {
            Donor d = findDonor(id);
            if (d != null) result.add(d);
        }
        return result;
    }

    // ---------- validation ----------

    /** Bangladeshi mobile pattern 01[3-9] + 8 digits. */
    public static boolean validPhone(String phone) {
        return phone != null && PHONE.matcher(phone).matches();
    }

    /** Registers a donor or recipient account (no location yet — set from the profile). */
    public static String registerUser(String name, String phone, String password,
                                      BloodGroup group, User.Role role) {
        String err = validate(name, phone, password);
        if (err != null) return err;
        if (phoneTaken(phone)) return "This phone number is already registered.";
        String id = nextId("U");
        User account = role == User.Role.RECIPIENT
                ? new Recipient(id, name.trim(), phone, password, "—", group)
                : new Donor(id, name.trim(), phone, password, "—", group);
        // New donors are available by default; they can still opt out in Profile.
        if (account instanceof Donor d) d.setAvailableAsDonor(true);
        users.add(account);
        saveUsers();
        return null;
    }

    private static String validate(String name, String phone, String password) {
        if (name == null || name.isBlank()) return "Name is required.";
        if (!validPhone(phone)) return "Phone must be a valid BD number (e.g. 01712345678).";
        if (password == null || password.length() < 4) return "Password must be at least 4 characters.";
        return null;
    }

    private static boolean phoneTaken(String phone) {
        return users.stream().anyMatch(u -> u.getPhone().equals(phone));
    }

    /** True when another account (not {@code ownerId}) already uses this phone. */
    public static boolean phoneTakenByOther(String phone, String ownerId) {
        return users.stream().anyMatch(u -> u.getPhone().equals(phone) && !u.getId().equals(ownerId));
    }

    private static String nextId(String prefix) {
        return String.format("%s-%04d", prefix, nextUserId++);
    }

    private static String nextRequestId() {
        return String.format("RQ-%04d", nextRequestId++);
    }

    private static String nextRecordId() {
        return String.format("DN-%04d", nextRecordId++);
    }

    // ---------- auth ----------

    /** True when an account with this id or phone exists (for a clearer login error). */
    public static boolean accountExists(String idOrPhone) {
        if (idOrPhone == null || idOrPhone.isBlank()) return false;
        for (User u : users) {
            if (u.getId().equalsIgnoreCase(idOrPhone) || u.getPhone().equals(idOrPhone)) return true;
        }
        return false;
    }

    /** Verifies credentials and returns the account, or null on failure. */
    public static User verifyCredentials(String idOrPhone, String password) {
        for (User u : users) {
            if ((u.getId().equalsIgnoreCase(idOrPhone) || u.getPhone().equals(idOrPhone))
                    && u.checkPassword(password)) {
                return u;
            }
        }
        return null;
    }

    // ---------- requests ----------

    /** Creates a request, runs the matching engine and seeds donor alerts. */
    public static BloodRequest createRequest(User requester, BloodGroup group, int bags,
                                             LocationCatalog.Place place, boolean urgent) {
        BloodRequest req = new BloodRequest(nextRequestId(), requester, group, bags,
                place.name(), place.district(), place.geo(), urgent);
        List<Donor> matches = MatchingEngine.findDonors(req);
        for (Donor d : matches) {
            if (d.getId().equals(requester.getId())) continue; // never alert the requester
            req.addAlertedDonor(d.getId());
        }
        requests.add(req);
        saveRequests();
        return req;
    }

    /** Creates a request with cascading address, runs matching engine and alerts donors. */
    public static BloodRequest createRequest(User requester, BloodGroup group, int bags,
                                             redgrid.model.location.Address addr,
                                             GeoPoint geo, boolean urgent) {
        String hospital = addr.getHospitalOrDetail().isEmpty() ? "Hospital" : addr.getHospitalOrDetail();
        BloodRequest req = new BloodRequest(nextRequestId(), requester, group, bags,
                hospital, addr.getDistrict(), geo, addr, urgent);
        List<Donor> matches = MatchingEngine.findDonors(req);
        for (Donor d : matches) {
            if (d.getId().equals(requester.getId())) continue;
            req.addAlertedDonor(d.getId());
        }
        requests.add(req);
        saveRequests();
        return req;
    }

    /** Lets a recipient close (cancel) their own open request. */
    public static String closeRequest(BloodRequest req, User byUser) {
        if (!req.getRecipientId().equals(byUser.getId()))
            return "You can only close your own requests.";
        if (req.getStatus() != BloodRequest.Status.OPEN)
            return "This request is already " + req.getStatus().name().toLowerCase() + ".";
        req.setStatus(BloodRequest.Status.CLOSED);
        saveRequests();
        return null;
    }

    /** Lets any administrator close an open request (stale or no longer needed). */
    public static String adminCloseRequest(BloodRequest req) {
        if (req.getStatus() != BloodRequest.Status.OPEN)
            return "This request is already " + req.getStatus().name().toLowerCase() + ".";
        req.setStatus(BloodRequest.Status.CLOSED);
        saveRequests();
        return null;
    }

    /** Removes a non-admin account from the registry. */
    public static String removeAccount(User target) {
        if (target instanceof Admin)
            return "Administrator accounts cannot be removed.";
        users.removeIf(u -> u.getId().equals(target.getId()));
        saveUsers();
        return null;
    }

    /**
     * Seeds alerts on every OPEN request for a donor who is only now eligible
     * for them — e.g. they opted in, set a location, or finished their rest
     * period after the request was created. Matching otherwise only runs once,
     * at request-creation time.
     */
    public static void syncAlertsFor(Donor donor) {
        if (!donor.isAvailableAsDonor()) return;
        boolean changed = false;
        for (BloodRequest req : requests) {
            if (req.getStatus() != BloodRequest.Status.OPEN) continue;
            if (req.getRecipientId().equals(donor.getId())) continue;
            if (!MatchingEngine.evaluateABO_Rh(donor.getBloodGroup(), req.getBloodGroup())) continue;
            if (!donor.isEligible()) continue;
            if (!MatchingEngine.sameDistrict(donor, req)) continue;
            if (!req.hasAlert(donor.getId())) {
                req.addAlertedDonor(donor.getId());
                changed = true;
            }
        }
        if (changed) saveRequests();
    }

    /**
     * Registers a donor's accept/decline decision. Returns a human-readable
     * error when the acceptance is not allowed (request closed, donor resting,
     * opted out, incompatible or already enough donors), or {@code null} on success.
     */
    public static String setResponse(BloodRequest req, Donor donor, BloodRequest.Response resp) {
        if (resp == BloodRequest.Response.ACCEPTED) {
            String err = validateAcceptance(req, donor);
            if (err != null) return err;
            req.recordResponse(donor.getId(), BloodRequest.Response.ACCEPTED);
            donor.recordDonationToday();
            records.add(new DonationRecord(nextRecordId(), donor, req));
            if (req.acceptedCount() >= req.getBags()) req.setStatus(BloodRequest.Status.FULFILLED);
            saveRecords();
            saveUsers();
            saveRequests();
            return null;
        }
        req.recordResponse(donor.getId(), resp);
        saveRequests();
        return null;
    }

    /** Guards every rule the UI relies on so an accept can never bypass them. */
    private static String validateAcceptance(BloodRequest req, Donor donor) {
        if (req.getStatus() != BloodRequest.Status.OPEN)
            return "This request is no longer accepting donors.";
        if (req.responseOf(donor.getId()) == BloodRequest.Response.ACCEPTED)
            return "You have already accepted this request.";
        if (!donor.isAvailableAsDonor())
            return "Enable 'Available as Donor' in your profile before accepting.";
        if (!donor.isEligible())
            return "You are resting (" + donor.daysUntilEligible() + " days left) and cannot donate yet.";
        if (!MatchingEngine.evaluateABO_Rh(donor.getBloodGroup(), req.getBloodGroup()))
            return "Your blood group is not compatible with this request.";
        if (req.acceptedCount() >= req.getBags())
            return "This request already has enough donors.";
        return null;
    }
}
