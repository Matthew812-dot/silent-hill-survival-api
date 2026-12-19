package app.repository;

import app.model.Survivor;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface SurvivorJpaRepository extends JpaRepository<Survivor, Integer> {
    Survivor findByIdAndAccountLogin(int id, String login);

    @Query("""
            select s from Survivor s
            where s.accountLogin = :login and locate(lower(:name), lower(s.name)) > 0
              and s.health between :minHealth and :maxHealth
            order by s.id
            """)
    List<Survivor> search(String login, String name, int minHealth, int maxHealth);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Survivor e where e.id = ?1 and e.accountLogin = ?2")
    Survivor lock(int id, String login);
}
