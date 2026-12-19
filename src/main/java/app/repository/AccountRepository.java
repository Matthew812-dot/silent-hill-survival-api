package app.repository;

import app.model.Account;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

public interface AccountRepository extends Repository<Account, String> {
    Optional<Account> findById(String login);

    @Modifying
    @Transactional
    @Query(value = """
            insert into app_account(login, password_hash, role) values (:login, :hash, 'USER')
            on conflict (login) do nothing
            """, nativeQuery = true)
    int register(String login, String hash);

    @Modifying
    @Transactional
    @Query("update Account a set a.passwordHash = :hash where a.login = 'admin' and a.passwordHash is null")
    int initializeAdmin(String hash);

    @Query("select a.login from Account a order by a.login")
    List<String> listLogins();
}
