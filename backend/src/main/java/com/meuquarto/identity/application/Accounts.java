package com.meuquarto.identity.application;

import com.meuquarto.identity.domain.AccountRuleException;
import com.meuquarto.identity.domain.AccountRuleException.Rule;
import com.meuquarto.identity.domain.EmailAddress;
import com.meuquarto.identity.domain.LoginThrottle;
import com.meuquarto.identity.domain.PasswordPolicy;
import com.meuquarto.identity.domain.User;
import com.meuquarto.identity.infra.AccountPrincipal;
import com.meuquarto.identity.infra.UserRepository;
import com.meuquarto.profile.application.ProfileAccounts;
import java.time.Duration;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Accounts {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthenticationManager authenticationManager;
    private final LoginThrottle throttle;
    private final ProfileAccounts profiles;

    public Accounts(UserRepository users, PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy,
            AuthenticationManager authenticationManager, LoginThrottle throttle, ProfileAccounts profiles) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.authenticationManager = authenticationManager;
        this.throttle = throttle;
        this.profiles = profiles;
    }

    /** Usuário e perfil na mesma transação: ou existem os dois, ou nenhum. */
    @Transactional
    public SignedUp signUp(String rawEmail, String password, String rawSlug) {
        EmailAddress email = EmailAddress.of(rawEmail);
        passwordPolicy.check(password, email);
        if (users.existsByEmail(email.value())) {
            throw new AccountRuleException(Rule.EMAIL_TAKEN);
        }
        User user;
        try {
            user = users.saveAndFlush(new User(email, passwordEncoder.encode(password)));
        } catch (DataIntegrityViolationException raceWithAnotherSignUp) {
            throw new AccountRuleException(Rule.EMAIL_TAKEN);
        }
        String slug = profiles.createProfile(user.id(), rawSlug);
        return new SignedUp(new AccountPrincipal(user.id(), user.email(), null), slug);
    }

    /** Login com limite por e-mail: toda falha conta e o sucesso zera o contador. */
    public Authentication signIn(String rawEmail, String password) {
        String email = rawEmail == null ? "" : rawEmail.strip().toLowerCase(java.util.Locale.ROOT);
        Optional<Duration> wait = throttle.retryAfter(email);
        if (wait.isPresent()) {
            throw new TooManyAttemptsException(wait.get());
        }
        try {
            Authentication result = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            throttle.recordSuccess(email);
            return result;
        } catch (AuthenticationException e) {
            throttle.recordFailure(email);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Optional<String> slugOf(long userId) {
        return profiles.slugOf(userId);
    }

    public record SignedUp(AccountPrincipal principal, String slug) {}
}
