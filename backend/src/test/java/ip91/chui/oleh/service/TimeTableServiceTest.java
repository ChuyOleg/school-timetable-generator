package ip91.chui.oleh.service;

import ip91.chui.oleh.algorithm.Algorithm;
import ip91.chui.oleh.algorithm.util.TimetableFinesInformer;
import ip91.chui.oleh.exception.TimeTableDtoLightWeightValidationException;
import ip91.chui.oleh.model.dto.TimeTableDto;
import ip91.chui.oleh.model.dto.lightweigth.LessonDtoLightWeight;
import ip91.chui.oleh.model.dto.lightweigth.TimeTableDtoLightWeight;
import ip91.chui.oleh.model.entity.User;
import ip91.chui.oleh.model.mapping.TimeTableDtoLightWeightMapper;
import ip91.chui.oleh.repository.GroupRepository;
import ip91.chui.oleh.repository.LessonRepository;
import ip91.chui.oleh.repository.RoomRepository;
import ip91.chui.oleh.repository.SubjectRepository;
import ip91.chui.oleh.repository.TimeSlotRepository;
import ip91.chui.oleh.repository.TimeTableRepository;
import ip91.chui.oleh.repository.teacher.TeacherRepository;
import ip91.chui.oleh.service.auth.AuthenticationService;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TimeTableServiceTest {
  private static final long USER_ID = 2L;
  private static final long GROUP_ID = 3L;
  private static final long TEACHER_ID = 4L;
  private static final long SUBJECT_ID = 5L;

  @Mock private Algorithm algorithm;
  @Mock private TimetableFinesInformer fines;
  @Mock private AuthenticationService auth;
  @Mock private TimeTableRepository timetables;
  @Mock private LessonRepository lessons;
  @Mock private TimeSlotRepository timeSlots;
  @Mock private GroupRepository groups;
  @Mock private TeacherRepository teachers;
  @Mock private SubjectRepository subjects;
  @Mock private RoomRepository rooms;
  @Mock private TimeTableDtoLightWeightMapper mapper;

  @Test
  void generatedTimetableRejectsAReferenceOutsideTheCurrentAccount() {
    stubGeneratedTimetable();
    when(subjects.countByUserIdAndIdIn(USER_ID, Set.of(SUBJECT_ID))).thenReturn(0L);

    assertThatThrownBy(() -> service().generate())
        .isInstanceOf(TimeTableDtoLightWeightValidationException.class)
        .hasMessageContaining("current account");
  }

  @Test
  void generatedTimetableWithOwnedReferencesIsReturned() {
    TimeTableDtoLightWeight generated = stubGeneratedTimetable();
    when(subjects.countByUserIdAndIdIn(USER_ID, Set.of(SUBJECT_ID))).thenReturn(1L);

    assertThat(service().generate()).isEqualTo(generated);
  }

  private TimeTableDtoLightWeight stubGeneratedTimetable() {
    var dto = new TimeTableDto();
    var generated = new TimeTableDtoLightWeight(null,
        Set.of(new LessonDtoLightWeight(null, GROUP_ID, TEACHER_ID, SUBJECT_ID, null, 6L)));
    when(auth.extractPrincipalFromSecurityContextHolder()).thenReturn(User.builder().id(USER_ID).build());
    when(algorithm.generate()).thenReturn(dto);
    when(mapper.toTimeTableDtoLightWeight(dto)).thenReturn(generated);
    when(groups.countByUserIdAndIdIn(USER_ID, Set.of(GROUP_ID))).thenReturn(1L);
    when(teachers.countByUserIdAndIdIn(USER_ID, Set.of(TEACHER_ID))).thenReturn(1L);
    return generated;
  }

  private TimeTableService service() {
    return new TimeTableService(algorithm, fines, auth, timetables, lessons, timeSlots, mapper,
        new LessonAccountScope(groups, teachers, subjects, rooms));
  }
}
