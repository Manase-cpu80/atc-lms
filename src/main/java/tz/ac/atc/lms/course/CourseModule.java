package tz.ac.atc.lms.course;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "modules")
public class CourseModule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private int position;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @OneToMany(mappedBy = "module", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Lesson> lessons = new ArrayList<>();

    protected CourseModule() {}

    CourseModule(String title, int position, Course course) {
        this.title = title;
        this.position = position;
        this.course = course;
    }

    public Lesson addReadingLesson(String lessonTitle, String content) {
        Lesson lesson =
                new Lesson(
                        lessonTitle, LessonType.READING, content, null, lessons.size() + 1, this);
        lessons.add(lesson);
        return lesson;
    }

    public Lesson addVideoLesson(String lessonTitle, String videoUrl) {
        Lesson lesson =
                new Lesson(lessonTitle, LessonType.VIDEO, null, videoUrl, lessons.size() + 1, this);
        lessons.add(lesson);
        return lesson;
    }

    public Lesson addPdfLesson(String lessonTitle, String fileName, byte[] file) {
        Lesson lesson =
                new Lesson(lessonTitle, LessonType.PDF_NOTE, null, null, lessons.size() + 1, this);
        lesson.setPdf(fileName, file);
        lessons.add(lesson);
        return lesson;
    }

    public void rename(String title) {
        this.title = title;
    }

    public void removeLesson(Lesson lesson) {
        lessons.remove(lesson);
    }

    public boolean containsLesson(Lesson lesson) {
        return lessons.stream()
                .anyMatch(existing -> Objects.equals(existing.getId(), lesson.getId()));
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public int getPosition() {
        return position;
    }

    public Course getCourse() {
        return course;
    }

    public List<Lesson> getLessons() {
        return Collections.unmodifiableList(lessons);
    }
}
