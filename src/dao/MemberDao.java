package dao;

import dto.MemberDto;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Functions 2.1 - 2.5 over the table member.
 * The nullable column trainer_id is written with setNull and read with
 * getObject(..., Integer.class), so a member without a personal trainer is
 * represented by a null Integer in the DTO (never by 0).
 * The caller supplies the connection and owns the transaction; the DAO closes
 * only its own PreparedStatement/ResultSet and never the connection.
 */
public class MemberDao {

    // ------------------------------------------------------------ column names

    private static final String COL_MEMBER_ID = "member_id";
    private static final String COL_TRAINER_ID = "trainer_id";
    private static final String COL_FIRST_NAME = "first_name";
    private static final String COL_LAST_NAME = "last_name";
    private static final String COL_EMAIL = "email";
    private static final String COL_PHONE = "phone";
    private static final String COL_DATE_OF_BIRTH = "date_of_birth";
    private static final String COL_JOIN_DATE = "join_date";
    private static final String COL_STATUS = "status";

    // ------------------------------------------------------------ SQL commands

    /** 2.1 Create member. */
    private static final String SQL_INSERT = """
            INSERT INTO member (trainer_id, first_name, last_name, email, phone,
                                date_of_birth, join_date, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    /** 2.3 Member detail. */
    private static final String SQL_FIND_BY_ID = """
            SELECT member_id, trainer_id, first_name, last_name, email, phone,
                   date_of_birth, join_date, status
            FROM member
            WHERE member_id = ?
            """;

    /** 2.2 List all members. */
    private static final String SQL_FIND_ALL = """
            SELECT member_id, trainer_id, first_name, last_name, email, phone,
                   date_of_birth, join_date, status
            FROM member
            ORDER BY last_name, first_name, member_id
            """;

    /** 2.4 Update member: contact phone and membership status. */
    private static final String SQL_UPDATE = """
            UPDATE member
            SET phone = ?, status = ?
            WHERE member_id = ?
            """;

    /**
     * 2.5 Delete member. Only a member without subscriptions can be deleted:
     * the historic rows are protected by ON DELETE RESTRICT on
     * subscription.member_id, so PostgreSQL throws an SQLException otherwise.
     */
    private static final String SQL_DELETE = """
            DELETE FROM member
            WHERE member_id = ?
            """;

    // ----------------------------------------------------------------- methods

    /**
     * 2.1 Create member. Returns the generated member_id.
     * A null trainerId in the DTO is stored as SQL NULL via setNull.
     */
    public int insert(Connection connection, MemberDto member) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            if (member.trainerId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, member.trainerId());
            }
            ps.setString(2, member.firstName());
            ps.setString(3, member.lastName());
            ps.setString(4, member.email());
            ps.setString(5, member.phone());
            ps.setObject(6, member.dateOfBirth());
            ps.setObject(7, member.joinDate());
            ps.setString(8, member.status());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No generated ID");
                return keys.getInt(COL_MEMBER_ID);
            }
        }
    }

    /** 2.2 List all members, sorted by last name, first name and id. */
    public List<MemberDto> findAll(Connection connection) throws SQLException {
        List<MemberDto> members = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) members.add(map(rs));
        }
        return members;
    }

    /** 2.3 Member detail, or Optional.empty() when the member does not exist. */
    public Optional<MemberDto> findById(Connection connection, int memberId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /**
     * 2.4 Update the phone number and the membership status
     * ('Active', 'Frozen' or 'Inactive' - enforced by the CHECK constraint).
     * Returns false when the member does not exist.
     */
    public boolean update(Connection connection, MemberDto member) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, member.phone());
            ps.setString(2, member.status());
            ps.setInt(3, member.memberId());
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * 2.5 Delete a member who has no subscriptions; delete the member's
     * subscriptions first (they are historic records, ON DELETE RESTRICT).
     * Returns false when the member does not exist.
     */
    public boolean delete(Connection connection, int memberId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, memberId);
            return ps.executeUpdate() == 1;
        }
    }

    private static MemberDto map(ResultSet rs) throws SQLException {
        return new MemberDto(rs.getInt(COL_MEMBER_ID),
                rs.getObject(COL_TRAINER_ID, Integer.class),   // NULL-safe read of the nullable FK
                rs.getString(COL_FIRST_NAME), rs.getString(COL_LAST_NAME),
                rs.getString(COL_EMAIL), rs.getString(COL_PHONE),
                rs.getObject(COL_DATE_OF_BIRTH, java.time.LocalDate.class),
                rs.getObject(COL_JOIN_DATE, java.time.LocalDate.class),
                rs.getString(COL_STATUS));
    }
}
