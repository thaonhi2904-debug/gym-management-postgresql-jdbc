package dto;

import java.time.LocalDate;

/**
 * One row of the table member (one registered gym member).
 * memberId is null for a member that has not been inserted yet.
 * trainerId is nullable - null means the member has no personal trainer assigned
 * (column member.trainer_id, FK to personal_trainer with ON DELETE SET NULL).
 * status is one of 'Active', 'Frozen', 'Inactive' (CHECK constraint in the DDL).
 * Immutable data carrier - no JDBC types, no JDBC imports.
 */
public record MemberDto(Integer memberId, Integer trainerId,
                        String firstName, String lastName,
                        String email, String phone,
                        LocalDate dateOfBirth, LocalDate joinDate, String status) {

    public MemberDto withMemberId(int id) {
        return new MemberDto(id, trainerId, firstName, lastName, email, phone,
                dateOfBirth, joinDate, status);
    }
}
