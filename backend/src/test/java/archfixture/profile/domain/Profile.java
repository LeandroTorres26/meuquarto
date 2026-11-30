package archfixture.profile.domain;

import archfixture.profile.infra.ProfileStore;

/** Violação: domain depende de infra. */
public class Profile {
    ProfileStore store;
}
