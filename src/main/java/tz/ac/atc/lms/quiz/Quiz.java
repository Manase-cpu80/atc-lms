package tz.ac.atc.lms.quiz;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import tz.ac.atc.lms.course.Course;

@Entity
@Table(name = "quizzes")
public class Quiz {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "opens_at", nullable = false)
    private Instant opensAt;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "attempt_limit", nullable = false)
    private int attemptLimit;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Question> questions = new ArrayList<>();

    protected Quiz() {}

    public Quiz(
            Course course,
            String title,
            Instant opensAt,
            Instant dueAt,
            int durationMinutes,
            int attemptLimit,
            Instant createdAt) {
        this.course = course;
        this.title = title;
        this.opensAt = opensAt;
        this.dueAt = dueAt;
        this.durationMinutes = durationMinutes;
        this.attemptLimit = attemptLimit;
        this.createdAt = createdAt;
    }

    void addQuestion(Question question) {
        question.attachTo(this);
        questions.add(question);
    }

    void publish() {
        published = true;
    }

    public Long getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public String getTitle() {
        return title;
    }

    public Instant getOpensAt() {
        return opensAt;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public int getAttemptLimit() {
        return attemptLimit;
    }

    public boolean isPublished() {
        return published;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Question> getQuestions() {
        return Collections.unmodifiableList(questions);
    }
}
