package tz.ac.atc.lms.admin;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicReferenceRepository extends JpaRepository<AcademicReference, Long> {
    List<AcademicReference> findAllByKindOrderByNameAsc(AcademicReferenceKind kind);

    List<AcademicReference> findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind kind);

    List<AcademicReference> findAllByKindAndParentNameOrderByNameAsc(
            AcademicReferenceKind kind, String parentName);

    List<AcademicReference> findAllByKindAndParentNameAndArchivedFalseOrderByNameAsc(
            AcademicReferenceKind kind, String parentName);

    Optional<AcademicReference> findByKindAndNameAndParentNameAndAward(
            AcademicReferenceKind kind, String name, String parentName, String award);
}
