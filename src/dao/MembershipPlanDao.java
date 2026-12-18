package dao;

import dto.MembershipPlanDto;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Functions 1.1 - 1.5 over the table membership_plan (codebook of membership tiers).
 * The caller supplies the connection and owns the transaction (auto-commit by default);
 * the DAO closes only its own PreparedStatement/ResultSet and never the connection.
 */
public class MembershipPlanDao {

    // ------------------------------------------------------------ column names

    private static final String COL_PLAN_ID = "plan_id";
    private static final String COL_PLAN_NAME = "plan_name";
    private static final String COL_DURATION_DAYS = "duration_days";
    private static final String COL_PRICE = "price";
    private static final String COL_DESCRIPTION = "description";

    // ------------------------------------------------------------ SQL commands

    /** 1.1 Create membership plan. */
    private static final String SQL_INSERT = """
            INSERT INTO membership_plan (plan_name, duration_days, price, description)
            VALUES (?, ?, ?, ?)
            """;

    /** 1.3 Plan detail. */
    private static final String SQL_FIND_BY_ID = """
            SELECT plan_id, plan_name, duration_days, price, description
            FROM membership_plan
            WHERE plan_id = ?
            """;

    /** 1.2 List all plans. */
    private static final String SQL_FIND_ALL = """
            SELECT plan_id, plan_name, duration_days, price, description
            FROM membership_plan
            ORDER BY plan_id
            """;

    /** 1.4 Update plan: only the validity period and the current list price. */
    private static final String SQL_UPDATE = """
            UPDATE membership_plan
            SET duration_days = ?, price = ?
            WHERE plan_id = ?
            """;

    /**
     * 1.5 Delete plan. A plan that was already sold cannot be deleted, because
     * subscriptions keep the plan_id as a historic reference (ON DELETE RESTRICT);
     * PostgreSQL then throws an SQLException.
     */
    private static final String SQL_DELETE = """
            DELETE FROM membership_plan
            WHERE plan_id = ?
            """;

    // ----------------------------------------------------------------- methods

    /** 1.1 Create membership plan. Returns the generated plan_id. */
    public int insert(Connection connection, MembershipPlanDto plan) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, plan.planName());
            ps.setInt(2, plan.durationDays());
            ps.setBigDecimal(3, plan.price());
            ps.setString(4, plan.description());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No generated ID");
                return keys.getInt(COL_PLAN_ID);
            }
        }
    }

    /** 1.2 List all membership plans, sorted by plan_id. */
    public List<MembershipPlanDto> findAll(Connection connection) throws SQLException {
        List<MembershipPlanDto> plans = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) plans.add(map(rs));
        }
        return plans;
    }

    /** 1.3 Plan detail, or Optional.empty() when the plan does not exist. */
    public Optional<MembershipPlanDto> findById(Connection connection, int planId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, planId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /**
     * 1.4 Update the validity period (duration_days) and the current list price
     * of the given plan. Past subscriptions are not affected: they keep the
     * paid_amount that was stored when they were created.
     * Returns false when the plan does not exist.
     */
    public boolean update(Connection connection, MembershipPlanDto plan) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_UPDATE)) {
            ps.setInt(1, plan.durationDays());
            ps.setBigDecimal(2, plan.price());
            ps.setInt(3, plan.planId());
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * 1.5 Delete a membership plan.
     * Returns false when the plan does not exist; throws SQLException when the
     * plan still has subscriptions (historic reference, ON DELETE RESTRICT).
     */
    public boolean delete(Connection connection, int planId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, planId);
            return ps.executeUpdate() == 1;
        }
    }

    private static MembershipPlanDto map(ResultSet rs) throws SQLException {
        return new MembershipPlanDto(rs.getInt(COL_PLAN_ID), rs.getString(COL_PLAN_NAME),
                rs.getInt(COL_DURATION_DAYS), rs.getBigDecimal(COL_PRICE),
                rs.getString(COL_DESCRIPTION));
    }
}
