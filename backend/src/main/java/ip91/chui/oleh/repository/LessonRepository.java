package ip91.chui.oleh.repository;

import ip91.chui.oleh.model.entity.Lesson;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Long> {

  String OWNED_LESSONS = """
      SELECT l FROM Lesson l
      JOIN l.group g JOIN l.teacher t JOIN l.subject s
      LEFT JOIN l.room r LEFT JOIN l.timeTable tt
      WHERE g.user.id = :userId AND t.user.id = :userId AND s.user.id = :userId
        AND (r IS NULL OR r.user.id = :userId)
        AND (tt IS NULL OR tt.user.id = :userId)
      """;

  @Query(OWNED_LESSONS)
  List<Lesson> findAllForUser(@Param("userId") Long userId);

  @Query(OWNED_LESSONS + " AND l.id = :id")
  Optional<Lesson> findByIdForUser(@Param("id") Long id, @Param("userId") Long userId);

  @Modifying
  @Query(value = """
    DELETE FROM lesson
    WHERE time_table_id = :timetableId
  """, nativeQuery = true)
  void deleteAllByTimeTableId(@Param("timetableId") Long timetableId);

}
