package tz.ac.atc.lms.web;

import java.security.Principal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import tz.ac.atc.lms.quiz.QuizAttempt;
import tz.ac.atc.lms.quiz.QuizService;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
@RequestMapping("/student")
public class StudentQuizController {
    private final QuizService quizzes;
    private final UserService users;

    public StudentQuizController(QuizService quizzes, UserService users) {
        this.quizzes = quizzes;
        this.users = users;
    }

    @GetMapping("/quizzes")
    String quizzes(Principal principal, Model model) {
        Student student = requireStudent(principal);
        model.addAttribute("user", student);
        model.addAttribute("quizzes", quizzes.studentQuizzes(student));
        return "student-quizzes";
    }

    @GetMapping("/grades")
    String grades(Principal principal, Model model) {
        Student student = requireStudent(principal);
        model.addAttribute("user", student);
        model.addAttribute("results", quizzes.studentResults(student));
        return "student-grades";
    }

    @PostMapping("/quizzes/{quizId}/start")
    String start(@PathVariable long quizId, Principal principal) {
        QuizAttempt attempt = quizzes.startAttempt(requireStudent(principal), quizId);
        return "redirect:/student/quiz-attempts/" + attempt.getId();
    }

    @GetMapping("/quiz-attempts/{attemptId}")
    String attempt(@PathVariable long attemptId, Principal principal, Model model) {
        Student student = requireStudent(principal);
        var attempt = quizzes.attemptView(student, attemptId);
        model.addAttribute("user", student);
        model.addAttribute("attempt", attempt);
        return "student-quiz-attempt";
    }

    @PostMapping("/quiz-attempts/{attemptId}/submit")
    String submit(
            @PathVariable long attemptId,
            @RequestParam MultiValueMap<String, String> fields,
            Principal principal) {
        Map<Long, List<String>> responses = new HashMap<>();
        fields.forEach(
                (key, values) -> {
                    if (key.startsWith("answer__")) {
                        long questionId = Long.parseLong(key.substring("answer__".length()));
                        responses.put(questionId, new ArrayList<>(values));
                    }
                });
        quizzes.submit(requireStudent(principal), attemptId, responses);
        return "redirect:/student/quizzes";
    }

    private Student requireStudent(Principal principal) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof Student student) || !student.isEnabled())
            throw new AccessDeniedException("A student account is required");
        return student;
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
