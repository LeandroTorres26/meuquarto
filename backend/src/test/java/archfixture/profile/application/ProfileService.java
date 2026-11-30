package archfixture.profile.application;

import archfixture.media.application.Sync;
import archfixture.profile.api.ProfileDto;

/** Violações: application depende de api; profile -> media fecha um ciclo com Sync. */
public class ProfileService {
    ProfileDto dto;
    Sync sync;
}
