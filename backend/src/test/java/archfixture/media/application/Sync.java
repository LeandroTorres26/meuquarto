package archfixture.media.application;

import archfixture.profile.domain.Profile;

/** Violação: um módulo acessa o domínio de profile (e media -> profile fecha o ciclo). */
public class Sync {
    Profile profile;
}
