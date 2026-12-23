package com.rainbow.api.service;

import com.rainbow.api.dto.ActivityResponseDTO;
import com.rainbow.api.dto.LessonRequestDTO;
import com.rainbow.api.dto.LessonResponseDTO;
import com.rainbow.api.entity.Activity;
import com.rainbow.api.entity.Course;
import com.rainbow.api.entity.Lesson;
import com.rainbow.api.entity.QuizQuestion;
import com.rainbow.api.exception.ResourceNotFoundException;
import com.rainbow.api.repository.IActivityRepository;
import com.rainbow.api.repository.ICourseRepository;
import com.rainbow.api.repository.ILessonRepository;
import com.rainbow.api.repository.IQuizOptionRepository;
import com.rainbow.api.repository.IQuizQuestionRepository;
import com.rainbow.api.repository.IStudentProgressRepository;
import com.rainbow.api.repository.IWordSearchWordRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class LessonService implements ILessonService {

    private final ILessonRepository lessonRepository;
    private final ICourseRepository courseRepository;
    private final IStudentProgressRepository studentProgressRepository;
    private final IActivityRepository activityRepository;
    private final IWordSearchWordRepository wordSearchWordRepository;
    private final IQuizQuestionRepository quizQuestionRepository;
    private final IQuizOptionRepository quizOptionRepository;
    private final IActivityService activityService;

    public LessonService(ILessonRepository lessonRepository,
                         ICourseRepository courseRepository,
                         IStudentProgressRepository studentProgressRepository,
                         IActivityRepository activityRepository,
                         IWordSearchWordRepository wordSearchWordRepository,
                         IQuizQuestionRepository quizQuestionRepository,
                         IQuizOptionRepository quizOptionRepository,
                         IActivityService activityService) {
        this.lessonRepository = lessonRepository;
        this.courseRepository = courseRepository;
        this.studentProgressRepository = studentProgressRepository;
        this.activityRepository = activityRepository;
        this.wordSearchWordRepository = wordSearchWordRepository;
        this.quizQuestionRepository = quizQuestionRepository;
        this.quizOptionRepository = quizOptionRepository;
        this.activityService = activityService;
    }

    @Override
    public List<LessonResponseDTO> findAll() {
        return lessonRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    public List<LessonResponseDTO> findByCourseId(Long courseId) {
        return lessonRepository.findByCourseIdOrderByOrderIndexAsc(courseId).stream().map(this::toResponse).toList();
    }

    @Override
    public LessonResponseDTO findById(Long id) {
        return toResponse(findByIdOrThrow(id));
    }

    @Override
    public LessonResponseDTO create(LessonRequestDTO requestDTO) {
        Lesson lesson = new Lesson();
        applyRequest(lesson, requestDTO);
        return toResponse(lessonRepository.save(lesson));
    }

    @Override
    public LessonResponseDTO update(Long id, LessonRequestDTO requestDTO) {
        Lesson lesson = findByIdOrThrow(id);
        applyRequest(lesson, requestDTO);
        return toResponse(lessonRepository.save(lesson));
    }

    @Override
    public void deleteById(Long id) {
        Lesson lesson = findByIdOrThrow(id);
        studentProgressRepository.deleteByLessonId(lesson.getId());

        activityRepository.findByLessonId(lesson.getId()).ifPresent(this::deleteActivityTree);
        lessonRepository.delete(lesson);
    }

    private void deleteActivityTree(Activity activity) {
        wordSearchWordRepository.deleteByActivityId(activity.getId());
        List<QuizQuestion> questions = quizQuestionRepository.findByActivityIdOrderByOrderIndexAsc(activity.getId());
        if (!questions.isEmpty()) {
            List<Long> questionIds = questions.stream().map(QuizQuestion::getId).toList();
            quizOptionRepository.deleteByQuestionIdIn(questionIds);
            quizQuestionRepository.deleteByActivityId(activity.getId());
        }
        activityRepository.delete(activity);
    }

    private Lesson findByIdOrThrow(Long id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found with id: " + id));
    }

    private Course findCourseByIdOrThrow(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + id));
    }

    private void applyRequest(Lesson lesson, LessonRequestDTO requestDTO) {
        lesson.setCourse(findCourseByIdOrThrow(requestDTO.courseId()));
        lesson.setOrderIndex(requestDTO.orderIndex());
        lesson.setTitle(requestDTO.title());
        lesson.setVideoUrl(requestDTO.videoUrl());
        lesson.setDescription(requestDTO.description());
    }

    private LessonResponseDTO toResponse(Lesson lesson) {
        ActivityResponseDTO activity = activityRepository.findByLessonId(lesson.getId())
                .map(entity -> activityService.findById(entity.getId()))
                .orElse(null);
        return new LessonResponseDTO(
                lesson.getId(),
                lesson.getCourse().getId(),
                lesson.getOrderIndex(),
                lesson.getTitle(),
                lesson.getVideoUrl(),
                lesson.getDescription(),
                activity
        );
    }
}
