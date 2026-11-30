package com.meuquarto.identity.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Subclasse de DomainException: regra de cadastro ou credencial violada; rule() vira o código do erro. */
public final class AccountRuleException extends DomainException {

    public enum Rule {
        INVALID_EMAIL,
        EMAIL_TAKEN,
        PASSWORD_TOO_SHORT,
        PASSWORD_TOO_LONG,
        PASSWORD_TOO_COMMON,
        PASSWORD_SAME_AS_EMAIL,
        WRONG_PASSWORD
    }

    private final Rule rule;

    public AccountRuleException(Rule rule) {
        super(rule.name(), rule == Rule.EMAIL_TAKEN ? ErrorKind.CONFLICT : ErrorKind.INVALID);
        this.rule = rule;
    }

    public Rule rule() {
        return rule;
    }
}
