package archfixture.profile.application;

import archfixture.profile.domain.Profile;
import org.springframework.data.repository.Repository;

/** Violação: repository fora de infra. */
public interface MisplacedRepository extends Repository<Profile, Long> {}
