package ip91.chui.oleh.repository;

import ip91.chui.oleh.model.entity.room.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {

  Optional<Room> findByIdAndUserId(Long id, Long userId);

  long countByUserIdAndIdIn(Long userId, Collection<Long> ids);

  List<Room> findAllByUserId(Long userId);

  @Modifying
  @Query(value = """
    DELETE FROM room
    WHERE user_id IN :userIdSet AND modified_date < (NOW() - INTERVAL '28 DAY')
  """, nativeQuery = true)
  void deleteStaleRooms(@Param("userIdSet") Set<Long> userIdSet);

}
