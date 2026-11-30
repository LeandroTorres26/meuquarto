package com.meuquarto.identity.domain;

import com.meuquarto.identity.domain.AccountRuleException.Rule;
import com.meuquarto.shared.domain.ValidationRule;
import java.util.Locale;
import java.util.Optional;

/** Regra de senha: recusa senha igual ao e-mail ou à parte antes do @. */
final class PasswordEqualsEmailRule implements ValidationRule<PasswordCandidate, Rule> {

    @Override
    public Optional<Rule> check(PasswordCandidate value) {
        String lower = value.password().toLowerCase(Locale.ROOT);
        EmailAddress email = value.email();
        boolean same = lower.equals(email.value()) || lower.equals(email.localPart());
        return same ? Optional.of(Rule.PASSWORD_SAME_AS_EMAIL) : Optional.empty();
    }
}
