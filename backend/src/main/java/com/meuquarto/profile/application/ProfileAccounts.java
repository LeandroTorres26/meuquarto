package com.meuquarto.profile.application;

import com.meuquarto.profile.domain.Profile;
import com.meuquarto.profile.domain.Slug;
import com.meuquarto.profile.infra.ProfileRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileAccounts {

    private final ProfileRepository profiles;
    private final SlugAvailability availability;

    public ProfileAccounts(ProfileRepository profiles, SlugAvailability availability) {
        this.profiles = profiles;
        this.availability = availability;
    }

    /** Roda na transação de quem chama: se o cadastro falhar, não sobra perfil. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String createProfile(long userId, String rawSlug) {
        SlugAvailability.Result result = availability.check(rawSlug);
        if (!result.available()) {
            throw new SlugUnavailableException(result.reason());
        }
        try {
            return profiles.saveAndFlush(new Profile(userId, Slug.of(result.slug()))).slug();
        } catch (DataIntegrityViolationException raceWithAnotherSignUp) {
            throw new SlugUnavailableException(SlugAvailability.Reason.TAKEN);
        }
    }

    @Transactional(readOnly = true)
    public Optional<String> slugOf(long userId) {
        return profiles.findByUserId(userId).map(Profile::slug);
    }
}
