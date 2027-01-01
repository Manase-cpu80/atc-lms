package tz.ac.atc.lms.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(
        name = "academic_references",
        indexes = {
            @Index(name = "ix_academic_reference_kind", columnList = "kind, archived, name"),
            @Index(
                    name = "ix_academic_reference_parent",
                    columnList = "kind, parent_name, archived")
        })
public class AcademicReference {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AcademicReferenceKind kind;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "parent_name", length = 150)
    private String parentName;

    @Column(length = 1)
    private String award;

    @Column(nullable = false)
    private boolean archived;

    protected AcademicReference() {}

    public AcademicReference(
            AcademicReferenceKind kind, String name, String parentName, String award) {
        this.kind = kind;
        this.name = name;
        this.parentName = parentName;
        this.award = award;
    }

    public void update(String name, String parentName, String award) {
        this.name = name;
        this.parentName = parentName;
        this.award = award;
    }

    public void archive() {
        archived = true;
    }

    public void restore() {
        archived = false;
    }

    public Long getId() {
        return id;
    }

    public AcademicReferenceKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public String getParentName() {
        return parentName;
    }

    public String getAward() {
        return award;
    }

    public boolean isArchived() {
        return archived;
    }
}
