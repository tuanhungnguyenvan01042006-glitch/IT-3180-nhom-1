package vn.bluemoon.resident.api;

import java.util.Collection;
import java.util.Map;

/** Account module supplies the database-validated actor; never accepts client identity. */
public interface AuthenticatedActor {
    long requireId();
    Map<Long, String> displayNames(Collection<Long> ids);
}
