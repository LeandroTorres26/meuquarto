package com.meuquarto.profile.infra;

import com.meuquarto.profile.domain.Profile;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    boolean existsBySlug(String slug);

    Optional<Profile> findByUserId(long userId);

    Optional<Profile> findBySlug(String slug);

    /**
     * Trava a linha do perfil até o fim da transação: quem escreve na coleção (dono, sync) passa por aqui,
     * então "a obra já existe?" e o insert não se misturam.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Profile p where p.id = :id")
    Optional<Profile> lockById(@Param("id") long id);
}
