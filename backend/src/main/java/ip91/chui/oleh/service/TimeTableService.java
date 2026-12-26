package ip91.chui.oleh.service;

import ip91.chui.oleh.algorithm.Algorithm;
import ip91.chui.oleh.algorithm.util.TimetableFinesInformer;
import ip91.chui.oleh.exception.TimeTableDtoLightWeightValidationException;
import ip91.chui.oleh.exception.TimeTableProcessingException;
import ip91.chui.oleh.model.dto.TimeTableFinesDto;
import ip91.chui.oleh.model.dto.lightweigth.LessonDtoLightWeight;
import ip91.chui.oleh.model.dto.lightweigth.TimeTableDtoLightWeight;
import ip91.chui.oleh.model.entity.*;
import ip91.chui.oleh.model.mapping.TimeTableDtoLightWeightMapper;
import ip91.chui.oleh.repository.LessonRepository;
import ip91.chui.oleh.repository.TimeSlotRepository;
import ip91.chui.oleh.repository.TimeTableRepository;
import ip91.chui.oleh.service.auth.AuthenticationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TimeTableService {

  private static final String TIMETABLE_NOT_FOUND_MSG = "Timetable hasn't been found for current user";
  private static final String TIMETABLE_ID_SHOULD_BE_NOT_NULL_MSG = "You have to specify ID of the timetable";
  private static final String INVALID_REFERENCES = "Timetable references data outside the current account";

  private final Algorithm algorithm;
  private final TimetableFinesInformer finesInformer;
  private final AuthenticationService authService;
  private final TimeTableRepository timeTableRepository;
  private final LessonRepository lessonRepository;
  private final TimeSlotRepository timeSlotRepository;
  private final TimeTableDtoLightWeightMapper timeTableDtoLightWeightMapper;
  private final LessonAccountScope lessonAccountScope;

  @Transactional(readOnly = true)
  public TimeTableDtoLightWeight getForUser() {
    User user = authService.extractPrincipalFromSecurityContextHolder();

    Optional<TimeTable> optionalTimeTable = timeTableRepository.findByUserId(user.getId());

    return optionalTimeTable.map(timetable -> {
      TimeTableDtoLightWeight dto = timeTableDtoLightWeightMapper.toTimeTableDtoLightWeight(timetable);
      validateReferences(dto, user);
      return dto;
    }).orElse(null);
  }

  public TimeTableDtoLightWeight generate() {
    User user = authService.extractPrincipalFromSecurityContextHolder();
    TimeTableDtoLightWeight generated = timeTableDtoLightWeightMapper.toTimeTableDtoLightWeight(algorithm.generate());
    validateReferences(generated, user);
    return generated;
  }

  public TimeTableFinesDto checkFitness(TimeTableDtoLightWeight timeTableDtoLightWeight) {
    validateReferences(timeTableDtoLightWeight, authService.extractPrincipalFromSecurityContextHolder());
    return finesInformer.check(timeTableDtoLightWeight);
  }

  @Transactional
  public TimeTableDtoLightWeight create(TimeTableDtoLightWeight timeTableDtoLightWeight) {
    User user = authService.extractPrincipalFromSecurityContextHolder();
    if (timeTableDtoLightWeight.getId() != null) {
      throw new TimeTableDtoLightWeightValidationException("A new timetable cannot have an ID");
    }
    validateReferences(timeTableDtoLightWeight, user);
    validateLessonIds(timeTableDtoLightWeight, Set.of());

    TimeTable timeTableToSave = timeTableDtoLightWeightMapper.toTimeTable(timeTableDtoLightWeight);
    timeTableToSave.setUser(user);
    setTimeSlotsToLessons(timeTableToSave.getLessons());
    TimeTable savedTimeTable = timeTableRepository.save(timeTableToSave);

    return timeTableDtoLightWeightMapper.toTimeTableDtoLightWeight(savedTimeTable);
  }

  @Transactional
  public TimeTableDtoLightWeight update(TimeTableDtoLightWeight timeTableDtoLightWeight) {
    validateIdIsNotNull(timeTableDtoLightWeight);
    User user = authService.extractPrincipalFromSecurityContextHolder();
    TimeTable existing = findForUser(timeTableDtoLightWeight.getId(), user.getId());
    validateReferences(timeTableDtoLightWeight, user);
    validateLessonIds(timeTableDtoLightWeight, existing.getLessons().stream()
        .map(Lesson::getId).collect(Collectors.toSet()));

    TimeTable timeTableToUpdate = timeTableDtoLightWeightMapper.toTimeTable(timeTableDtoLightWeight);
    timeTableToUpdate.setUser(user);
    setTimeSlotsToLessons(timeTableToUpdate.getLessons());
    return timeTableDtoLightWeightMapper.toTimeTableDtoLightWeight(timeTableRepository.save(timeTableToUpdate));
  }

  @Transactional
  public void delete(Long id) {
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    TimeTable existing = findForUser(id, userId);
    lessonRepository.deleteAllByTimeTableId(existing.getId());
    timeTableRepository.delete(existing);
  }

  private TimeTable findForUser(Long id, Long userId) {
    return timeTableRepository.findByIdAndUserId(id, userId)
        .orElseThrow(() -> new TimeTableProcessingException(TIMETABLE_NOT_FOUND_MSG));
  }

  private void validateReferences(TimeTableDtoLightWeight dto, User user) {
    if (!lessonAccountScope.ownsReferences(dto.getLessons(), user.getId())) {
      throw new TimeTableDtoLightWeightValidationException(INVALID_REFERENCES);
    }
  }

  private void validateLessonIds(TimeTableDtoLightWeight dto, Set<Long> currentIds) {
    for (LessonDtoLightWeight lesson : dto.getLessons()) {
      if (lesson.getId() != null && !currentIds.contains(lesson.getId())) {
        throw new TimeTableDtoLightWeightValidationException("Lesson is not part of this timetable");
      }
    }
  }

  private void validateIdIsNotNull(TimeTableDtoLightWeight timeTableDtoLightWeight) {
    if (timeTableDtoLightWeight.getId() == null) {
      throw new TimeTableDtoLightWeightValidationException(TIMETABLE_ID_SHOULD_BE_NOT_NULL_MSG);
    }
  }

  private void setTimeSlotsToLessons(Set<Lesson> lessons) {
    Map<Long, TimeSlot> timeSlotById = new HashMap<>();
    List<TimeSlot> timeSlots = timeSlotRepository.findAll();

    timeSlots.forEach(timeSlot -> timeSlotById.put(timeSlot.getId(), timeSlot));

    lessons.forEach(lesson -> {
      TimeSlot slot = timeSlotById.get(lesson.getTimeSlot().getId());
      if (slot == null) {
        throw new TimeTableDtoLightWeightValidationException("Unknown timetable time slot");
      }
      lesson.setTimeSlot(slot);
    });
  }

}
