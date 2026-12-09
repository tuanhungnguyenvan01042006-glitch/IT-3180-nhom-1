package vn.bluemoon.resident.api;

/** A module introducing apartment references must register this guard and lock the apartment on linking. */
public interface ApartmentUsageGuard {
    boolean hasBlockingReferences(long apartmentId);
}
