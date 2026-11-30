package com.meuquarto.media.application;

import com.meuquarto.media.domain.LinkedAccount;
import com.meuquarto.media.infra.LinkedAccountRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Links dos perfis vinculados para a página pública, montados do usuário guardado e de modelo fixo. Só leitura, dados locais. */
@Service
public class PlatformLinks {

    private final LinkedAccountRepository accounts;

    public PlatformLinks(LinkedAccountRepository accounts) {
        this.accounts = accounts;
    }

    public record PlatformLink(String platform, String url) {}

    @Transactional(readOnly = true)
    public List<PlatformLink> forProfile(long profileId) {
        return accounts.findByProfileIdOrderByCreatedAtAscIdAsc(profileId).stream()
                .sorted(Comparator.comparing(LinkedAccount::provider))
                .flatMap(account -> account.profileUrl()
                        .map(url -> new PlatformLink(account.provider().name(), url)).stream())
                .toList();
    }
}
