package vn.bluemoon.payment;

import java.time.LocalDate;
import java.util.List;

public record ContributionOptions(List<Campaign> campaigns, List<Household> households) {
    public record Campaign(String id, String name, LocalDate startsOn, LocalDate endsOn, String amountCollected) {}
    public record Household(String id, String code, String apartmentNumber) {}
}
