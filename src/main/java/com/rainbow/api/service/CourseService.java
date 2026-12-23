package com.rainbow.api.service;

import com.rainbow.api.dto.CourseRequestDTO;
import com.rainbow.api.dto.CourseRoadmapActivityDTO;
import com.rainbow.api.dto.CourseRoadmapLessonDTO;
import com.rainbow.api.dto.CourseResponseDTO;
import com.rainbow.api.entity.Activity;
import com.rainbow.api.entity.Course;
import com.rainbow.api.entity.Lesson;
import com.rainbow.api.entity.StudentProgress;
import com.rainbow.api.entity.StudentProgressStatus;
import com.rainbow.api.entity.SubscriptionStatus;
import com.rainbow.api.entity.UserSec;
import com.rainbow.api.exception.ResourceNotFoundException;
import com.rainbow.api.repository.IActivityRepository;
import com.rainbow.api.repository.ICourseRepository;
import com.rainbow.api.repository.ILessonRepository;
import com.rainbow.api.repository.IStudentProgressRepository;
import com.rainbow.api.repository.ISubscriptionRepository;
import com.rainbow.api.repository.IUserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class CourseService implements ICourseService {

    private final ICourseRepository courseRepository;
    private final ILessonRepository lessonRepository;
    private final IActivityRepository activityRepository;
    private final IStudentProgressRepository studentProgressRepository;
    private final IUserRepository userRepository;
    private final ISubscriptionRepository subscriptionRepository;
    private final ISubscriptionService subscriptionService;
    private final ILessonService lessonService;

    public CourseService(ICourseRepository courseRepository,
                         ILessonRepository lessonRepository,
                         IActivityRepository activityRepository,
                         IStudentProgressRepository studentProgressRepository,
                         IUserRepository userRepository,
                         ISubscriptionRepository subscriptionRepository,
                         ISubscriptionService subscriptionService,
                         ILessonService lessonService) {
        this.courseRepository = courseRepository;
        this.lessonRepository = lessonRepository;
        this.activityRepository = activityRepository;
        this.studentProgressRepository = studentProgressRepository;
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionService = subscriptionService;
        this.lessonService = lessonService;
    }

    @Override
    public List<CourseResponseDTO> findAll() {
        return courseRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    public CourseResponseDTO findById(Long id) {
        return toResponse(findCourseByIdOrThrow(id));
    }

    @Override
    public CourseResponseDTO create(CourseRequestDTO requestDTO) {
        Course course = new Course();
        applyRequest(course, requestDTO);
        return toResponse(courseRepository.save(course));
    }

    @Override
    public CourseResponseDTO update(Long id, CourseRequestDTO requestDTO) {
        Course course = findCourseByIdOrThrow(id);
        applyRequest(course, requestDTO);
        return toResponse(courseRepository.save(course));
    }

    @Override
    public void deleteById(Long id) {
        findCourseByIdOrThrow(id);
        subscriptionRepository.deleteByCourseId(id);

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByOrderIndexAsc(id);
        for (Lesson lesson : lessons) {
            lessonService.deleteById(lesson.getId());
        }

        Course course = findCourseByIdOrThrow(id);
        courseRepository.delete(course);
    }

    @Override
    public List<CourseRoadmapLessonDTO> getCourseRoadmap(Long courseId, Long studentId) {
        UserSec student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + studentId));
        findCourseByIdOrThrow(courseId);

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByOrderIndexAsc(courseId);
        initializeFirstLessonIfEligible(courseId, student, lessons);

        return lessons.stream()
                .map(lesson -> {
                    StudentProgress progress = studentProgressRepository.findByStudentIdAndLessonId(student.getId(), lesson.getId())
                            .orElseGet(() -> StudentProgress.builder()
                                    .student(student)
                                    .lesson(lesson)
                                    .status(StudentProgressStatus.LOCKED)
                                    .score(0)
                                    .build());

                    Activity activity = activityRepository.findByLessonId(lesson.getId()).orElse(null);
                    CourseRoadmapActivityDTO activitySummary = activity == null ? null :
                            new CourseRoadmapActivityDTO(activity.getId(), activity.getType(), activity.getTitle(), activity.getMinPassScore());

                    return new CourseRoadmapLessonDTO(
                            lesson.getId(),
                            lesson.getOrderIndex(),
                            lesson.getTitle(),
                            lesson.getDescription(),
                            progress.getStatus(),
                            progress.getScore(),
                            activitySummary
                    );
                })
                .toList();
    }

    private void initializeFirstLessonIfEligible(Long courseId, UserSec student, List<Lesson> orderedLessons) {
        if (orderedLessons.isEmpty()) {
            return;
        }

        boolean hasGlobalMembership = subscriptionService.hasActiveGlobalMembership(student.getId());
        boolean hasActiveCourseSubscription = subscriptionRepository.existsByStudentIdAndCourseIdAndStatusAndEndDateGreaterThanEqual(
                student.getId(),
                courseId,
                SubscriptionStatus.ACTIVE,
                LocalDate.now()
        );

        if (!hasGlobalMembership && !hasActiveCourseSubscription) {
            return;
        }

        Lesson firstLesson = orderedLessons.get(0);
        boolean hasProgress = studentProgressRepository.findByStudentIdAndLessonId(student.getId(), firstLesson.getId()).isPresent();
        if (hasProgress) {
            return;
        }

        studentProgressRepository.save(StudentProgress.builder()
                .student(student)
                .lesson(firstLesson)
                .status(StudentProgressStatus.UNLOCKED)
                .score(0)
                .build());
    }

    private Course findCourseByIdOrThrow(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + id));
    }

    private void applyRequest(Course course, CourseRequestDTO requestDTO) {
        course.setTitle(requestDTO.title());
        course.setDescription(requestDTO.description());
        course.setLevel(requestDTO.level());
        course.setMonthlyPrice(requestDTO.monthlyPrice());
        course.setActive(requestDTO.active());
    }

    private CourseResponseDTO toResponse(Course course) {
        return new CourseResponseDTO(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getLevel(),
                course.getMonthlyPrice(),
                course.isActive()
        );
    }
}
