package dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One row of the table subscription (one membership purchase or renewal).
 * subscriptionId is null for a subscription that has not been inserted yet.
 * paidAmount is the price actually paid at the time of purchase (historic data:
 * later price changes of the plan never alter this value).
 * paymentStatus is one of 'Paid', 'Pending', 'Refunded' (CHECK constraint).
 * Immutable data carrier - no JDBC types, no JDBC imports.
 */
public record SubscriptionDto(Integer subscriptionId, int memberId, int planId,
                              LocalDate startDate, LocalDate endDate,
                              BigDecimal paidAmount, String paymentStatus) {

    public SubscriptionDto withSubscriptionId(int id) {
        return new SubscriptionDto(id, memberId, planId, startDate, endDate,
                paidAmount, paymentStatus);
    }
}
