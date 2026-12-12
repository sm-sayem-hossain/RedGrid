package redgrid.service;

import redgrid.model.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * District-level matcher: ABO/Rh safety + 90-day cooldown + same district.
 * Finer locality (upazila / union / ward) is intentionally out of scope for now.
 */
public final class MatchingEngine {

    private MatchingEngine() {}

    /**
     * Returns every eligible, medically compatible donor in the request's
     * district, ordered by name then id. Same input always yields the same
     * ordering.
     */
    public static List<Donor> findDonors(BloodRequest req) {
        List<Donor> result = new ArrayList<>();
        for (Donor d : Store.donors()) {
            if (!d.isAvailableAsDonor()) continue;           // skip users who haven't opted in
            if (!evaluateABO_Rh(d.getBloodGroup(), req.getBloodGroup())) continue;
            if (!EligibilityValidator.check90Days(d)) continue;
            if (!sameDistrict(d, req)) continue;
            result.add(d);
        }
        result.sort(Comparator
            .comparing((Donor d) -> d.getName() == null ? "" : d.getName().toLowerCase())
            .thenComparing(User::getId));
        return result;
    }

    /** Pure ABO/Rh medical compatibility check. */
    public static boolean evaluateABO_Rh(BloodGroup donor, BloodGroup recipient) {
        return donor.canDonateTo(recipient);
    }

    /** Locality rule: a donor and a request must be in the same district. */
    public static boolean sameDistrict(Donor donor, BloodRequest req) {
        String donorDistrict = donor.getDistrict();
        String requestDistrict = req.getDistrict();
        return donorDistrict != null && requestDistrict != null
                && donorDistrict.equalsIgnoreCase(requestDistrict);
    }
}
