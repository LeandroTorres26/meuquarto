package com.meuquarto.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.meuquarto.media.application.MediaSnapshots;
import com.meuquarto.media.domain.ActivityEntry;
import com.meuquarto.media.domain.ActivityProvider;
import com.meuquarto.media.domain.ActivitySnapshot;
import com.meuquarto.media.domain.ActivityType;
import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.profile.application.ProfileCollection;
import com.meuquarto.shared.domain.MediaCategory;
import com.meuquarto.support.RealCsrf;
import com.meuquarto.support.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Contas vinculadas com PostgreSQL real e um provider falso no registry. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, LinkedAccountsApiTests.FakeProviders.class})
class LinkedAccountsApiTests {

    private static final String PASSWORD = "cavalo bateria grampo";

    @TestConfiguration
    static class FakeProviders {

        @Bean
        @Order(Ordered.HIGHEST_PRECEDENCE) // vem antes do bean real do Letterboxd, que usa o mesmo id
        ActivityProvider fakeActivityProvider() {
            return new FakeActivityProvider();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ProfileCollection collection;

    @Autowired
    MediaSnapshots snapshots;

    @Autowired
    @Qualifier("fakeActivityProvider")
    ActivityProvider provider;

    @AfterEach
    void cleanUp() {
        ((FakeActivityProvider) provider).reset();
        jdbc.update("delete from users");
        jdbc.update("delete from spring_session");
    }

    private Cookie signUp(String email, String slug) throws Exception {
        return mvc.perform(post("/api/auth/signup").with(RealCsrf.token(mvc)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\",\"slug\":\"%s\"}".formatted(email, PASSWORD, slug)))
                .andExpect(status().isCreated()).andReturn().getResponse().getCookie("SESSION");
    }

    private ResultActions link(Cookie session, String provider, String username) throws Exception {
        return mvc.perform(post("/api/linked-accounts").cookie(session).with(RealCsrf.token(mvc))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"provider\":\"%s\",\"username\":\"%s\"}".formatted(provider, username)));
    }

    private long linkLetterboxd(Cookie session, String username) throws Exception {
        String body = link(session, "LETTERBOXD", username).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private int checks() {
        return ((FakeActivityProvider) provider).checks.get();
    }

    @Test
    void linkingValidatesNormalizesAndStoresOnlyTheUsername() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");

        link(session, "LETTERBOXD", "  Leandro_01 ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.provider").value("LETTERBOXD"))
                .andExpect(jsonPath("$.username").value("leandro_01"))
                .andExpect(jsonPath("$.profileUrl").value("https://letterboxd.com/leandro_01/"))
                .andExpect(jsonPath("$.syncs").value(true))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lastSyncedAt").isString())
                .andExpect(jsonPath("$.lastError").doesNotExist());

        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isEqualTo(1);
    }

    @Test
    void linkingRunsTheFirstSyncAtOnceAndTheResponseShowsIt() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        CatalogEntry movie = new CatalogEntry(MediaCategory.MOVIE, "FAKE", "603", "Matrix", 1999, null, false);
        FakeActivityProvider fake = (FakeActivityProvider) provider;
        fake.activity.put("leandro", new ActivitySnapshot(List.of(
                new ActivityEntry(movie, ActivityType.FINISHED, Instant.parse("2026-01-10T20:00:00Z")))));

        link(session, "LETTERBOXD", "leandro").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lastSyncedAt").isString())
                .andExpect(jsonPath("$.nextManualSyncAt").isString());

        assertThat(fake.fetched).containsExactly("leandro");
        assertThat(jdbc.queryForObject("select count(*) from collection_items", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select status || ':' || items_count from sync_runs", String.class))
                .isEqualTo("SUCCESS:1");
    }

    @Test
    void aProviderFailureOnTheFirstSyncStillLinksAndRecordsTheFailure() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        FakeActivityProvider fake = (FakeActivityProvider) provider;
        fake.failing.add("leandro");

        link(session, "LETTERBOXD", "leandro").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.lastError").value("PROVIDER_UNAVAILABLE"))
                .andExpect(jsonPath("$.lastSyncedAt").doesNotExist());

        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select status || ':' || error from sync_runs", String.class))
                .isEqualTo("FAILED:PROVIDER_UNAVAILABLE");
        assertThat(jdbc.queryForObject("select count(*) from collection_items", Integer.class)).isZero();
    }

    @Test
    void aProfileHasOneAccountPerProvider() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        linkLetterboxd(session, "leandro");
        int checksBefore = checks();

        link(session, "LETTERBOXD", "other_name").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_LINKED"));

        assertThat(checks()).isEqualTo(checksBefore);
        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isEqualTo(1);
    }

    @Test
    void twoUsersCanLinkTheSameUsername() throws Exception {
        Cookie ana = signUp("a@example.com", "ana");
        Cookie bia = signUp("b@example.com", "bia");

        linkLetterboxd(ana, "leandro");
        linkLetterboxd(bia, "leandro");
    }

    @Test
    void anAccountThatDoesNotExistOnThePlatformIsRefused() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");

        link(session, "LETTERBOXD", "ghost").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ACCOUNT_NOT_FOUND_ON_PROVIDER"));
        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isZero();
    }

    @Test
    void aPlatformThatCannotAnswerIsReportedAsUnavailable() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");

        link(session, "LETTERBOXD", "down").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("PROVIDER_UNAVAILABLE"));
    }

    @Test
    void aPlatformWhoseProviderHasNoKeyIsUnavailable() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");

        link(session, "MYANIMELIST", "leandro").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("PROVIDER_UNAVAILABLE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../admin", "a?b=c", "a#frag", "x@evil.com", "a/b", "a b", "a%2fb", "ＬＥＡＮ", "caf\\u00e9",
            "a", "this_username_is_way_too_long", "http://evil.example/x", "a\\nb", "a.b"})
    void aMalformedUsernameIsRefusedBeforeAnyRequestToThePlatform(String username) throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        int checksBefore = checks();

        link(session, "LETTERBOXD", username).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_USERNAME"));

        assertThat(checks()).isEqualTo(checksBefore);
        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isZero();
    }

    @Test
    void aVeryLongOrBlankUsernameIsRefusedByValidation() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        int checksBefore = checks();

        link(session, "LETTERBOXD", "a".repeat(5000)).andExpect(status().isBadRequest());
        link(session, "LETTERBOXD", "   ").andExpect(status().isBadRequest());
        mvc.perform(post("/api/linked-accounts").cookie(session).with(RealCsrf.token(mvc))
                .contentType(MediaType.APPLICATION_JSON).content("{\"provider\":\"NOPE\",\"username\":\"leandro\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/linked-accounts").cookie(session).with(RealCsrf.token(mvc))
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"leandro\"}"))
                .andExpect(status().isBadRequest());

        assertThat(checks()).isEqualTo(checksBefore);
    }

    @Test
    void theOwnerIsTheSessionNotTheBody() throws Exception {
        Cookie ana = signUp("a@example.com", "ana");
        Cookie bia = signUp("b@example.com", "bia");
        mvc.perform(post("/api/linked-accounts").cookie(ana).with(RealCsrf.token(mvc))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"provider\":\"LETTERBOXD\",\"username\":\"leandro\",\"profileId\":999,\"userId\":1}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/linked-accounts").cookie(bia)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/linked-accounts").cookie(ana)).andExpect(jsonPath("$.length()").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"BACKLOGGD", "TRAKT", "STORYGRAPH"})
    void aLinkOnlyPlatformIsLinkedByFormatAloneWithAServerBuiltProfileUrl(String platform) throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        int checksBefore = checks();

        link(session, platform, "  Leandro.T-01 ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.provider").value(platform))
                .andExpect(jsonPath("$.username").value("Leandro.T-01"))
                .andExpect(jsonPath("$.syncs").value(false))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lastSyncedAt").doesNotExist())
                .andExpect(jsonPath("$.profileUrl").value(containsString("Leandro.T-01")));

        assertThat(jdbc.queryForObject("select count(*) from sync_runs", Integer.class)).isZero();
        assertThat(checks()).isEqualTo(checksBefore);
        mvc.perform(get("/api/linked-accounts").cookie(session)).andExpect(jsonPath("$.length()").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../admin", "..", ".", "a?b=c", "a#frag", "x@evil.com", "a/b", "a b", "a%2fb", "caf\\u00e9",
            "http://evil.example/x", "a\\r\\nb", "this_username_is_longer_than_forty_characters"})
    void aMalformedLinkOnlyUsernameIsRefused(String username) throws Exception {
        Cookie session = signUp("a@example.com", "leandro");

        link(session, "BACKLOGGD", username).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_USERNAME"));

        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isZero();
    }

    @Test
    void aLinkOnlyPlatformIsLinkedOncePerProfileAndCanBeUnlinked() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        String body = link(session, "TRAKT", "leandro").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        link(session, "TRAKT", "other").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_LINKED"));
        mvc.perform(delete("/api/linked-accounts/" + id).cookie(session).with(RealCsrf.token(mvc)))
                .andExpect(status().isNoContent());
        link(session, "TRAKT", "leandro").andExpect(status().isCreated());
    }

    @Test
    void syncNowOnALinkOnlyAccountIsRefusedAndAnotherUserSeesItAsMissing() throws Exception {
        Cookie ana = signUp("a@example.com", "ana");
        Cookie bia = signUp("b@example.com", "bia");
        String body = link(ana, "STORYGRAPH", "ana").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(post("/api/linked-accounts/" + id + "/sync").cookie(ana).with(RealCsrf.token(mvc)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("SYNC_NOT_SUPPORTED"));
        mvc.perform(post("/api/linked-accounts/" + id + "/sync").cookie(bia).with(RealCsrf.token(mvc)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("LINKED_ACCOUNT_NOT_FOUND"));
        mvc.perform(post("/api/linked-accounts/" + id + "/sync").with(RealCsrf.token(mvc)))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from sync_runs", Integer.class)).isZero();
    }

    @Test
    void theProfileUrlOfAnAccountComesFromTheStoredUsernameNeverFromTheBody() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        mvc.perform(post("/api/linked-accounts").cookie(session).with(RealCsrf.token(mvc))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"provider\":\"BACKLOGGD\",\"username\":\"leandro\",\"profileUrl\":\"https://evil.example/\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profileUrl").value("https://backloggd.com/u/leandro/"));
    }

    @Test
    void listingShowsOnlyTheOwnersAccounts() throws Exception {
        Cookie ana = signUp("a@example.com", "ana");
        Cookie bia = signUp("b@example.com", "bia");
        linkLetterboxd(ana, "ana_l");
        linkLetterboxd(bia, "bia_l");

        mvc.perform(get("/api/linked-accounts").cookie(ana)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("ana_l"))
                .andExpect(jsonPath("$[0].provider").value("LETTERBOXD"));
    }

    @Test
    void unlinkingDeletesTheAccount() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        long id = linkLetterboxd(session, "leandro");

        mvc.perform(delete("/api/linked-accounts/" + id).cookie(session).with(RealCsrf.token(mvc)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/linked-accounts").cookie(session)).andExpect(jsonPath("$.length()").value(0));
        linkLetterboxd(session, "leandro");
    }

    @Test
    void anotherUsersAccountLooksLikeAMissingOne() throws Exception {
        Cookie ana = signUp("a@example.com", "ana");
        Cookie bia = signUp("b@example.com", "bia");
        long id = linkLetterboxd(ana, "ana_l");

        mvc.perform(delete("/api/linked-accounts/" + id).cookie(bia).with(RealCsrf.token(mvc)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("LINKED_ACCOUNT_NOT_FOUND"));
        mvc.perform(delete("/api/linked-accounts/987654").cookie(bia).with(RealCsrf.token(mvc)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("LINKED_ACCOUNT_NOT_FOUND"));

        mvc.perform(get("/api/linked-accounts").cookie(ana)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void fr16UnlinkingKeepsHighlightedAndNotedItemsAsManualAndDropsTheRest() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        long userId = jdbc.queryForObject("select id from users where email = 'a@example.com'", Long.class);
        long profileId = jdbc.queryForObject("select id from profiles where user_id = ?", Long.class, userId);
        long accountId = linkLetterboxd(session, "leandro");

        long onlySynced = synced(profileId, accountId, "1");
        long highlighted = synced(profileId, accountId, "2");
        long noted = synced(profileId, accountId, "3");
        long alsoManual = synced(profileId, accountId, "4");
        jdbc.update("insert into collection_item_sources (collection_item_id, source) values (?, 'MANUAL')", alsoManual);
        mvc.perform(post("/api/highlights").cookie(session).with(RealCsrf.token(mvc)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"category\":\"MOVIE\",\"collectionItemId\":" + itemId(profileId, "2") + "}"))
                .andExpect(status().isCreated());
        mvc.perform(patch("/api/collection/" + itemId(profileId, "3")).cookie(session).with(RealCsrf.token(mvc))
                .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"rever\"}")).andExpect(status().isOk());

        mvc.perform(delete("/api/linked-accounts/" + accountId).cookie(session).with(RealCsrf.token(mvc)))
                .andExpect(status().isNoContent());

        assertThat(sourcesOf(profileId, "1")).isNull();
        assertThat(sourcesOf(profileId, "2")).containsExactly("MANUAL");
        assertThat(sourcesOf(profileId, "3")).containsExactly("MANUAL");
        assertThat(sourcesOf(profileId, "4")).containsExactly("MANUAL");
        assertThat(jdbc.queryForObject("select count(*) from collection_item_sources where linked_account_id is not null",
                Integer.class)).isZero();
        assertThat(onlySynced + highlighted + noted + alsoManual).isPositive();
    }

    @Test
    void fr16ItemsOfAnotherUsersSameWorkAreNotAffected() throws Exception {
        Cookie ana = signUp("a@example.com", "ana");
        Cookie bia = signUp("b@example.com", "bia");
        long anaProfile = profileOf("a@example.com");
        long biaProfile = profileOf("b@example.com");
        long anaAccount = linkLetterboxd(ana, "ana_l");
        long biaAccount = linkLetterboxd(bia, "bia_l");
        synced(anaProfile, anaAccount, "1");
        synced(biaProfile, biaAccount, "1");

        mvc.perform(delete("/api/linked-accounts/" + anaAccount).cookie(ana).with(RealCsrf.token(mvc)))
                .andExpect(status().isNoContent());

        assertThat(sourcesOf(anaProfile, "1")).isNull();
        assertThat(sourcesOf(biaProfile, "1")).containsExactly("LETTERBOXD");
    }

    @Test
    void deletingTheUserDeletesTheirLinkedAccounts() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");
        linkLetterboxd(session, "leandro");

        jdbc.update("delete from users");

        assertThat(jdbc.queryForObject("select count(*) from linked_accounts", Integer.class)).isZero();
    }

    @Test
    void anonymousCallsAreRefused() throws Exception {
        mvc.perform(get("/api/linked-accounts")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/linked-accounts").with(RealCsrf.token(mvc)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"provider\":\"LETTERBOXD\",\"username\":\"leandro\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/linked-accounts/1").with(RealCsrf.token(mvc))).andExpect(status().isUnauthorized());
    }

    @Test
    void changesWithoutACsrfTokenAreRefused() throws Exception {
        Cookie session = signUp("a@example.com", "leandro");

        mvc.perform(post("/api/linked-accounts").cookie(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"provider\":\"LETTERBOXD\",\"username\":\"leandro\"}")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/linked-accounts/1").cookie(session)).andExpect(status().isForbidden());
    }

    private long profileOf(String email) {
        return jdbc.queryForObject("select p.id from profiles p join users u on u.id = p.user_id where u.email = ?",
                Long.class, email);
    }

    private long synced(long profileId, long accountId, String externalId) {
        long mediaId = snapshots.snapshot(
                new CatalogEntry(MediaCategory.MOVIE, "FAKE", externalId, "Work " + externalId, 2000, null, false)).id();
        collection.recordSyncedItem(profileId, MediaCategory.MOVIE, mediaId, "LETTERBOXD", accountId);
        return itemId(profileId, externalId);
    }

    private long itemId(long profileId, String externalId) {
        return jdbc.queryForObject("""
                select i.id from collection_items i join media_items m on m.id = i.media_item_id
                where i.profile_id = ? and m.external_id = ?""", Long.class, profileId, externalId);
    }

    private List<String> sourcesOf(long profileId, String externalId) {
        List<Long> ids = jdbc.queryForList("""
                select i.id from collection_items i join media_items m on m.id = i.media_item_id
                where i.profile_id = ? and m.external_id = ?""", Long.class, profileId, externalId);
        if (ids.isEmpty()) {
            return null;
        }
        return jdbc.queryForList("select source from collection_item_sources where collection_item_id = ? order by source",
                String.class, ids.getFirst());
    }
}
