package no.sikt.nva.apitest.cristinapi.keywords;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_OK;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_ARRAY_ITEMS;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.KEYWORDS_PATH;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import io.qameta.allure.Description;
import java.util.Map;
import java.util.stream.Stream;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("GET " + KEYWORDS_PATH + "?{parameters}")
class FetchKeywordsApiTest extends CristinApiTestBase {

  private static final String FOO = "foo";
  private static final String LANG = "lang";
  private static final String NB = "nb";

  /** Fetch keywords return list of keywords and status {@code 200 Ok} */
  @ParameterizedTest
  @MethodSource("fetchKeywordsParametersProvider")
  @DisplayName("Fetch keywords return list of keywords")
  @Description
  void shouldReturnListOfKeywords(Map<String, String> parameters, String expectedFile) {
    var keywordsResponse =
        givenUnauthenticatedJsonRequest()
            .queryParams(parameters)
            .when()
            .get(KEYWORDS_PATH)
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .asString();

    var expectedResponse = readResourceFileAsString("keywords/" + expectedFile);
    assertThatJson(keywordsResponse).when(IGNORING_EXTRA_ARRAY_ITEMS).isEqualTo(expectedResponse);
  }

  private static Stream<Arguments> fetchKeywordsParametersProvider() {
    return Stream.of(
        argumentSet(NAME, Map.of(NAME, FOO), "keywords_response.json"),
        argumentSet(
            NAME + LABEL_SEPARATOR + PER_PAGE,
            Map.of(NAME, FOO, PER_PAGE, "10"),
            "keywords_per_page_response.json"),
        argumentSet(
            NAME + LABEL_SEPARATOR + PER_PAGE + LABEL_SEPARATOR + PAGE + " = 2",
            Map.of(NAME, FOO, PER_PAGE, "10", PAGE, "2"),
            "keywords_per_page_page_2_response.json"),
        argumentSet(
            NAME + LABEL_SEPARATOR + LANG + " = 'nb'",
            Map.of(NAME, FOO, LANG, NB),
            "keywords_lang_nb_response.json"));
  }

  /** Fetch with invalid parameters returns {@code 400 Bad Request} */
  @Test
  @DisplayName("Fetch with invalid parameters returns Bad Request")
  @Description
  void shouldReturnBadRequestWithInvalidParameter() {
    givenUnauthenticatedJsonRequest()
        .queryParam("invalid", "parameter")
        .when()
        .get(KEYWORDS_PATH)
        .then()
        .statusCode(HTTP_BAD_REQUEST);
  }
}
