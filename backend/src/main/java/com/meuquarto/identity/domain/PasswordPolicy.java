package com.meuquarto.identity.domain;

import com.meuquarto.identity.domain.AccountRuleException.Rule;
import com.meuquarto.shared.domain.ValidationRule;
import java.util.List;
import java.util.Set;

/** Sem regras de composição (maiúscula, símbolo): tamanho e lista de bloqueio protegem mais (OWASP). */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;

    private final List<ValidationRule<PasswordCandidate, Rule>> rules;

    public PasswordPolicy(Set<String> commonPasswords) {
        this.rules = List.of(
                new PasswordLengthRule(),
                new CommonPasswordRule(commonPasswords),
                new PasswordEqualsEmailRule());
    }

    public void check(String password, EmailAddress email) {
        Rule broken = ValidationRule.firstProblem(rules, new PasswordCandidate(password, email)).orElse(null);
        if (broken != null) {
            throw new AccountRuleException(broken);
        }
    }
}
