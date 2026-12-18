package dao;

import dto.SubscriptionDto;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Functions 3.1 - 3.5 over the table subscription, plus the non-trivial
 * transactional function 4.1 renewSubscriptionAndActivateMember.
 *
 * For the plain CRUD functions the caller supplies the connection and owns the
 * transaction (auto-commit by default). Function 4.1 manages its own
 * transaction on the given connection: it disables auto-commit, locks the
 * member row with SELECT ... FOR UPDATE, and commits or rolls back as a whole.
 * The DAO closes only its own PreparedStatement/ResultSet, never the connection.
 */
public class SubscriptionDao {

    // ------------------------------------------------------------ column names

    private static final String COL_SUBSCRIPTION_ID = "subscription_id";
    private static final String COL_MEMBER_ID = "member_id";
    private static final String COL_PLAN_ID = "plan_id";
    private static final String COL_START_DATE = "start_date";
    private static final String COL_END_DATE = "end_date";
    private static final String COL_PAID_AMOUNT = "paid_amount";
    private static final String COL_PAYMENT_STATUS = "payment_status";

    /** Payment status written by the renewal transaction. */
    private static final String STATUS_PAID = "Paid";
    /** Member status written by the renewal transaction. */
    private static final String MEMBER_STATUS_ACTIVE = "Active";

    // ------------------------------------------------------------ SQL commands

    /** 3.1 Create subscription (also step 4 of function 4.1). */
    private static final String SQL_INSERT = """
            INSERT INTO subscription (member_id, plan_id, start_date, end_date,
                                      paid_amount, payment_status)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    /** 3.2 Subscription detail. */
    private static final String SQL_FIND_BY_ID = """
            SELECT subscription_id, member_id, plan_id, start_date, end_date,
                   paid_amount, payment_status
            FROM subscription
            WHERE subscription_id = ?
            """;

    /** 3.3 All subscriptions of one member, newest first. */
    private static final String SQL_FIND_BY_MEMBER_ID = """
            SELECT subscription_id, member_id, plan_id, start_date, end_date,
                   paid_amount, payment_status
            FROM subscription
            WHERE member_id = ?
            ORDER BY start_date DESC, subscription_id DESC
            """;

    /** 3.4 Change the payment status ('Paid', 'Pending' or 'Refunded' - CHECK). */
    private static final String SQL_UPDATE_PAYMENT_STATUS = """
            UPDATE subscription
            SET payment_status = ?
            WHERE subscription_id = ?
            """;

    /** 3.5 Delete subscription. */
    private static final String SQL_DELETE = """
            DELETE FROM subscription
            WHERE subscription_id = ?
            """;

    /** 4.1 step 2: lock the member row against concurrent modifications. */
    private static final String SQL_LOCK_MEMBER = """
            SELECT member_id
            FROM member
            WHERE member_id = ?
            FOR UPDATE
            """;

    /** 4.1 step 3: read the current validity period and list price of the plan. */
    private static final String SQL_LOAD_PLAN = """
            SELECT duration_days, price
            FROM membership_plan
            WHERE plan_id = ?
            """;

    /** 4.1 step 5: reactivate the member after the renewal. */
    private static final String SQL_ACTIVATE_MEMBER = """
            UPDATE member
            SET status = 'Active'
            WHERE member_id = ?
            """;

    // ------------------------------------------------------- CRUD 3.1 - 3.5

    /** 3.1 Create subscription. Returns the generated subscription_id. */
    public int insert(Connection connection, SubscriptionDto subscription) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, subscription.memberId());
            ps.setInt(2, subscription.planId());
            ps.setObject(3, subscription.startDate());
            ps.setObject(4, subscription.endDate());
            ps.setBigDecimal(5, subscription.paidAmount());
            ps.setString(6, subscription.paymentStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No generated ID");
                return keys.getInt(COL_SUBSCRIPTION_ID);
            }
        }
    }

    /** 3.2 Subscription detail, or Optional.empty() when it does not exist. */
    public Optional<SubscriptionDto> findById(Connection connection, int subscriptionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, subscriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /** 3.3 All subscriptions of one member (empty list when there are none). */
    public List<SubscriptionDto> findByMemberId(Connection connection, int memberId) throws SQLException {
        List<SubscriptionDto> subscriptions = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SQL_FIND_BY_MEMBER_ID)) {
            ps.setInt(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) subscriptions.add(map(rs));
            }
        }
        return subscriptions;
    }

    /**
     * 3.4 Change the payment status of a subscription.
     * The CHECK constraint rejects any value other than Paid/Pending/Refunded.
     * Returns false when the subscription does not exist.
     */
    public boolean updatePaymentStatus(Connection connection, int subscriptionId, String newStatus)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_UPDATE_PAYMENT_STATUS)) {
            ps.setString(1, newStatus);
            ps.setInt(2, subscriptionId);
            return ps.executeUpdate() == 1;
        }
    }

    /** 3.5 Delete a subscription. Returns false when it does not exist. */
    public boolean delete(Connection connection, int subscriptionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, subscriptionId);
            return ps.executeUpdate() == 1;
        }
    }

    // ------------------------------------------ 4.1 transactional renewal

    /**
     * 4.1 Renew a membership and reactivate the member, atomically.
     *
     * 1. Disables auto-commit to start a transaction.
     * 2. Locks the member row with SELECT ... FOR UPDATE so that two
     *    concurrent renewals of the same member are serialized; throws
     *    SQLException when the member does not exist.
     * 3. Reads the current duration_days and price of the plan; throws
     *    SQLException when the plan does not exist.
     * 4. Inserts the new subscription with start_date = today,
     *    end_date = start_date + duration_days, paid_amount = current price
     *    (historic data - later price changes do not alter this row) and
     *    payment_status = 'Paid'.
     * 5. Sets member.status = 'Active'.
     * 6. Commits on success; rolls back on any SQLException; restores the
     *    original auto-commit state in the finally block.
     *
     * @return the generated subscription_id of the new subscription
     * @throws SQLException when the member or the plan does not exist, or when
     *                      any statement fails (the transaction is rolled back)
     */
    public int renewSubscriptionAndActivateMember(Connection connection, int memberId, int planId)
            throws SQLException {
        boolean originalAutoCommit = connection.getAutoCommit();
        try {
            connection.setAutoCommit(false);                     // (1) begin transaction

            try (PreparedStatement ps = connection.prepareStatement(SQL_LOCK_MEMBER)) {   // (2) row lock
                ps.setInt(1, memberId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Member " + memberId + " does not exist - renewal aborted");
                    }
                }
            }

            int durationDays;
            BigDecimal currentPrice;
            try (PreparedStatement ps = connection.prepareStatement(SQL_LOAD_PLAN)) {     // (3)
                ps.setInt(1, planId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Membership plan " + planId + " does not exist - renewal aborted");
                    }
                    durationDays = rs.getInt("duration_days");
                    currentPrice = rs.getBigDecimal("price");
                }
            }

            LocalDate startDate = LocalDate.now();                                       // (4)
            int newSubscriptionId;
            try (PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, memberId);
                ps.setInt(2, planId);
                ps.setObject(3, startDate);
                ps.setObject(4, startDate.plusDays(durationDays));
                ps.setBigDecimal(5, currentPrice);          // historic paid_amount
                ps.setString(6, STATUS_PAID);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("No generated ID");
                    newSubscriptionId = keys.getInt(COL_SUBSCRIPTION_ID);
                }
            }

            try (PreparedStatement ps = connection.prepareStatement(SQL_ACTIVATE_MEMBER)) {  // (5)
                ps.setInt(1, memberId);
                ps.executeUpdate();
            }

            connection.commit();                                                          // (6)
            return newSubscriptionId;
        } catch (SQLException e) {
            connection.rollback();                                                        // (6)
            throw e;
        } finally {
            connection.setAutoCommit(originalAutoCommit);                                 // (6)
        }
    }

    private static SubscriptionDto map(ResultSet rs) throws SQLException {
        return new SubscriptionDto(rs.getInt(COL_SUBSCRIPTION_ID), rs.getInt(COL_MEMBER_ID),
                rs.getInt(COL_PLAN_ID),
                rs.getObject(COL_START_DATE, LocalDate.class),
                rs.getObject(COL_END_DATE, LocalDate.class),
                rs.getBigDecimal(COL_PAID_AMOUNT), rs.getString(COL_PAYMENT_STATUS));
    }
}
