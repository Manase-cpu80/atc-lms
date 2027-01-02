package tz.ac.atc.lms.web;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.quiz.QuestionType;
import tz.ac.atc.lms.quiz.QuizService;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
@RequestMapping("/instructor")
public class InstructorQuizController {
    private static final ZoneId EAST_AFRICA = ZoneId.of("Africa/Dar_es_Salaam");

    private final QuizService quizzes;
    private final CourseService courses;
    private final UserService users;

    public InstructorQuizController(QuizService quizzes, CourseService courses, UserService users) {
        this.quizzes = quizzes;
        this.courses = courses;
        this.users = users;
    }

    @GetMapping("/quizzes")
    String quizzes(Principal principal, Model model) {
        Instructor instructor = requireInstructor(principal);
        model.addAttribute("user", instructor);
        model.addAttribute("modules", courses.assignedModules(instructor));
        model.addAttribute("quizzes", quizzes.lecturerQuizzes(instructor));
        model.addAttribute("questionTypes", QuestionType.values());
        return "instructor-quizzes";
    }

    @PostMapping("/quizzes")
    String createQuiz(
            @RequestParam long courseId,
            @RequestParam String title,
            @RequestParam String opensAt,
            @RequestParam String dueAt,
            @RequestParam int durationMinutes,
            @RequestParam int attemptLimit,
            Principal principal) {
        quizzes.createQuiz(
                requireInstructor(principal),
                courseId,
                title,
                localTime(opensAt),
                localTime(dueAt),
                durationMinutes,
                attemptLimit);
        return "redirect:/instructor/quizzes";
    }

    @PostMapping("/quizzes/{quizId}/questions")
    String addQuestion(
            @PathVariable long quizId,
            @RequestParam QuestionType type,
            @RequestParam String prompt,
            @RequestParam BigDecimal points,
            @RequestParam(required = false) List<String> optionTexts,
            @RequestParam(required = false) List<Integer> correctPositions,
            @RequestParam(required = false) String expectedAnswer,
            Principal principal) {
        List<String> supplied = optionTexts == null ? List.of() : optionTexts;
        List<Integer> mappedCorrect = mapCorrectPositions(supplied, correctPositions);
        List<String> cleanOptions =
                supplied.stream().filter(value -> value != null && !value.isBlank()).toList();
        quizzes.addQuestion(
                requireInstructor(principal),
                quizId,
                type,
                prompt,
                points,
                cleanOptions,
                mappedCorrect,
                expectedAnswer);
        return "redirect:/instructor/quizzes";
    }

    @PostMapping("/quizzes/{quizId}/publish")
    String publish(@PathVariable long quizId, Principal principal) {
        quizzes.publish(requireInstructor(principal), quizId);
        return "redirect:/instructor/quizzes";
    }

    @GetMapping("/results")
    String results(@RequestParam(defaultValue = "0") int page, Principal principal, Model model) {
        Instructor instructor = requireInstructor(principal);
        var resultPage = quizzes.lecturerResults(instructor, page, 25);
        model.addAttribute("user", instructor);
        model.addAttribute("results", resultPage);
        return "instructor-results";
    }

    private Instructor requireInstructor(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Instructor instructor)
                || !instructor.isApproved()
                || !user.isEnabled())
            throw new AccessDeniedException("An approved lecturer account is required");
        return instructor;
    }

    private static java.time.Instant localTime(String value) {
        return LocalDateTime.parse(value).atZone(EAST_AFRICA).toInstant();
    }

    private static List<Integer> mapCorrectPositions(
            List<String> optionTexts, List<Integer> suppliedPositions) {
        if (optionTexts == null || suppliedPositions == null || suppliedPositions.isEmpty())
            return List.of();
        List<Integer> mapped = new ArrayList<>();
        int compactIndex = 0;
        for (int index = 0; index < optionTexts.size(); index++) {
            String option = optionTexts.get(index);
            if (option != null && !option.isBlank()) {
                if (suppliedPositions.contains(index)) mapped.add(compactIndex);
                compactIndex++;
            }
        }
        return mapped;
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    ModelAndView quizError(RuntimeException exception, Principal principal) {
        ModelAndView result = new ModelAndView("quiz-error");
        result.addObject("user", users.findByEmail(principal.getName()));
        result.addObject("message", exception.getMessage());
        result.setStatus(HttpStatus.BAD_REQUEST);
        return result;
    }
}
