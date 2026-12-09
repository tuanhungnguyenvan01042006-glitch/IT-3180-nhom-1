package vn.bluemoon.resident.repository;

import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.bluemoon.resident.entity.ResidentChange;

public interface ResidentChangeRepository extends JpaRepository<ResidentChange, Long>, JpaSpecificationExecutor<ResidentChange> {
    Optional<ResidentChange> findByCommandKey(String key);
    List<ResidentChange> findByOperationIdOrderById(String operationId);
}
