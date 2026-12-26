package ip91.chui.oleh.service;

import ip91.chui.oleh.exception.LessonDtoValidationException;
import ip91.chui.oleh.exception.LessonProcessingException;
import ip91.chui.oleh.model.dto.LessonDto;
import ip91.chui.oleh.model.entity.Lesson;
import ip91.chui.oleh.model.entity.TimeSlot;
import ip91.chui.oleh.model.mapping.LessonMapper;
import ip91.chui.oleh.repository.LessonRepository;
import ip91.chui.oleh.repository.RoomRepository;
import ip91.chui.oleh.repository.SubjectRepository;
import ip91.chui.oleh.repository.TimeSlotRepository;
import ip91.chui.oleh.service.auth.AuthenticationService;
import ip91.chui.oleh.validator.DtoValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LessonService {

  private static final String LESSON_NOT_FOUND_BY_ID_MSG = "Lesson hasn't been found with ID = (%d)";
  private static final String LESSON_ID_SHOULD_BE_NOT_NULL_MSG = "You have to specify ID of the lesson";
  private static final String TEACHER_HAS_NO_RIGHT_FOR_SUBJECT_MSG = "The teacher does not have the right to teach this subject";

  private final LessonRepository lessonRepository;
  private final RoomRepository roomRepository;
  private final SubjectRepository subjectRepository;
  private final TimeSlotRepository timeSlotRepository;
  private final AuthenticationService authService;
  private final GroupService groupService;
  private final TeacherService teacherService;
  private final LessonMapper lessonMapper;
  private final DtoValidator<LessonDto> lessonDtoValidator;

  @Transactional(readOnly = true)
  public List<LessonDto> getAll() {
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    return lessonRepository.findAllForUser(userId)
        .stream()
        .map(lesson -> toOwnedDto(lesson, userId))
        .collect(Collectors.toList());
  }

  @Transactional(readOnly = true)
  public LessonDto getById(Long id) {
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    return toOwnedDto(findLessonById(id, userId), userId);
  }

  @Transactional
  public LessonDto create(LessonDto lessonDto) {
    if (lessonDto.getId() != null) {
      throw new LessonDtoValidationException("A new lesson cannot have an ID");
    }
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    validateLessonDto(lessonDto);

    Lesson lessonToSave = lessonMapper.dtoToLesson(lessonDto);
    resolveReferences(lessonToSave, userId);
    return toOwnedDto(lessonRepository.save(lessonToSave), userId);
  }

  @Transactional
  public LessonDto update(LessonDto lessonDto) {
    validateIdIsNotNull(lessonDto);
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    Lesson existing = findLessonById(lessonDto.getId(), userId);
    validateLessonDto(lessonDto);

    Lesson lessonToUpdate = lessonMapper.dtoToLesson(lessonDto);
    resolveReferences(lessonToUpdate, userId);
    lessonToUpdate.setTimeTable(existing.getTimeTable());
    return toOwnedDto(lessonRepository.save(lessonToUpdate), userId);
  }

  public void delete(Long id) {
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    lessonRepository.delete(findLessonById(id, userId));
  }

  private Lesson findLessonById(Long id, Long userId) {
    return lessonRepository.findByIdForUser(id, userId)
        .orElseThrow(() -> new LessonProcessingException(String.format(LESSON_NOT_FOUND_BY_ID_MSG, id)));
  }

  private LessonDto toOwnedDto(Lesson lesson, Long userId) {
    groupService.validateStoredReferences(lesson.getGroup(), userId);
    teacherService.validateStoredReferences(lesson.getTeacher(), userId);
    return lessonMapper.lessonToDto(lesson);
  }

  private void resolveReferences(Lesson lesson, Long userId) {
    if (lesson.getGroup().getId() == null || lesson.getTeacher().getId() == null) {
      throw invalidReference();
    }
    lesson.setGroup(groupService.findGroupById(lesson.getGroup().getId(), userId));
    lesson.setTeacher(teacherService.findTeacherById(lesson.getTeacher().getId(), userId));
    lesson.setSubject(Optional.ofNullable(lesson.getSubject().getId())
        .flatMap(id -> subjectRepository.findByIdAndUserId(id, userId)).orElseThrow(this::invalidReference));
    if (lesson.getRoom() != null) {
      lesson.setRoom(Optional.ofNullable(lesson.getRoom().getId())
          .flatMap(id -> roomRepository.findByIdAndUserId(id, userId)).orElseThrow(this::invalidReference));
    }
    lesson.setTimeSlot(Optional.ofNullable(lesson.getTimeSlot()).map(TimeSlot::getId)
        .flatMap(timeSlotRepository::findById)
        .orElseThrow(() -> new LessonDtoValidationException("Unknown lesson time slot")));
    if (lesson.getTeacher().getSubjects().stream().noneMatch(s -> s.getId().equals(lesson.getSubject().getId()))) {
      throw new LessonDtoValidationException(TEACHER_HAS_NO_RIGHT_FOR_SUBJECT_MSG);
    }
  }

  private LessonDtoValidationException invalidReference() {
    return new LessonDtoValidationException("Lesson references data outside the current account");
  }

  private void validateLessonDto(LessonDto lessonDto) {
    Set<String> violations = lessonDtoValidator.validate(lessonDto);
    if (!violations.isEmpty()) {
      throw new LessonDtoValidationException(violations.stream().collect(Collectors.joining(System.lineSeparator())));
    }

  }

  private void validateIdIsNotNull(LessonDto lessonDto) {
    if (lessonDto.getId() == null) {
      throw new LessonDtoValidationException(LESSON_ID_SHOULD_BE_NOT_NULL_MSG);
    }
  }

}
