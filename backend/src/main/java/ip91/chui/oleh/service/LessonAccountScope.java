package ip91.chui.oleh.service;

import ip91.chui.oleh.model.dto.lightweigth.LessonDtoLightWeight;
import ip91.chui.oleh.repository.GroupRepository;
import ip91.chui.oleh.repository.RoomRepository;
import ip91.chui.oleh.repository.SubjectRepository;
import ip91.chui.oleh.repository.teacher.TeacherRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class LessonAccountScope {
  private final GroupRepository groups;
  private final TeacherRepository teachers;
  private final SubjectRepository subjects;
  private final RoomRepository rooms;

  boolean ownsReferences(Collection<LessonDtoLightWeight> lessons, Long userId) {
    if (lessons == null || lessons.stream().anyMatch(Objects::isNull)) {
      return false;
    }
    if (lessons.isEmpty()) {
      return true;
    }
    Set<Long> groupIds = ids(lessons, LessonDtoLightWeight::getGroupId);
    Set<Long> teacherIds = ids(lessons, LessonDtoLightWeight::getTeacherId);
    Set<Long> subjectIds = ids(lessons, LessonDtoLightWeight::getSubjectId);
    Set<Long> roomIds = ids(lessons, LessonDtoLightWeight::getRoomId);
    roomIds.remove(null);
    return !groupIds.contains(null) && !teacherIds.contains(null) && !subjectIds.contains(null)
        && groups.countByUserIdAndIdIn(userId, groupIds) == groupIds.size()
        && teachers.countByUserIdAndIdIn(userId, teacherIds) == teacherIds.size()
        && subjects.countByUserIdAndIdIn(userId, subjectIds) == subjectIds.size()
        && (roomIds.isEmpty() || rooms.countByUserIdAndIdIn(userId, roomIds) == roomIds.size());
  }

  private Set<Long> ids(Collection<LessonDtoLightWeight> lessons, Function<LessonDtoLightWeight, Long> getId) {
    return lessons.stream().map(getId).collect(Collectors.toCollection(HashSet::new));
  }
}
