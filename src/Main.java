import dao.MemberDao;
import dao.MembershipPlanDao;
import dao.SubscriptionDao;
import dto.MemberDto;
import dto.MembershipPlanDto;
import dto.SubscriptionDto;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Sequential demo of the Gym Management System data layer.
 *
 * Requires the database gym_db with sql/schema.sql and sql/seed_dml.sql applied
 * (see README.md). The program:
 *   1.x demonstrates every MembershipPlanDao method,
 *   2.x demonstrates every MemberDao method (incl. the nullable trainer_id),
 *   3.x demonstrates every SubscriptionDao method,
 *   4.x demonstrates the transactional renewal - the COMMIT path (a Frozen
 *       member becomes Active and a new subscription stores the historic
 *       paid_amount) and the ROLLBACK path (invalid plan / invalid member),
 *   and finally deletes all created test records in reverse dependency order
 *   (subscription -> member -> membership_plan), so repeated runs are clean.
 *
 * Seed data used: personal_trainer with staff_id 2 (Tomáš Kučera, the first
 * trainer inserted by seed_dml.sql) is referenced by one demo member.
 */
public class Main {

    private static final MembershipPlanDao planDao = new MembershipPlanDao();
    private static final MemberDao memberDao = new MemberDao();
    private static final SubscriptionDao subscriptionDao = new SubscriptionDao();

    /** staff_id of the first personal trainer created by seed_dml.sql. */
    private static final int SEED_TRAINER_ID = 2;
    /** E-mail pattern and plan-name pattern that identify records created by this demo. */
    private static final String DEMO_EMAIL_PATTERN = "demo.%@example.com";
    private static final String DEMO_PLAN_PATTERN = "Demo %";
    /** An id that is guaranteed not to exist (identities are small). */
    private static final int MISSING_ID = 999_999;

    // Ids created during this run, needed by the cleanup phase.
    private static int dayPassPlanId;
    private static int monthPlusPlanId;
    private static int memberWithTrainerId;
    private static int memberNoTrainerId;
    private static int manualSubscriptionId;
    private static int renewSubscriptionId;

    public static void main(String[] args) throws Exception {
        System.out.println("Connecting to " + Database.describe());
        try (Connection connection = Database.connect()) {
            purgeLeftovers(connection);

            demoMembershipPlans(connection);   // 1.1 - 1.5
            demoMembers(connection);           // 2.1 - 2.5
            demoSubscriptions(connection);     // 3.1 - 3.5
            demoRenewTransaction(connection);  // 4.1 COMMIT + ROLLBACK

            cleanup(connection);
        }
    }

    // -------------------------------------------------- 1. membership_plan

    private static void demoMembershipPlans(Connection c) throws Exception {
        heading("1.1 Create membership plans (MembershipPlanDao.insert)");
        dayPassPlanId = planDao.insert(c, new MembershipPlanDto(null, "Demo Day Pass",
                1, new BigDecimal("99.00"), "Single-day trial entry."));
        monthPlusPlanId = planDao.insert(c, new MembershipPlanDto(null, "Demo Monthly Plus",
                45, new BigDecimal("890.00"), "Trial tier used only by this demo."));
        System.out.println("  Inserted 'Demo Day Pass'     with plan_id = " + dayPassPlanId);
        System.out.println("  Inserted 'Demo Monthly Plus' with plan_id = " + monthPlusPlanId);

        heading("1.2 List membership plans (MembershipPlanDao.findAll)");
        for (MembershipPlanDto p : planDao.findAll(c)) System.out.println("  " + format(p));

        heading("1.3 Membership plan detail (MembershipPlanDao.findById)");
        System.out.println("  plan_id " + dayPassPlanId + ": "
                + planDao.findById(c, dayPassPlanId).map(Main::format).orElse("not found"));
        System.out.println("  plan_id " + MISSING_ID + ": "
                + planDao.findById(c, MISSING_ID).map(Main::format).orElse("not found (Optional.empty)"));

        heading("1.4 Update duration and price (MembershipPlanDao.update)");
        boolean updated = planDao.update(c, new MembershipPlanDto(monthPlusPlanId, "Demo Monthly Plus",
                30, new BigDecimal("790.00"), "Trial tier used only by this demo."));
        System.out.println("  Shorten 'Demo Monthly Plus' 45 -> 30 days, 890.00 -> 790.00: " + updated);
        System.out.println("  -> " + planDao.findById(c, monthPlusPlanId).map(Main::format).orElse("not found"));
        System.out.println("  Update non-existing plan_id " + MISSING_ID + ": "
                + planDao.update(c, new MembershipPlanDto(MISSING_ID, "Ghost", 1, BigDecimal.ONE, null)));

        heading("1.5 Delete membership plan (MembershipPlanDao.delete)");
        int throwawayId = planDao.insert(c, new MembershipPlanDto(null, "Demo Throwaway Pass",
                7, new BigDecimal("250.00"), "Created only to be deleted."));
        System.out.println("  Delete 'Demo Throwaway Pass' (plan_id " + throwawayId + "): "
                + planDao.delete(c, throwawayId));
        System.out.println("  Delete non-existing plan_id " + MISSING_ID + ": " + planDao.delete(c, MISSING_ID));
    }

    // ----------------------------------------------------------- 2. member

    private static void demoMembers(Connection c) throws Exception {
        heading("2.1 Create members (MemberDao.insert)");
        memberWithTrainerId = memberDao.insert(c, new MemberDto(null, SEED_TRAINER_ID,
                "Tereza", "Poláková", "demo.tereza.polakova@example.com", "+420 777 000 111",
                LocalDate.of(1993, 5, 21), LocalDate.now(), "Frozen"));
        memberNoTrainerId = memberDao.insert(c, new MemberDto(null, null,
                "Štěpán", "Říha", "demo.stepan.riha@example.com", "+420 777 000 222",
                LocalDate.of(1987, 9, 8), LocalDate.now(), "Frozen"));
        System.out.println("  Inserted Tereza (trainer_id = " + SEED_TRAINER_ID + ", status Frozen)"
                + " with member_id = " + memberWithTrainerId);
        System.out.println("  Inserted Štěpán (trainer_id = null via setNull, status Frozen)"
                + " with member_id = " + memberNoTrainerId);

        heading("2.2 List members (MemberDao.findAll)");
        for (MemberDto m : memberDao.findAll(c)) System.out.println("  " + format(m));

        heading("2.3 Member detail (MemberDao.findById)");
        System.out.println("  member_id " + memberWithTrainerId + ": "
                + memberDao.findById(c, memberWithTrainerId).map(Main::format).orElse("not found"));
        System.out.println("  member_id " + memberNoTrainerId + ": "
                + memberDao.findById(c, memberNoTrainerId).map(Main::format).orElse("not found")
                + "   (trainer_id read back as null via getObject(..., Integer.class))");
        System.out.println("  member_id " + MISSING_ID + ": "
                + memberDao.findById(c, MISSING_ID).map(Main::format).orElse("not found (Optional.empty)"));

        heading("2.4 Update phone and status (MemberDao.update)");
        boolean updated = memberDao.update(c, new MemberDto(memberWithTrainerId, SEED_TRAINER_ID,
                "Tereza", "Poláková", "demo.tereza.polakova@example.com", "+420 777 999 000",
                LocalDate.of(1993, 5, 21), LocalDate.now(), "Frozen"));
        System.out.println("  Change Tereza's phone: " + updated + " -> "
                + memberDao.findById(c, memberWithTrainerId).map(Main::format).orElse("not found"));
        System.out.println("  Update non-existing member_id " + MISSING_ID + ": "
                + memberDao.update(c, new MemberDto(MISSING_ID, null, "Ghost", "User",
                        "ghost@example.com", "+420 000 000 000",
                        LocalDate.of(1990, 1, 1), LocalDate.now(), "Active")));

        heading("2.5 Delete member (MemberDao.delete)");
        int tempId = memberDao.insert(c, new MemberDto(null, null, "Temp", "User",
                "demo.temp.user@example.com", "+420 777 000 333",
                LocalDate.of(1996, 2, 29), LocalDate.now(), "Inactive"));
        System.out.println("  Delete temporary member (member_id " + tempId + "): " + memberDao.delete(c, tempId));
        System.out.println("  Delete non-existing member_id " + MISSING_ID + ": " + memberDao.delete(c, MISSING_ID));
    }

    // ------------------------------------------------------ 3. subscription

    private static void demoSubscriptions(Connection c) throws Exception {
        heading("3.1 Create subscription (SubscriptionDao.insert)");
        LocalDate today = LocalDate.now();
        manualSubscriptionId = subscriptionDao.insert(c, new SubscriptionDto(null,
                memberWithTrainerId, dayPassPlanId, today, today.plusDays(1),
                new BigDecimal("99.00"), "Pending"));
        System.out.println("  Inserted manual 'Pending' subscription with subscription_id = "
                + manualSubscriptionId);

        heading("3.2 Subscription detail (SubscriptionDao.findById)");
        System.out.println("  subscription_id " + manualSubscriptionId + ": "
                + subscriptionDao.findById(c, manualSubscriptionId).map(Main::format).orElse("not found"));
        System.out.println("  subscription_id " + MISSING_ID + ": "
                + subscriptionDao.findById(c, MISSING_ID).map(Main::format).orElse("not found (Optional.empty)"));

        heading("3.3 Subscriptions of a member (SubscriptionDao.findByMemberId)");
        List<SubscriptionDto> ofTereza = subscriptionDao.findByMemberId(c, memberWithTrainerId);
        System.out.println("  member_id " + memberWithTrainerId + " has " + ofTereza.size() + " subscription(s):");
        for (SubscriptionDto s : ofTereza) System.out.println("    " + format(s));
        System.out.println("  member_id " + MISSING_ID + " has "
                + subscriptionDao.findByMemberId(c, MISSING_ID).size() + " subscription(s) (empty list)");

        heading("3.4 Change payment status (SubscriptionDao.updatePaymentStatus)");
        System.out.println("  Set subscription " + manualSubscriptionId + " to 'Paid': "
                + subscriptionDao.updatePaymentStatus(c, manualSubscriptionId, "Paid"));
        System.out.println("  -> " + subscriptionDao.findById(c, manualSubscriptionId).map(Main::format).orElse("not found"));
        System.out.println("  Update non-existing subscription_id " + MISSING_ID + ": "
                + subscriptionDao.updatePaymentStatus(c, MISSING_ID, "Paid"));
        try {
            subscriptionDao.updatePaymentStatus(c, manualSubscriptionId, "Bogus");
        } catch (SQLException e) {
            System.out.println("  Status 'Bogus' rejected by the CHECK constraint: " + firstLine(e));
        }

        heading("3.5 Delete subscription (SubscriptionDao.delete)");
        int tempSubId = subscriptionDao.insert(c, new SubscriptionDto(null,
                memberWithTrainerId, dayPassPlanId, today, today.plusDays(1),
                new BigDecimal("99.00"), "Paid"));
        System.out.println("  Delete temporary subscription (subscription_id " + tempSubId + "): "
                + subscriptionDao.delete(c, tempSubId));
        System.out.println("  Delete non-existing subscription_id " + MISSING_ID + ": "
                + subscriptionDao.delete(c, MISSING_ID));
    }

    // ------------------------------------ 4.1 renewal: COMMIT and ROLLBACK

    private static void demoRenewTransaction(Connection c) throws Exception {
        heading("4.1 renewSubscriptionAndActivateMember - COMMIT path");
        MembershipPlanDto dayPass = planDao.findById(c, dayPassPlanId).orElseThrow();
        System.out.println("  Before: " + memberDao.findById(c, memberWithTrainerId).map(Main::format).orElseThrow());
        renewSubscriptionId = subscriptionDao.renewSubscriptionAndActivateMember(
                c, memberWithTrainerId, dayPassPlanId);
        System.out.println("  Transaction COMMITTED, new subscription_id = " + renewSubscriptionId);
        System.out.println("  After:  " + memberDao.findById(c, memberWithTrainerId).map(Main::format).orElseThrow());
        System.out.println("  New subscription (historic paid_amount = current plan price "
                + dayPass.price() + "):");
        System.out.println("    " + subscriptionDao.findById(c, renewSubscriptionId).map(Main::format).orElseThrow());

        heading("4.1 renewSubscriptionAndActivateMember - ROLLBACK path (invalid plan)");
        System.out.println("  Before: " + memberDao.findById(c, memberNoTrainerId).map(Main::format).orElseThrow());
        try {
            subscriptionDao.renewSubscriptionAndActivateMember(c, memberNoTrainerId, MISSING_ID);
            System.out.println("  ERROR: the renewal should have failed!");
        } catch (SQLException e) {
            System.out.println("  Transaction ROLLED BACK cleanly: " + firstLine(e));
        }
        System.out.println("  After:  " + memberDao.findById(c, memberNoTrainerId).map(Main::format).orElseThrow());
        System.out.println("  Subscriptions of member " + memberNoTrainerId + " after rollback: "
                + subscriptionDao.findByMemberId(c, memberNoTrainerId).size() + " (nothing was inserted)");

        heading("4.1 renewSubscriptionAndActivateMember - ROLLBACK path (invalid member)");
        try {
            subscriptionDao.renewSubscriptionAndActivateMember(c, MISSING_ID, dayPassPlanId);
            System.out.println("  ERROR: the renewal should have failed!");
        } catch (SQLException e) {
            System.out.println("  Transaction ROLLED BACK cleanly: " + firstLine(e));
        }
    }

    // -------------------------------------------------------------- cleanup

    private static void cleanup(Connection c) throws Exception {
        heading("Cleanup - delete test records in reverse dependency order");
        System.out.println("  1) subscription: delete " + renewSubscriptionId + " -> "
                + subscriptionDao.delete(c, renewSubscriptionId)
                + ", delete " + manualSubscriptionId + " -> "
                + subscriptionDao.delete(c, manualSubscriptionId));
        System.out.println("  2) member:       delete " + memberWithTrainerId + " -> "
                + memberDao.delete(c, memberWithTrainerId)
                + ", delete " + memberNoTrainerId + " -> "
                + memberDao.delete(c, memberNoTrainerId));
        System.out.println("  3) membership_plan: delete " + dayPassPlanId + " -> "
                + planDao.delete(c, dayPassPlanId)
                + ", delete " + monthPlusPlanId + " -> "
                + planDao.delete(c, monthPlusPlanId));
        System.out.println("  Database is back in the seeded state - the demo can be run again.");
    }

    // -------------------------------------------------------------- helpers

    /**
     * Removes demo records left behind by a previously crashed run, so that the
     * program is idempotent even after an interruption. Parameterized SQL, the
     * same delete order as the regular cleanup.
     */
    private static void purgeLeftovers(Connection c) throws SQLException {
        final String sqlSubscriptions = """
                DELETE FROM subscription
                WHERE member_id IN (SELECT member_id FROM member WHERE email LIKE ?)
                """;
        final String sqlMembers = """
                DELETE FROM member
                WHERE email LIKE ?
                """;
        final String sqlPlans = """
                DELETE FROM membership_plan
                WHERE plan_name LIKE ?
                """;
        int removed = 0;
        try (PreparedStatement ps = c.prepareStatement(sqlSubscriptions)) {
            ps.setString(1, DEMO_EMAIL_PATTERN);
            removed += ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement(sqlMembers)) {
            ps.setString(1, DEMO_EMAIL_PATTERN);
            removed += ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement(sqlPlans)) {
            ps.setString(1, DEMO_PLAN_PATTERN);
            removed += ps.executeUpdate();
        }
        if (removed > 0) {
            System.out.println("Purged " + removed + " leftover record(s) of an earlier interrupted run.");
        }
    }

    private static void heading(String text) {
        System.out.println();
        System.out.println("=== " + text);
    }

    private static String firstLine(SQLException e) {
        String message = e.getMessage();
        int newline = message.indexOf('\n');
        return newline >= 0 ? message.substring(0, newline) : message;
    }

    private static String format(MembershipPlanDto p) {
        return String.format("plan %d: %-18s %4d days, %9s  %s",
                p.planId(), p.planName(), p.durationDays(), p.price(),
                p.description() == null ? "" : p.description());
    }

    private static String format(MemberDto m) {
        return String.format("member %d: %-8s %-10s %-32s %-16s %-9s trainer %s",
                m.memberId(), m.firstName(), m.lastName(), m.email(), m.phone(), m.status(),
                m.trainerId() == null ? "-" : m.trainerId().toString());
    }

    private static String format(SubscriptionDto s) {
        return String.format("subscription %d: member %d, plan %d, %s -> %s, paid %9s, %s",
                s.subscriptionId(), s.memberId(), s.planId(),
                s.startDate(), s.endDate(), s.paidAmount(), s.paymentStatus());
    }
}
