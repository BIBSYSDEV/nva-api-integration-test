package no.sikt.nva.apitest.cristinapi.keywords;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.KEYWORD_PATH;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("GET " + KEYWORD_PATH)
class GetKeywordApiTest extends CristinApiTestBase {

  private static final String LANG = "lang";
  private static final String KEYWORD_ID = "1197";

  /** Returns a keyword and status {@code 200 Ok} */
  @Test
  @DisplayName("Returns a keyword")
  @Description
  void shouldReturnKeyword() {

    var keywordResponse =
        givenUnauthenticatedJsonRequest()
            .when()
            .get(KEYWORD_PATH, KEYWORD_ID)
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .jsonPath();

    assertThat(keywordResponse.getString("name.en")).isEqualTo("Educational management");
  }

  /** Returns a keyword in norwegian and status {@code 200 Ok} */
  @Test
  @DisplayName("Returns a keyword in norwegian")
  @Description
  void shouldReturnKeywordInNorwegianWithNbLanguageCode() {

    var keywordResponse =
        givenUnauthenticatedJsonRequest()
            .param(LANG, "nb")
            .when()
            .get(KEYWORD_PATH, KEYWORD_ID)
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .jsonPath();

    assertThat(keywordResponse.getString("name.nb")).isEqualTo("Utdanningsledelse");
  }

  /** Non-existant keyword id returns status {@code 404 Not Found} */
  @Test
  @DisplayName("Non-existant keyword id returns Not Found")
  @Description
  void shouldReturnNotFoundWithNonExistantKeywordId() {

    givenUnauthenticatedJsonRequest()
        .when()
        .get(KEYWORD_PATH, "1")
        .then()
        .statusCode(HTTP_NOT_FOUND);
  }

  /** Incorrect language code returns status {@code 400 Bad Request} */
  @Test
  @DisplayName("Incorrect language code returns status Bad Request")
  @Description
  void shouldReturnBadRequestWithIncorrectLanguageCode() {

    givenUnauthenticatedJsonRequest()
        .param(LANG, "aa")
        .when()
        .get(KEYWORD_PATH, KEYWORD_ID)
        .then()
        .statusCode(HTTP_BAD_REQUEST);
  }
}
