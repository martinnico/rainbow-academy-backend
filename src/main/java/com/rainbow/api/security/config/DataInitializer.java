package com.rainbow.api.security.config;

import com.rainbow.api.entity.Activity;
import com.rainbow.api.entity.ActivityType;
import com.rainbow.api.entity.Course;
import com.rainbow.api.entity.CourseLevel;
import com.rainbow.api.entity.Ebook;
import com.rainbow.api.entity.Lesson;
import com.rainbow.api.entity.Permission;
import com.rainbow.api.entity.QuizOption;
import com.rainbow.api.entity.QuizQuestion;
import com.rainbow.api.entity.Role;
import com.rainbow.api.entity.StudentProgress;
import com.rainbow.api.entity.StudentProgressStatus;
import com.rainbow.api.entity.Subscription;
import com.rainbow.api.entity.SubscriptionStatus;
import com.rainbow.api.entity.UserSec;
import com.rainbow.api.entity.WordSearchWord;
import com.rainbow.api.repository.ICourseRepository;
import com.rainbow.api.repository.IEbookRepository;
import com.rainbow.api.repository.IEbookPurchaseRepository;
import com.rainbow.api.repository.IActivityRepository;
import com.rainbow.api.repository.ILessonRepository;
import com.rainbow.api.repository.IPermissionRepository;
import com.rainbow.api.repository.IQuizOptionRepository;
import com.rainbow.api.repository.IQuizQuestionRepository;
import com.rainbow.api.repository.IRoleRepository;
import com.rainbow.api.repository.ISubscriptionRepository;
import com.rainbow.api.repository.IStudentProgressRepository;
import com.rainbow.api.repository.IUserRepository;
import com.rainbow.api.repository.IWordSearchWordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
@Transactional
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final IRoleRepository roleRepository;
    private final IPermissionRepository permissionRepository;
    private final IUserRepository userRepository;
    private final ICourseRepository courseRepository;
    private final ILessonRepository lessonRepository;
    private final IActivityRepository activityRepository;
    private final IWordSearchWordRepository wordSearchWordRepository;
    private final IQuizQuestionRepository quizQuestionRepository;
    private final IQuizOptionRepository quizOptionRepository;
    private final IEbookRepository ebookRepository;
    private final ISubscriptionRepository subscriptionRepository;
    private final IStudentProgressRepository studentProgressRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            IRoleRepository roleRepository,
            IPermissionRepository permissionRepository,
            IUserRepository userRepository,
            ICourseRepository courseRepository,
            ILessonRepository lessonRepository,
            IActivityRepository activityRepository,
            IWordSearchWordRepository wordSearchWordRepository,
            IQuizQuestionRepository quizQuestionRepository,
            IQuizOptionRepository quizOptionRepository,
            IEbookRepository ebookRepository,
            ISubscriptionRepository subscriptionRepository,
            IStudentProgressRepository studentProgressRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.lessonRepository = lessonRepository;
        this.activityRepository = activityRepository;
        this.wordSearchWordRepository = wordSearchWordRepository;
        this.quizQuestionRepository = quizQuestionRepository;
        this.quizOptionRepository = quizOptionRepository;
        this.ebookRepository = ebookRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.studentProgressRepository = studentProgressRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        Permission read = getOrCreatePermission("READ");
        Permission create = getOrCreatePermission("CREATE");
        Permission update = getOrCreatePermission("UPDATE");
        Permission delete = getOrCreatePermission("DELETE");

        Role teacherRole = getOrCreateRole("TEACHER", Set.of(read, create, update, delete));
        Role studentRole = getOrCreateRole("STUDENT", Set.of(read));

        getOrCreateUser("profesora@rainbow.com", "Admin1234!", "Profesora Rainbow", "30111222", teacherRole);
        getOrCreateUser("alumno@rainbow.com", "Alumno1234!", "Alumno Demo", "40123456", studentRole);

        ensureSeedCourses();
        ensureSeedEbooks();
        ensureStudentBeginnerEnrollment();

        log.info("DataInitializer: datos iniciales verificados/creados correctamente.");
    }

    private void ensureSeedCourses() {
        Course beginner = ensureCourseForLevel(
                CourseLevel.BEGINNER,
                "Inglés Principiante",
                BigDecimal.valueOf(15000),
                "Curso base para empezar a hablar inglés con confianza.",
                List.of("HELLO", "BOOK", "TEACHER", "SCHOOL", "FRIEND")
        );
        Course intermediate = ensureCourseForLevel(
                CourseLevel.INTERMEDIATE,
                "Inglés Intermedio",
                BigDecimal.valueOf(20000),
                "Curso para mejorar fluidez y uso práctico del idioma.",
                List.of("TRAVEL", "MEETING", "PLAN", "STUDY", "DISCUSS")
        );
        Course advanced = ensureCourseForLevel(
                CourseLevel.ADVANCED,
                "Inglés Avanzado",
                BigDecimal.valueOf(25000),
                "Curso avanzado para precisión, speaking y escenarios reales.",
                List.of("NEGOTIATE", "PERSUADE", "CONTRAST", "MANAGE", "ARTICULATE")
        );

    }

    private Course ensureCourseForLevel(CourseLevel level, String title, BigDecimal monthlyPrice, String description, List<String> wordPool) {
        Course course = courseRepository.findAll().stream()
                .filter(existing -> existing.getLevel() == level)
                .findFirst()
                .orElseGet(() -> courseRepository.save(Course.builder()
                        .title(title)
                        .description(description)
                        .level(level)
                        .monthlyPrice(monthlyPrice)
                        .active(true)
                        .build()));

        if (lessonRepository.findByCourseIdOrderByOrderIndexAsc(course.getId()).isEmpty()) {
            createDemoLessons(course, level, wordPool);
        }
        return course;
    }

    private void createDemoLessons(Course course, CourseLevel level, List<String> wordPool) {
        Lesson lesson1 = lessonRepository.save(Lesson.builder()
                .course(course)
                .orderIndex(1)
                .title(level == CourseLevel.BEGINNER ? "Saludos y presentaciones" :
                        level == CourseLevel.INTERMEDIATE ? "Situaciones cotidianas" : "Conversaciones profesionales")
                .videoUrl("https://example.com/videos/" + course.getLevel().name().toLowerCase() + "-lesson-1.mp4")
                .description("Lección inicial para practicar vocabulario y comprensión del nivel seleccionado.")
                .build());

        Activity wordActivity = activityRepository.save(Activity.builder()
                .lesson(lesson1)
                .type(ActivityType.WORD_SEARCH)
                .title(level == CourseLevel.BEGINNER ? "Sopa de letras de nivel inicial" :
                        level == CourseLevel.INTERMEDIATE ? "Sopa de letras intermedia" : "Sopa de letras avanzada")
                .minPassScore(100)
                .build());

        for (String word : wordPool) {
            wordSearchWordRepository.save(WordSearchWord.builder().activity(wordActivity).word(word).build());
        }

        Lesson lesson2 = lessonRepository.save(Lesson.builder()
                .course(course)
                .orderIndex(2)
                .title(level == CourseLevel.BEGINNER ? "Vocabulario básico" :
                        level == CourseLevel.INTERMEDIATE ? "Expresiones prácticas" : "Análisis y debate")
                .videoUrl("https://example.com/videos/" + course.getLevel().name().toLowerCase() + "-lesson-2.mp4")
                .description("Lección de práctica con preguntas y opciones para consolidar el aprendizaje.")
                .build());

        Activity quizActivity = activityRepository.save(Activity.builder()
                .lesson(lesson2)
                .type(ActivityType.QUIZ)
                .title(level == CourseLevel.BEGINNER ? "Quiz de vocabulario" :
                        level == CourseLevel.INTERMEDIATE ? "Quiz de expresiones" : "Quiz avanzado")
                .minPassScore(70)
                .build());

        QuizQuestion question1 = quizQuestionRepository.save(QuizQuestion.builder()
                .activity(quizActivity)
                .questionText(level == CourseLevel.BEGINNER ? "¿Cómo se dice 'hola' en inglés?" :
                        level == CourseLevel.INTERMEDIATE ? "¿Qué significa 'to plan' en español?" : "¿Qué es 'to articulate'?")
                .orderIndex(1)
                .build());

        quizOptionRepository.save(QuizOption.builder().question(question1).optionText(
                level == CourseLevel.BEGINNER ? "Hello" :
                        level == CourseLevel.INTERMEDIATE ? "Planificar" : "Articular").isCorrect(true).build());
        quizOptionRepository.save(QuizOption.builder().question(question1).optionText(
                level == CourseLevel.BEGINNER ? "Goodbye" :
                        level == CourseLevel.INTERMEDIATE ? "Estudiar" : "Querer").isCorrect(false).build());
        quizOptionRepository.save(QuizOption.builder().question(question1).optionText(
                level == CourseLevel.BEGINNER ? "Book" :
                        level == CourseLevel.INTERMEDIATE ? "Negociar" : "Acordar").isCorrect(false).build());

        QuizQuestion question2 = quizQuestionRepository.save(QuizQuestion.builder()
                .activity(quizActivity)
                .questionText(level == CourseLevel.BEGINNER ? "¿Qué significa 'teacher'?" :
                        level == CourseLevel.INTERMEDIATE ? "¿Qué palabra corresponde a 'reunión'?" : "¿Qué significa 'to negotiate'?")
                .orderIndex(2)
                .build());

        quizOptionRepository.save(QuizOption.builder().question(question2).optionText(
                level == CourseLevel.BEGINNER ? "Profesor/a" :
                        level == CourseLevel.INTERMEDIATE ? "Meeting" : "Negociar").isCorrect(true).build());
        quizOptionRepository.save(QuizOption.builder().question(question2).optionText(
                level == CourseLevel.BEGINNER ? "Mesa" :
                        level == CourseLevel.INTERMEDIATE ? "Teacher" : "Estudiar").isCorrect(false).build());
        quizOptionRepository.save(QuizOption.builder().question(question2).optionText(
                level == CourseLevel.BEGINNER ? "Libro" :
                        level == CourseLevel.INTERMEDIATE ? "Library" : "Escribir").isCorrect(false).build());
    }

    private void ensureSeedEbooks() {
        if (ebookRepository.count() != 0) {
            return;
        }

        ebookRepository.save(Ebook.builder()
                .title("Guía Práctica de Phrasal Verbs")
                .description("Material complementario con phrasal verbs para practicar y reforzar el vocabulario.")
                .price(BigDecimal.valueOf(8500))
                .filePath("/files/guia-phrasal-verbs.pdf")
                .coverUrl("https://example.com/covers/phrasal-verbs.jpg")
                .build());

        ebookRepository.save(Ebook.builder()
                .title("English for Travel - Workbook Interactivo")
                .description("Workbook interactivo para situaciones reales de viaje y comunicación práctica.")
                .price(BigDecimal.valueOf(9500))
                .filePath("/files/english-for-travel.pdf")
                .coverUrl("https://example.com/covers/travel-workbook.jpg")
                .build());
    }

    private void ensureStudentBeginnerEnrollment() {
        UserSec student = userRepository.findByUsername("alumno@rainbow.com")
                .orElseThrow(() -> new IllegalStateException("Usuario alumno no encontrado para la semilla"));

        Course beginner = courseRepository.findAll().stream()
                .filter(course -> course.getLevel() == CourseLevel.BEGINNER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Curso BEGINNER no encontrado para la suscripción de prueba"));

        boolean hasActiveSubscription = subscriptionRepository.findByStudentId(student.getId()).stream()
                .anyMatch(subscription -> subscription.getCourse().getId().equals(beginner.getId())
                        && subscription.getStatus() == SubscriptionStatus.ACTIVE);

        if (!hasActiveSubscription) {
            subscriptionRepository.save(Subscription.builder()
                    .student(student)
                    .course(beginner)
                    .status(SubscriptionStatus.ACTIVE)
                    .startDate(LocalDate.now())
                    .endDate(LocalDate.now().plusDays(30))
                    .amountPaid(beginner.getMonthlyPrice())
                    .build());
        }

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByOrderIndexAsc(beginner.getId());
        if (lessons.isEmpty()) {
            return;
        }

        for (int i = 0; i < lessons.size(); i++) {
            Lesson lesson = lessons.get(i);
            StudentProgressStatus status = i == 0 ? StudentProgressStatus.UNLOCKED : StudentProgressStatus.LOCKED;
            StudentProgress progress = studentProgressRepository.findByStudentIdAndLessonId(student.getId(), lesson.getId())
                    .orElseGet(() -> StudentProgress.builder()
                            .student(student)
                            .lesson(lesson)
                            .score(0)
                            .build());

            progress.setStatus(status);
            progress.setScore(0);
            studentProgressRepository.save(progress);
        }
    }

    private Permission getOrCreatePermission(String permissionName) {
        return permissionRepository.findByPermissionName(permissionName)
                .orElseGet(() -> permissionRepository.save(new Permission(null, permissionName)));
    }

    private Role getOrCreateRole(String roleName, Set<Permission> permissions) {
        Role role = roleRepository.findByRole(roleName)
                .orElseGet(() -> {
                    Role newRole = new Role();
                    newRole.setRole(roleName);
                    return newRole;
                });

        role.setPermissionsList(new HashSet<>(permissions));
        return roleRepository.save(role);
    }

    private UserSec getOrCreateUser(String username, String rawPassword, String fullName, String dni, Role role) {
        UserSec user = userRepository.findByUsername(username)
                .orElseGet(UserSec::new);

        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setFullName(fullName);
        user.setDni(dni);
        user.setLastLoginAt(LocalDateTime.now());
        user.setEmailVerified(true);
        user.setGraduated(false);
        user.setEnabled(true);
        user.setAccountNonExpired(true);
        user.setAccountNonLocked(true);
        user.setCredentialsNonExpired(true);
        user.setRolesList(new HashSet<>(Set.of(role)));

        return userRepository.save(user);
    }
}
