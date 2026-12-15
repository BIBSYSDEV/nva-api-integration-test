package no.sikt.nva.apitest.cristinapi.keywords;

import static io.restassured.http.Method.POST;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedCristinJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.KEYWORDS_PATH;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import java.util.Map;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("POST " + KEYWORDS_PATH)
class PostKeywordApiTest extends CristinApiTestBase {

  /** Creates keyword and returns status {@code 200 Ok} */
  @Test
  @Disabled("Disabled to avoid creating too many keywords in Cristin test")
  @DisplayName("Creates keyword")
  @Description
  void shouldCreateKeyword() {

    var payload = Map.of(NAME, Map.of("en", "Api test english " + System.currentTimeMillis()));

    var createKeywordResponse =
        givenAuthenticatedCristinJsonRequest()
            .body(payload)
            .when()
            .post(KEYWORDS_PATH)
            .then()
            .statusCode(HTTP_CREATED)
            .extract()
            .jsonPath();

    assertThat(createKeywordResponse.getString("name.en")).startsWith("Api test english");
  }

  /** Invalid payload returns status {@code 400 Bad Request} */
  @Test
  @DisplayName("Create keyword with invalid payload returns Bad Request")
  @Description
  void shouldReturnBadRequestWithInvalidPayload() {

    var invalidPayload = Map.of("invalid", "payload");

    givenAuthenticatedCristinJsonRequest()
        .body(invalidPayload)
        .when()
        .post(KEYWORDS_PATH)
        .then()
        .statusCode(HTTP_BAD_REQUEST);
  }

  /** Create keyword when unauthenticated returns {@code 401 Unauthorized} */
  @Test
  @DisplayName("Create keyword when unauthenticated returns Unauthorized")
  void shouldReturnUnauthorizedWhenNotAuthenticated() {

    Map<String, Object> dummyPayload = Map.of(NAME, Map.of("en", "dummy"));

    requestWithPayloadShouldReturnUnauthorized(POST, KEYWORDS_PATH, dummyPayload);
  }
}
