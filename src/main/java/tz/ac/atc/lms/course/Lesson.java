package tz.ac.atc.lms.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "lessons")
public class Lesson {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LessonType type;

    @Column(length = 4000)
    private String content;

    @Column(length = 500)
    private String videoUrl;

    @Column(length = 255)
    private String pdfFileName;

    @Column(columnDefinition = "bytea")
    private byte[] pdfData;

    private Boolean published;

    private Instant publishedAt;

    @Column(nullable = false)
    private int position;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id", nullable = false)
    private CourseModule module;

    protected Lesson() {}

    Lesson(
            String title,
            LessonType type,
            String content,
            String videoUrl,
            int position,
            CourseModule module) {
        this.title = title;
        this.type = type;
        this.content = content;
        this.videoUrl = videoUrl;
        this.position = position;
        this.module = module;
        this.published = false;
    }

    public void edit(
            LessonType type,
            String title,
            String content,
            String videoUrl,
            String pdfFileName,
            byte[] pdfData) {
        this.type = type;
        this.title = title;
        this.content = content;
        this.videoUrl = videoUrl;
        if (pdfData != null) {
            setPdf(pdfFileName, pdfData);
        } else if (this.type != LessonType.PDF_NOTE) {
            this.pdfFileName = null;
            this.pdfData = null;
        }
    }

    public void publish() {
        this.published = true;
        this.publishedAt = Instant.now();
    }

    public void unpublish() {
        this.published = false;
        this.publishedAt = null;
    }

    public void setPdf(String fileName, byte[] data) {
        this.pdfFileName = fileName;
        this.pdfData = data.clone();
    }

    void setType(LessonType type) {
        this.type = type;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public LessonType getType() {
        return type;
    }

    public String getContent() {
        return content;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public String getPdfFileName() {
        return pdfFileName;
    }

    public byte[] getPdfData() {
        return pdfData == null ? null : pdfData.clone();
    }

    public boolean isPublished() {
        return published == null || published;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public int getPosition() {
        return position;
    }

    public CourseModule getModule() {
        return module;
    }
}
