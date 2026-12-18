package dto;

import java.math.BigDecimal;

/**
 * One row of the table membership_plan (codebook of membership tiers).
 * planId is null for a plan that has not been inserted yet.
 * Immutable data carrier - no JDBC types, no JDBC imports.
 */
public record MembershipPlanDto(Integer planId, String planName,
                                int durationDays, BigDecimal price, String description) {

    public MembershipPlanDto withPlanId(int id) {
        return new MembershipPlanDto(id, planName, durationDays, price, description);
    }
}
