package com.meuquarto.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Envia o token CSRF como o app web: lê o cookie XSRF-TOKEN de GET /api/auth/csrf e devolve em cookie e header.
 * Não usar o csrf() do spring-security-test: ele troca o repositório de token do CsrfFilter e vaza para outros testes.
 */
public final class RealCsrf {

    private RealCsrf() {}

    public static RequestPostProcessor token(MockMvc mvc) throws Exception {
        Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        if (xsrf == null) {
            throw new IllegalStateException("GET /api/auth/csrf did not set the XSRF-TOKEN cookie");
        }
        return request -> {
            List<Cookie> cookies = new ArrayList<>(request.getCookies() == null ? List.of() : Arrays.asList(request.getCookies()));
            cookies.add(xsrf);
            request.setCookies(cookies.toArray(Cookie[]::new));
            request.addHeader("X-XSRF-TOKEN", xsrf.getValue());
            return request;
        };
    }
}
