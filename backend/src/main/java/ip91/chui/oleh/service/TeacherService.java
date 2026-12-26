package ip91.chui.oleh.service;

import ip91.chui.oleh.exception.TeacherDtoValidationException;
import ip91.chui.oleh.exception.TeacherProcessingException;
import ip91.chui.oleh.model.dto.teacher.TeacherDto;
import ip91.chui.oleh.model.dto.projection.TeacherProjection;
import ip91.chui.oleh.model.entity.teacher.Teacher;
import ip91.chui.oleh.model.entity.teacher.TeacherLimits;
import ip91.chui.oleh.model.entity.teacher.limit.DesiredPeriodLimit;
import ip91.chui.oleh.model.entity.teacher.limit.FreeDayLimit;
import ip91.chui.oleh.model.entity.Subject;
import ip91.chui.oleh.model.entity.User;
import ip91.chui.oleh.model.mapping.teacher.TeacherMapper;
import ip91.chui.oleh.repository.SubjectRepository;
import ip91.chui.oleh.repository.teacher.TeacherRepository;
import ip91.chui.oleh.repository.teacher.limit.MaxLessonsLimitRepository;
import ip91.chui.oleh.service.auth.AuthenticationService;
import ip91.chui.oleh.validator.DtoValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TeacherService {

  private static final String TEACHER_NOT_FOUND_BY_ID = "Teacher hasn't been found with ID = (%d)";
  private static final String TEACHER_ID_SHOULD_BE_NOT_NULL_MSG = "You have to specify ID of the teacher";

  private final AuthenticationService authService;
  private final TeacherRepository teacherRepository;
  private final SubjectRepository subjectRepository;
  private final MaxLessonsLimitRepository maxLessonsLimitRepository;
  private final TeacherMapper teacherMapper;
  private final DtoValidator<TeacherDto> teacherDtoValidator;

  @Transactional(readOnly = true)
  public List<TeacherDto> getAll() {
    User user = authService.extractPrincipalFromSecurityContextHolder();

    return teacherRepository.findAllByUserId(user.getId())
        .stream()
        .map(teacher -> toOwnedDto(teacher, user.getId()))
        .collect(Collectors.toList());
  }

  @Transactional(readOnly = true)
  public List<TeacherDto> getAllWhoAreNotClassTeacher() {
    User user = authService.extractPrincipalFromSecurityContextHolder();

    return teacherRepository.findAllWhoAreNotClassTeacher(user.getId())
        .stream()
        .map(teacher -> toOwnedDto(teacher, user.getId()))
        .collect(Collectors.toList());
  }

  public List<TeacherProjection> getTeachersActualHours() {
    User user = authService.extractPrincipalFromSecurityContextHolder();

    return teacherRepository.findActualHoursForTeachersByUserId(user.getId());
  }

  @Transactional(readOnly = true)
  public TeacherDto getById(Long id) {
    User user = authService.extractPrincipalFromSecurityContextHolder();
    return toOwnedDto(findTeacherById(id, user.getId()), user.getId());
  }

  @Transactional
  public TeacherDto create(TeacherDto teacherDto) {
    if (teacherDto.getId() != null) {
      throw new TeacherDtoValidationException("A new teacher cannot have an ID");
    }
    validateTeacherDto(teacherDto);

    User user = authService.extractPrincipalFromSecurityContextHolder();

    Teacher teacherToSave = teacherMapper.dtoToTeacher(teacherDto);
    validateLimitIds(teacherToSave.getLimits(), null);
    resolveSubjects(teacherToSave, user.getId());
    teacherToSave.setUser(user);
    Teacher savedTeacher = teacherRepository.save(teacherToSave);

    return teacherMapper.teacherToDto(savedTeacher);
  }

  @Transactional
  public TeacherDto update(TeacherDto teacherDto) {
    validateIdIsNotNull(teacherDto);
    validateTeacherDto(teacherDto);

    User user = authService.extractPrincipalFromSecurityContextHolder();
    Teacher existing = findTeacherById(teacherDto.getId(), user.getId());
    Teacher teacherToUpdate = teacherMapper.dtoToTeacher(teacherDto);
    TeacherLimits existingLimits = existing.getLimits();
    TeacherLimits requestedLimits = teacherToUpdate.getLimits();
    validateLimitIds(requestedLimits, existingLimits);
    if (requestedLimits != null && requestedLimits.getId() == null && existingLimits != null) {
      requestedLimits.setId(existingLimits.getId());
    }
    resolveSubjects(teacherToUpdate, user.getId());
    teacherToUpdate.setUser(user);
    if (requestedLimits != null && requestedLimits.getMaxLessonsLimit() == null
        && existingLimits != null && existingLimits.getMaxLessonsLimit() != null) {
      maxLessonsLimitRepository.deleteByTeacherLimits(existingLimits);
      existingLimits.setMaxLessonsLimit(null);
    }
    return teacherMapper.teacherToDto(teacherRepository.save(teacherToUpdate));
  }

  public void delete(Long id) {
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    teacherRepository.delete(findTeacherById(id, userId));
  }

  Teacher findTeacherById(Long id, Long userId) {
    return teacherRepository.findByIdAndUserId(id, userId)
        .orElseThrow(() -> new TeacherProcessingException(String.format(TEACHER_NOT_FOUND_BY_ID, id)));
  }

  private TeacherDto toOwnedDto(Teacher teacher, Long userId) {
    validateStoredReferences(teacher, userId);
    return teacherMapper.teacherToDto(teacher);
  }

  void validateStoredReferences(Teacher teacher, Long userId) {
    if (!Objects.equals(teacher.getUser().getId(), userId)
        || teacher.getSubjects().stream().anyMatch(subject -> !Objects.equals(subject.getUser().getId(), userId))) {
      throw new TeacherProcessingException("Teacher has a subject outside the current account");
    }
  }

  private void resolveSubjects(Teacher teacher, Long userId) {
    Set<Subject> ownedSubjects = teacher.getSubjects().stream()
        .map(Subject::getId)
        .map(id -> Optional.ofNullable(id).flatMap(subjectId -> subjectRepository.findByIdAndUserId(subjectId, userId))
            .orElseThrow(() -> new TeacherDtoValidationException("Subject is not available for the current account")))
        .collect(Collectors.toSet());
    teacher.setSubjects(ownedSubjects);
  }

  private void validateLimitIds(TeacherLimits requested, TeacherLimits existing) {
    if (requested == null) {
      return;
    }
    Supplier<TeacherDtoValidationException> error =
        () -> new TeacherDtoValidationException("Teacher limit is not part of this teacher");
    Optional<TeacherLimits> original = Optional.ofNullable(existing);
    OwnedChildIds.requireMatching(requested.getId(), original.map(TeacherLimits::getId).orElse(null), error);
    OwnedChildIds.requireMatching(requested.getDesiredPeriodLimits(),
        original.map(TeacherLimits::getDesiredPeriodLimits).orElse(null), DesiredPeriodLimit::getId, error);
    OwnedChildIds.requireMatching(requested.getFreeDayLimits(),
        original.map(TeacherLimits::getFreeDayLimits).orElse(null), FreeDayLimit::getId, error);
    if (requested.getLessonsOrderLimit() != null) {
      OwnedChildIds.requireMatching(requested.getLessonsOrderLimit().getId(),
          original.map(TeacherLimits::getLessonsOrderLimit).map(limit -> limit.getId()).orElse(null), error);
    }
    if (requested.getMaxLessonsLimit() != null) {
      OwnedChildIds.requireMatching(requested.getMaxLessonsLimit().getId(),
          original.map(TeacherLimits::getMaxLessonsLimit).map(limit -> limit.getId()).orElse(null), error);
    }
  }
  private void validateTeacherDto(TeacherDto teacherDto) {
    Set<String> violations = teacherDtoValidator.validate(teacherDto);
    if (!violations.isEmpty()) {
      throw new TeacherDtoValidationException(violations.stream().collect(Collectors.joining(System.lineSeparator())));
    }
  }

  private void validateIdIsNotNull(TeacherDto teacherDto) {
    if (teacherDto.getId() == null) {
      throw new TeacherDtoValidationException(TEACHER_ID_SHOULD_BE_NOT_NULL_MSG);
    }
  }

}
