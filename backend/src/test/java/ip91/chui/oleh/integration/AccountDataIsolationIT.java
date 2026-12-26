package ip91.chui.oleh.integration;

import ip91.chui.oleh.exception.GroupDtoValidationException;
import ip91.chui.oleh.exception.GroupProcessingException;
import ip91.chui.oleh.exception.LessonProcessingException;
import ip91.chui.oleh.exception.RoomDtoValidationException;
import ip91.chui.oleh.exception.RoomProcessingException;
import ip91.chui.oleh.exception.SubjectDtoValidationException;
import ip91.chui.oleh.exception.SubjectProcessingException;
import ip91.chui.oleh.exception.TeacherDtoValidationException;
import ip91.chui.oleh.exception.TeacherProcessingException;
import ip91.chui.oleh.exception.TimeTableDtoLightWeightValidationException;
import ip91.chui.oleh.exception.TimeTableProcessingException;
import ip91.chui.oleh.model.dto.GroupDto;
import ip91.chui.oleh.model.dto.GroupLimitsDto;
import ip91.chui.oleh.model.dto.LessonDto;
import ip91.chui.oleh.model.dto.ShiftsIntersectionDto;
import ip91.chui.oleh.model.dto.SubjectDto;
import ip91.chui.oleh.model.dto.SubjectLimitsDto;
import ip91.chui.oleh.model.dto.TimeSlotDto;
import ip91.chui.oleh.model.dto.lightweigth.LessonDtoLightWeight;
import ip91.chui.oleh.model.dto.lightweigth.TimeTableDtoLightWeight;
import ip91.chui.oleh.model.dto.room.RoomDto;
import ip91.chui.oleh.model.dto.room.RoomLimitDto;
import ip91.chui.oleh.model.dto.teacher.TeacherDto;
import ip91.chui.oleh.model.dto.teacher.TeacherLimitsDto;
import ip91.chui.oleh.model.dto.teacher.limit.FreeDayLimitDto;
import ip91.chui.oleh.model.dto.teacher.limit.MaxLessonsLimitDto;
import ip91.chui.oleh.model.entity.User;
import ip91.chui.oleh.model.enumeration.Role;
import ip91.chui.oleh.model.enumeration.WeekType;
import ip91.chui.oleh.service.GroupService;
import ip91.chui.oleh.service.LessonService;
import ip91.chui.oleh.service.RoomService;
import ip91.chui.oleh.service.ShiftsIntersectionProcessingException;
import ip91.chui.oleh.service.ShiftsIntersectionService;
import ip91.chui.oleh.service.SubjectService;
import ip91.chui.oleh.service.TeacherService;
import ip91.chui.oleh.service.TimeTableService;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AccountDataIsolationIT extends PostgresIntegrationSupport {
  @Autowired private JdbcTemplate jdbc;
  @Autowired private EntityManager entityManager;
  @Autowired private SubjectService subjects;
  @Autowired private RoomService rooms;
  @Autowired private TeacherService teachers;
  @Autowired private GroupService groups;
  @Autowired private ShiftsIntersectionService shifts;
  @Autowired private TimeTableService timetables;
  @Autowired private LessonService lessons;

  private Account own;
  private Account other;
  private Long timeSlot;

  @BeforeEach
  void seedAccounts() {
    timeSlot = id("SELECT id FROM time_slot ORDER BY id LIMIT 1");
    own = createAccount();
    other = createAccount();
    User principal = User.builder().id(own.user()).role(Role.USER).email("owner@example.com").build();
    SecurityContextHolder.getContext().setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void readsReturnOwnedData() {
    assertThat(subjects.getById(own.subject()).getId()).isEqualTo(own.subject());
    assertThat(rooms.getById(own.room()).getId()).isEqualTo(own.room());
    assertThat(teachers.getById(own.teacher()).getId()).isEqualTo(own.teacher());
    assertThat(groups.getById(own.group()).getId()).isEqualTo(own.group());
    assertThat(shifts.getAll()).extracting(ShiftsIntersectionDto::getId).containsExactly(own.shift());
    assertThat(timetables.getForUser().getId()).isEqualTo(own.timetable());
    assertThat(lessons.getAll()).extracting(LessonDto::getId).containsExactly(own.lesson());
    assertThat(lessons.getById(own.lesson()).getId()).isEqualTo(own.lesson());
  }

  @Test
  void directReadsRequireTheOwner() {
    assertThatThrownBy(() -> subjects.getById(other.subject())).isInstanceOf(SubjectProcessingException.class);
    assertThatThrownBy(() -> rooms.getById(other.room())).isInstanceOf(RoomProcessingException.class);
    assertThatThrownBy(() -> teachers.getById(other.teacher())).isInstanceOf(TeacherProcessingException.class);
    assertThatThrownBy(() -> groups.getById(other.group())).isInstanceOf(GroupProcessingException.class);
    assertThatThrownBy(() -> lessons.getById(other.lesson())).isInstanceOf(LessonProcessingException.class);
  }

  @Test
  void updatesRequireTheOwner() {
    assertThatThrownBy(() -> subjects.update(new SubjectDto(other.subject(), "Updated")))
        .isInstanceOf(SubjectProcessingException.class);
    assertThatThrownBy(() -> rooms.update(new RoomDto(other.room(), "Updated", 1, Set.of())))
        .isInstanceOf(RoomProcessingException.class);
    assertThatThrownBy(() -> teachers.update(new TeacherDto(other.teacher(), "Updated",
        Set.of(new SubjectDto(own.subject(), "Subject")), 15, null))).isInstanceOf(TeacherProcessingException.class);
    assertThatThrownBy(() -> groups.update(GroupDto.builder().id(other.group()).gradeNumber(7).letter("A")
        .shift(1).teacherDto(teacherReference(own.teacher())).build())).isInstanceOf(GroupProcessingException.class);
    assertThatThrownBy(() -> shifts.update(new ShiftsIntersectionDto(other.shift(), 6, 2)))
        .isInstanceOf(ShiftsIntersectionProcessingException.class);
    assertThatThrownBy(() -> timetables.update(new TimeTableDtoLightWeight(other.timetable(), Set.of())))
        .isInstanceOf(TimeTableProcessingException.class);
    assertThatThrownBy(() -> lessons.update(new LessonDto(other.lesson(), null, null, null, null, null)))
        .isInstanceOf(LessonProcessingException.class);
  }

  @Test
  void deletesRequireTheOwner() {
    assertThatThrownBy(() -> subjects.delete(other.subject())).isInstanceOf(SubjectProcessingException.class);
    assertThatThrownBy(() -> rooms.delete(other.room())).isInstanceOf(RoomProcessingException.class);
    assertThatThrownBy(() -> teachers.delete(other.teacher())).isInstanceOf(TeacherProcessingException.class);
    assertThatThrownBy(() -> groups.delete(other.group())).isInstanceOf(GroupProcessingException.class);
    assertThatThrownBy(() -> shifts.delete(other.shift())).isInstanceOf(ShiftsIntersectionProcessingException.class);
    assertThatThrownBy(() -> timetables.delete(other.timetable())).isInstanceOf(TimeTableProcessingException.class);
    assertThatThrownBy(() -> lessons.delete(other.lesson())).isInstanceOf(LessonProcessingException.class);
  }

  @Test
  void createRequiresNewRecordAndOwnReferences() {
    assertThatThrownBy(() -> subjects.create(new SubjectDto(own.subject(), "Existing")))
        .isInstanceOf(SubjectDtoValidationException.class);
    assertThatThrownBy(() -> teachers.create(new TeacherDto(null, "New teacher",
        Set.of(new SubjectDto(other.subject(), "Subject")), 15, null)))
        .isInstanceOf(TeacherDtoValidationException.class);
    assertThatThrownBy(() -> groups.create(GroupDto.builder().gradeNumber(8).letter("B").shift(1)
        .teacherDto(teacherReference(other.teacher())).build())).isInstanceOf(GroupDtoValidationException.class);
  }

  @Test
  void nestedRecordMustAlreadyBelongToItsParent() {
    RoomLimitDto existingLimit = new RoomLimitDto(other.roomLimit(), DayOfWeek.MONDAY, 1, 1, 2);
    assertThatThrownBy(() -> rooms.update(new RoomDto(own.room(), "Updated", 1, Set.of(existingLimit))))
        .isInstanceOf(RoomDtoValidationException.class);
    var otherLesson = new LessonDtoLightWeight(other.lesson(), own.group(), own.teacher(), own.subject(),
        own.room(), timeSlot);
    assertThatThrownBy(() -> timetables.update(new TimeTableDtoLightWeight(own.timetable(), Set.of(otherLesson))))
        .isInstanceOf(TimeTableDtoLightWeightValidationException.class).hasMessageContaining("part of this timetable");
  }

  @Test
  void cascadedLimitsRequireTheCurrentParent() {
    Long otherTeacherLimits = id("INSERT INTO teacher_limits(teacher_id) VALUES (?) RETURNING id", other.teacher());
    var teacherLimits = new TeacherLimitsDto(otherTeacherLimits, Set.of(), null, null, Set.of());
    var teacher = new TeacherDto(own.teacher(), "Updated", Set.of(new SubjectDto(own.subject(), "Subject")),
        15, teacherLimits);
    assertThatThrownBy(() -> teachers.update(teacher)).isInstanceOf(TeacherDtoValidationException.class)
        .hasMessageContaining("part of this teacher");

    Long ownGroupLimits = id("""
        INSERT INTO group_limits(class_group_id, max_hours_per_week) VALUES (?, 15) RETURNING id
        """, own.group());
    Long otherGroupLimits = id("""
        INSERT INTO group_limits(class_group_id, max_hours_per_week) VALUES (?, 15) RETURNING id
        """, other.group());
    Long otherSubjectLimit = id("""
        INSERT INTO subject_limits(group_limits_id, subject_id, hours, teacher_id)
        VALUES (?, ?, 2, ?) RETURNING id
        """, otherGroupLimits, other.subject(), other.teacher());
    var subjectLimit = new SubjectLimitsDto(otherSubjectLimit, new SubjectDto(own.subject(), "Subject"), 2,
        teacherReference(own.teacher()), null, null, null);
    var group = GroupDto.builder().id(own.group()).gradeNumber(7).letter("A").shift(1)
        .teacherDto(teacherReference(own.teacher())).build();
    group.setGroupLimitsDto(new GroupLimitsDto(otherGroupLimits, Set.of(subjectLimit), 15, null));
    assertThatThrownBy(() -> groups.update(group)).isInstanceOf(GroupDtoValidationException.class)
        .hasMessageContaining("part of this group");
    group.setGroupLimitsDto(new GroupLimitsDto(ownGroupLimits, Set.of(subjectLimit), 15, null));
    assertThatThrownBy(() -> groups.update(group)).isInstanceOf(GroupDtoValidationException.class)
        .hasMessageContaining("part of this group");
  }

  @Test
  void ownerCanUpdateExistingGroupAndTeacherLimits() {
    Long teacherLimitsId = id("INSERT INTO teacher_limits(teacher_id) VALUES (?) RETURNING id", own.teacher());
    Long freeDayId = id("""
        INSERT INTO free_day_limit(teacher_limits_id, day) VALUES (?, 'MONDAY') RETURNING id
        """, teacherLimitsId);
    Long maxLessonsId = id("""
        INSERT INTO max_lessons_limit(teacher_limits_id, count) VALUES (?, 4) RETURNING id
        """, teacherLimitsId);
    Long groupLimitsId = id("""
        INSERT INTO group_limits(class_group_id, max_hours_per_week) VALUES (?, 15) RETURNING id
        """, own.group());
    Long subjectLimitId = id("""
        INSERT INTO subject_limits(group_limits_id, subject_id, hours, teacher_id)
        VALUES (?, ?, 2, ?) RETURNING id
        """, groupLimitsId, own.subject(), own.teacher());

    var subject = new SubjectDto(own.subject(), "Subject");
    var freeDay = new FreeDayLimitDto(freeDayId, DayOfWeek.FRIDAY);
    var maxLessons = new MaxLessonsLimitDto(maxLessonsId, 5);
    var teacherLimits = new TeacherLimitsDto(teacherLimitsId, Set.of(freeDay), null, maxLessons, Set.of());
    teachers.update(new TeacherDto(own.teacher(), "Teacher", Set.of(subject), 15, teacherLimits));

    var subjectLimit = new SubjectLimitsDto(subjectLimitId, subject, 3, teacherReference(own.teacher()),
        null, null, null);
    var groupLimits = new GroupLimitsDto(groupLimitsId, Set.of(subjectLimit), 16, null);
    groups.update(GroupDto.builder().id(own.group()).gradeNumber(7).letter("A").shift(1)
        .teacherDto(teacherReference(own.teacher())).groupLimitsDto(groupLimits).build());

    entityManager.flush();
    entityManager.clear();
    TeacherLimitsDto savedTeacherLimits = teachers.getById(own.teacher()).getLimits();
    assertThat(savedTeacherLimits.getId()).isEqualTo(teacherLimitsId);
    assertThat(savedTeacherLimits.getMaxLessonsLimit()).isEqualTo(maxLessons);
    assertThat(savedTeacherLimits.getFreeDayLimits()).containsExactly(freeDay);

    GroupLimitsDto savedGroupLimits = groups.getById(own.group()).getGroupLimitsDto();
    assertThat(savedGroupLimits.getId()).isEqualTo(groupLimitsId);
    assertThat(savedGroupLimits.getMaxHoursPerWeek()).isEqualTo(16);
    assertThat(savedGroupLimits.getSubjectLimitsDtoSet()).singleElement().satisfies(saved -> {
      assertThat(saved.getId()).isEqualTo(subjectLimitId);
      assertThat(saved.getHours()).isEqualTo(3.0);
    });
  }

  @Test
  void timetableRequiresOwnedLessonReferences() {
    var mixedLesson = new LessonDtoLightWeight(own.lesson(), own.group(), own.teacher(), other.subject(),
        own.room(), timeSlot);
    assertThatThrownBy(() -> timetables.update(new TimeTableDtoLightWeight(own.timetable(), Set.of(mixedLesson))))
        .isInstanceOf(TimeTableDtoLightWeightValidationException.class).hasMessageContaining("current account");
  }

  @Test
  void legacyCrossAccountRelationsDoNotAppearInLessonWriteResponses() {
    jdbc.update("INSERT INTO teacher_subject(teacher_id, subject_id) VALUES (?, ?)", own.teacher(), other.subject());
    var room = new RoomDto(own.room(), "Room", 1, Set.of());
    var group = GroupDto.builder().id(own.group()).build();
    var lesson = new LessonDto(own.lesson(), group, teacherReference(own.teacher()),
        new SubjectDto(own.subject(), "Subject"), room, new TimeSlotDto(timeSlot, 1, DayOfWeek.MONDAY, 1, WeekType.BOTH));

    assertThatThrownBy(() -> lessons.update(lesson)).isInstanceOf(GroupDtoValidationException.class)
        .hasMessageContaining("current account");
    lesson.setId(null);
    assertThatThrownBy(() -> lessons.create(lesson)).isInstanceOf(GroupDtoValidationException.class)
        .hasMessageContaining("current account");
  }

  @Test
  void ownerCanUpdateAndDelete() {
    assertThat(subjects.update(new SubjectDto(own.subject(), "New name")).getName()).isEqualTo("New name");
    var ownLesson = new LessonDtoLightWeight(own.lesson(), own.group(), own.teacher(), own.subject(),
        own.room(), timeSlot);
    assertThat(timetables.update(new TimeTableDtoLightWeight(own.timetable(), Set.of(ownLesson))).getId())
        .isEqualTo(own.timetable());
    entityManager.flush();
    entityManager.clear();
    timetables.delete(own.timetable());
    entityManager.flush();
    assertThat(timetables.getForUser()).isNull();
    assertThat(id("SELECT count(*) FROM time_table WHERE id = ?", other.timetable())).isEqualTo(1);
  }

  private TeacherDto teacherReference(Long id) {
    return new TeacherDto(id, null, null, 0, null);
  }

  private Account createAccount() {
    Long user = id("INSERT INTO users(email, password, role) VALUES (?, 'test-unused', 'USER') RETURNING id",
        UUID.randomUUID() + "@example.com");
    Long subject = id("INSERT INTO subject(name, user_id, created_date) VALUES ('Subject', ?, now()) RETURNING id", user);
    Long room = id("INSERT INTO room(name, capacity, user_id, created_date) VALUES ('Room', 1, ?, now()) RETURNING id", user);
    Long roomLimit = id("""
        INSERT INTO room_limit(room_id, day, shift, lesson_number_from, lesson_number_to)
        VALUES (?, 'MONDAY', 1, 1, 2) RETURNING id
        """, room);
    Long teacher = id("""
        INSERT INTO teacher(name, max_hours_per_week, user_id, created_date)
        VALUES ('Teacher', 15, ?, now()) RETURNING id
        """, user);
    jdbc.update("INSERT INTO teacher_subject(teacher_id, subject_id) VALUES (?, ?)", teacher, subject);
    Long group = id("""
        INSERT INTO class_group(grade_number, letter, shift, teacher_id, user_id, created_date)
        VALUES (7, 'A', 1, ?, ?, now()) RETURNING id
        """, teacher, user);
    Long shift = id("""
        INSERT INTO shifts_intersection(shift_one_lesson_number, shift_two_lesson_number, user_id)
        VALUES (5, 1, ?) RETURNING id
        """, user);
    Long timetable = id("INSERT INTO time_table(user_id, created_date) VALUES (?, now()) RETURNING id", user);
    Long lesson = id("""
        INSERT INTO lesson(group_id, teacher_id, subject_id, time_slot_id, room_id, time_table_id)
        VALUES (?, ?, ?, ?, ?, ?) RETURNING id
        """, group, teacher, subject, timeSlot, room, timetable);
    return new Account(user, subject, room, roomLimit, teacher, group, shift, timetable, lesson);
  }

  private Long id(String sql, Object... args) {
    return jdbc.queryForObject(sql, Long.class, args);
  }

  private record Account(Long user, Long subject, Long room, Long roomLimit, Long teacher, Long group, Long shift,
                         Long timetable, Long lesson) {}
}
