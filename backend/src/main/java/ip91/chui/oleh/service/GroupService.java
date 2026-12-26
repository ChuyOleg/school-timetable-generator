package ip91.chui.oleh.service;

import ip91.chui.oleh.exception.GroupDtoValidationException;
import ip91.chui.oleh.exception.GroupProcessingException;
import ip91.chui.oleh.exception.TimeSlotProcessingException;
import ip91.chui.oleh.model.dto.GroupDto;
import ip91.chui.oleh.model.entity.*;
import ip91.chui.oleh.model.entity.room.Room;
import ip91.chui.oleh.model.entity.teacher.Teacher;
import ip91.chui.oleh.model.mapping.GroupMapper;
import ip91.chui.oleh.repository.GroupRepository;
import ip91.chui.oleh.repository.RoomRepository;
import ip91.chui.oleh.repository.SubjectRepository;
import ip91.chui.oleh.repository.teacher.TeacherRepository;
import ip91.chui.oleh.repository.TimeSlotRepository;
import ip91.chui.oleh.service.auth.AuthenticationService;
import ip91.chui.oleh.validator.DtoValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GroupService {

  private static final String GROUP_NOT_FOUND_BY_ID_MSG = "Group hasn't been found with ID = (%d)";
  private static final String GROUP_ID_SHOULD_BE_NOT_NULL_MSG = "You have to specify ID of the group";
  private static final String TIMESLOT_NOT_FOUND_BY_VALUES = "TimeSlot hasn't been found with values (%s, %s, %s)";

  private final AuthenticationService authService;
  private final GroupRepository groupRepository;
  private final RoomRepository roomRepository;
  private final SubjectRepository subjectRepository;
  private final TimeSlotRepository timeSlotRepository;
  private final TeacherRepository teacherRepository;
  private final GroupMapper groupMapper;
  private final DtoValidator<GroupDto> groupDtoDtoValidator;

  @Transactional(readOnly = true)
  public List<GroupDto> getAll() {
    User user = authService.extractPrincipalFromSecurityContextHolder();

    return groupRepository.findAllByUserId(user.getId())
        .stream()
        .filter(group -> Objects.equals(group.getTeacher().getUser().getId(), user.getId()))
        .map(groupMapper::groupToDtoLimitedInfo)
        .collect(Collectors.toList());
  }

  @Transactional(readOnly = true)
  public GroupDto getById(Long id) {
    User user = authService.extractPrincipalFromSecurityContextHolder();
    Group group = findGroupById(id, user.getId());
    validateStoredReferences(group, user.getId());
    return groupMapper.groupToDto(group);
  }

  @Transactional
  public GroupDto create(GroupDto groupDto) {
    if (groupDto.getId() != null) {
      throw new GroupDtoValidationException("A new group cannot have an ID");
    }
    validateGroupDto(groupDto);

    User user = authService.extractPrincipalFromSecurityContextHolder();

    Group groupToSave = groupMapper.dtoToGroup(groupDto);
    validateLimitIds(groupToSave.getGroupLimits(), null);

    groupToSave.setUser(user);
    setTimeSlotIdIfItIsNull(groupToSave);
    resolveReferences(groupToSave, user.getId());
    validateStoredReferences(groupToSave, user.getId());

    Group savedGroup = groupRepository.save(groupToSave);

    return groupMapper.groupToDto(savedGroup);
  }

  @Transactional
  public GroupDto update(GroupDto groupDto) {
    validateIdIsNotNull(groupDto);
    validateGroupDto(groupDto);

    User user = authService.extractPrincipalFromSecurityContextHolder();
    Group existing = findGroupById(groupDto.getId(), user.getId());
    Group groupToUpdate = groupMapper.dtoToGroup(groupDto);
    validateLimitIds(groupToUpdate.getGroupLimits(), existing.getGroupLimits());
    groupToUpdate.setUser(user);
    setTimeSlotIdIfItIsNull(groupToUpdate);
    resolveReferences(groupToUpdate, user.getId());
    validateStoredReferences(groupToUpdate, user.getId());
    return groupMapper.groupToDto(groupRepository.save(groupToUpdate));
  }

  public void delete(Long id) {
    Long userId = authService.extractPrincipalFromSecurityContextHolder().getId();
    groupRepository.delete(findGroupById(id, userId));
  }

  Group findGroupById(Long id, Long userId) {
    return groupRepository.findByIdAndUserId(id, userId)
        .orElseThrow(() -> new GroupProcessingException(String.format(GROUP_NOT_FOUND_BY_ID_MSG, id)));
  }

  private void setTimeSlotIdIfItIsNull(Group group) {
    if (group.getGroupLimits() == null || group.getGroupLimits().getInterschoolCombine() == null) {
      return;
    }

    TimeSlot combine = group.getGroupLimits().getInterschoolCombine();
    if (combine.getId() == null) {
      TimeSlot timeSlotInDB = timeSlotRepository
          .findTimeSlotByWeekTypeAndDayAndShiftAndLessonNumber(combine.getWeekType(), combine.getDay(), combine.getShift(), combine.getLessonNumber())
          .orElseThrow(() -> new TimeSlotProcessingException(
              String.format(TIMESLOT_NOT_FOUND_BY_VALUES, combine.getWeekType(), combine.getDay(), combine.getLessonNumber())
          ));
      combine.setId(timeSlotInDB.getId());
    }
  }

  private void validateGroupDto(GroupDto groupDto) {
    Set<String> violations = groupDtoDtoValidator.validate(groupDto);
    if (!violations.isEmpty()) {
      throw new GroupDtoValidationException(violations.stream().collect(Collectors.joining(System.lineSeparator())));
    }
  }

  private void validateIdIsNotNull(GroupDto groupDto) {
    if (groupDto.getId() == null) {
      throw new GroupDtoValidationException(GROUP_ID_SHOULD_BE_NOT_NULL_MSG);
    }
  }

  private void validateLimitIds(GroupLimits requested, GroupLimits existing) {
    if (requested == null) {
      return;
    }
    Long existingId = existing == null ? null : existing.getId();
    OwnedChildIds.requireMatching(requested.getId(), existingId, this::invalidLimit);
    OwnedChildIds.requireMatching(requested.getSubjectLimitsSet(),
        existing == null ? null : existing.getSubjectLimitsSet(), SubjectLimits::getId, this::invalidLimit);
    if (requested.getId() == null) {
      requested.setId(existingId);
    }
  }

  private GroupDtoValidationException invalidLimit() {
    return new GroupDtoValidationException("Group limit is not part of this group");
  }

  private void resolveReferences(Group group, Long userId) {
    group.setTeacher(resolveTeacher(group.getTeacher(), userId));
    if (group.getGroupLimits() == null) {
      return;
    }
    for (SubjectLimits limit : group.getGroupLimits().getSubjectLimitsSet()) {
      limit.setTeacher(resolveTeacher(limit.getTeacher(), userId));
      if (limit.getTeacher2() != null) {
        limit.setTeacher2(resolveTeacher(limit.getTeacher2(), userId));
      }
      limit.setSubject(Optional.ofNullable(limit.getSubject()).map(Subject::getId)
          .flatMap(id -> subjectRepository.findByIdAndUserId(id, userId)).orElseThrow(this::invalidReference));
      limit.setRoom(resolveRoom(limit.getRoom(), userId));
      limit.setRoom2(resolveRoom(limit.getRoom2(), userId));
    }
  }

  private Teacher resolveTeacher(Teacher teacher, Long userId) {
    return Optional.ofNullable(teacher).map(Teacher::getId)
        .flatMap(id -> teacherRepository.findByIdAndUserId(id, userId)).orElseThrow(this::invalidReference);
  }

  private Room resolveRoom(Room room, Long userId) {
    if (room == null) {
      return null;
    }
    return Optional.ofNullable(room.getId()).flatMap(id -> roomRepository.findByIdAndUserId(id, userId))
        .orElseThrow(this::invalidReference);
  }

  void validateStoredReferences(Group group, Long userId) {
    requireOwnedTeacher(group.getTeacher(), userId);
    if (group.getGroupLimits() == null) {
      return;
    }
    for (SubjectLimits limit : group.getGroupLimits().getSubjectLimitsSet()) {
      requireOwnedTeacher(limit.getTeacher(), userId);
      if (limit.getTeacher2() != null) {
        requireOwnedTeacher(limit.getTeacher2(), userId);
      }
      if (!Objects.equals(limit.getSubject().getUser().getId(), userId)
          || (limit.getRoom() != null && !Objects.equals(limit.getRoom().getUser().getId(), userId))
          || (limit.getRoom2() != null && !Objects.equals(limit.getRoom2().getUser().getId(), userId))) {
        throw invalidReference();
      }
    }
  }

  private void requireOwnedTeacher(Teacher teacher, Long userId) {
    if (!Objects.equals(teacher.getUser().getId(), userId)
        || teacher.getSubjects().stream().anyMatch(subject -> !Objects.equals(subject.getUser().getId(), userId))) {
      throw invalidReference();
    }
  }

  private GroupDtoValidationException invalidReference() {
    return new GroupDtoValidationException("Group references data outside the current account");
  }

}
