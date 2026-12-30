package tz.ac.atc.lms.course;

import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Student;

@Service
public class StudentProgressService {
    private final LessonCompletionRepository completions;
    private final StudentCurriculumService curriculum;

    public StudentProgressService(
            LessonCompletionRepository completions, StudentCurriculumService curriculum) {
        this.completions = completions;
        this.curriculum = curriculum;
    }

    @Transactional
    public void markComplete(Student student, long courseId, long lessonId) {
        Lesson lesson = curriculum.requireStudentLesson(student, courseId, lessonId);
        if (completions.findByStudentIdAndLessonId(student.getId(), lesson.getId()).isEmpty())
            completions.save(new LessonCompletion(student, lesson));
    }

    @Transactional(readOnly = true)
    public Set<Long> completedLessonIds(Student student) {
        return completions.findAllByStudentId(student.getId()).stream()
                .map(completion -> completion.getLesson().getId())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    public int completedCount(Student student, Course course) {
        Set<Long> completed = completedLessonIds(student);
        return (int)
                course.getModules().stream()
                        .flatMap(section -> section.getLessons().stream())
                        .filter(Lesson::isPublished)
                        .filter(lesson -> completed.contains(lesson.getId()))
                        .count();
    }
}
