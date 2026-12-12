package app.repository;

import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface ItemJpaRepository extends JpaRepository<StoredItem, Integer> {
    @Query("""
            select new app.repository.ItemOwnerView(i.id, i.kind, s.id, s.name)
            from StoredItem i left join i.owner s order by i.id
            """)
    List<ItemOwnerView> listWithOwners();

    List<StoredItem> findByKindIgnoreCaseOrderById(String kind);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from StoredItem e where e.id = ?1")
    StoredItem lock(int id);
}
