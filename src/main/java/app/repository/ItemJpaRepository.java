package app.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface ItemJpaRepository extends JpaRepository<StoredItem, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from StoredItem e where e.id = ?1")
    StoredItem lock(int id);
}
