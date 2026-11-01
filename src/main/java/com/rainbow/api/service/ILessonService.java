package com.rainbow.api.service;

import com.rainbow.api.dto.LessonRequestDTO;
import com.rainbow.api.dto.LessonResponseDTO;

import java.util.List;

public interface ILessonService {
    List<LessonResponseDTO> findAll();
    List<LessonResponseDTO> findByCourseId(Long courseId);
    LessonResponseDTO findById(Long id);
    LessonResponseDTO create(LessonRequestDTO requestDTO);
    LessonResponseDTO update(Long id, LessonRequestDTO requestDTO);
    void deleteById(Long id);
}
