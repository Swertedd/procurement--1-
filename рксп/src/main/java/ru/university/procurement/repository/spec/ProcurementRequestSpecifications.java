package ru.university.procurement.repository.spec;

import org.springframework.data.jpa.domain.Specification;

import ru.university.procurement.model.ProcurementRequest;
import ru.university.procurement.model.ProcurementStatus;

public class ProcurementRequestSpecifications {
    public static Specification<ProcurementRequest> withFilter(ProcurementStatus status) {
        return Specification.allOf(statusEquals(status));
    }

    private static Specification<ProcurementRequest> statusEquals(ProcurementStatus status) {
        return (root, query, cb) -> {
            if (status == null)
                return null;
            return cb.equal(root.get("status"), status);
        };
    }
}
