package vn.bluemoon.resident.api;

/** Integration port. Sprint 1 must supply an adapter checking authenticated, active accounts and permissions. */
public interface ApartmentAccess {
    void requireRead();
    void requireWrite();
}
