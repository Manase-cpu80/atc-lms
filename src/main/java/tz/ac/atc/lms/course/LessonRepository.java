package tz.ac.atc.lms.course;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonRepository extends JpaRepository<Lesson, Long> {
    @org.springframework.data.jpa.repository.Query(
            value =
                    "select coalesce(sum(octet_length(pdf_data)), 0) from lessons where pdf_data is not null",
            nativeQuery = true)
    long pdfStorageBytes();

    @org.springframework.data.jpa.repository.Query(
            "select count(l) from Lesson l where l.published = true or l.published is null")
    long countPublishedLessons();

    Page<Lesson> findByPublishedTrueAndPublishedAtIsNotNullOrderByPublishedAtDescIdDesc(
            Pageable pageable);
}
