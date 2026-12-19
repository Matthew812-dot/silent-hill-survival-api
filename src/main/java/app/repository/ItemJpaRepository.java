package app.repository;

import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ItemJpaRepository extends JpaRepository<StoredItem, Integer> {
    @Query("""
            select new app.repository.ItemOwnerView(i.id, i.kind, s.id, s.name)
            from StoredItem i left join i.owner s where i.accountLogin = :login order by i.id
            """)
    List<ItemOwnerView> listWithOwners(String login);

    StoredItem findByIdAndAccountLogin(int id, String login);

    List<StoredItem> findByAccountLoginOrderById(String login);

    List<StoredItem> findByAccountLoginAndKindIgnoreCaseOrderById(String login, String kind);

    @Modifying
    @Query("delete from StoredItem i where i.id = :id")
    int deleteForModeration(int id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from StoredItem e where e.id = ?1 and e.accountLogin = ?2")
    StoredItem lock(int id, String login);
}
