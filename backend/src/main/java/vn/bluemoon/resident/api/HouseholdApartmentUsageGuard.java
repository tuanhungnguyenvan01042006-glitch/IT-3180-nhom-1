package vn.bluemoon.resident.api;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.repository.HouseholdRepository;

@Component
@ConditionalOnProperty(name = "bluemoon.apartments.data-enabled", havingValue = "true")
public class HouseholdApartmentUsageGuard implements ApartmentUsageGuard {
    private final HouseholdRepository households;

    public HouseholdApartmentUsageGuard(HouseholdRepository households) {
        this.households = households;
    }

    @Override
    public boolean hasBlockingReferences(long apartmentId) {
        return households.existsByApartmentIdAndStatusIn(
                apartmentId, List.of(Household.Status.DRAFT, Household.Status.ACTIVE));
    }
}
