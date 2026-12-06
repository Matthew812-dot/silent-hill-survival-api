package app.repository;

import app.model.Survivor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface SurvivorJpaRepository extends JpaRepository<Survivor, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Survivor e where e.id = ?1")
    Survivor lock(int id);
}
