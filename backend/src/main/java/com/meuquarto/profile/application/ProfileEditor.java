package com.meuquarto.profile.application;

import com.meuquarto.profile.domain.Bio;
import com.meuquarto.profile.domain.DisplayName;
import com.meuquarto.profile.domain.Profile;
import com.meuquarto.profile.domain.ProfileException;
import com.meuquarto.profile.domain.ProfileException.Problem;
import com.meuquarto.profile.domain.ProfileTheme;
import com.meuquarto.profile.domain.Slug;
import com.meuquarto.profile.infra.ProfileRepository;
import java.util.Arrays;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Editor de perfil: o dono vem da sessão, nunca do corpo da requisição. */
@Service
public class ProfileEditor {

    private final ProfileRepository profiles;
    private final SlugAvailability availability;

    public ProfileEditor(ProfileRepository profiles, SlugAvailability availability) {
        this.profiles = profiles;
        this.availability = availability;
    }

    @Transactional(readOnly = true)
    public Editable view(long userId) {
        return editable(profileOf(userId));
    }

    /** Valida tudo antes de gravar; slug novo precisa ser válido e livre (BR-01), e o antigo é liberado. */
    @Transactional
    public Editable update(long userId, String rawName, String rawBio, String rawSlug, String rawTheme) {
        Profile profile = profileOf(userId);

        DisplayName name = DisplayName.of(rawName);
        Bio bio = Bio.of(rawBio);
        ProfileTheme theme = ProfileTheme.of(rawTheme);
        String oldSlug = profile.slug();
        String newSlug = Slug.normalize(rawSlug);
        boolean slugChanges = !newSlug.equals(oldSlug);
        if (slugChanges) {
            SlugAvailability.Result result = availability.check(newSlug);
            if (!result.available()) {
                throw new SlugUnavailableException(result.reason());
            }
            profile.changeSlug(Slug.of(newSlug));
        }
        profile.rename(name);
        profile.changeBio(bio);
        profile.changeTheme(theme);
        try {
            profiles.saveAndFlush(profile);
        } catch (DataIntegrityViolationException raceWithAnotherChange) {
            throw new SlugUnavailableException(SlugAvailability.Reason.TAKEN);
        }
        return editable(profile);
    }

    private Profile profileOf(long userId) {
        return profiles.findByUserId(userId).orElseThrow(() -> new ProfileException(Problem.PROFILE_NOT_FOUND));
    }

    private static Editable editable(Profile profile) {
        return new Editable(profile.slug(), profile.displayName().orElse(profile.slug()), profile.bio().orElse(""),
                profile.theme().id(),
                Arrays.stream(ProfileTheme.values()).map(ProfileTheme::id).toList());
    }

    /** displayName cai para o slug enquanto o dono não escolhe um nome. */
    public record Editable(String slug, String displayName, String bio, String theme,
            List<String> themes) {}
}
