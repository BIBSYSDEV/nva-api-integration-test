package no.sikt.nva.apitest.cristinapi.fundings;

import static java.net.HttpURLConnection.HTTP_OK;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_ARRAY_ITEMS;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.FUNDINGS_SOURCES_PATH;

import io.qameta.allure.Description;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("GET " + FUNDINGS_SOURCES_PATH)
class GetFundingsSourcesApiTest extends CristinApiTestBase {

  /** Returns list of funding sources and status {@code 200 Ok} */
  @Test
  @DisplayName("Returns list of funding sources")
  @Description
  void shouldReturnListOfFundingSources() {

    var fundingSourcesResponse =
        givenUnauthenticatedJsonRequest()
            .queryParam("lang", "nb,en")
            .when()
            .get(FUNDINGS_SOURCES_PATH)
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .asString();

    var expectedFundingSources = readResourceFileAsString("fundings/sources.json");
    assertThatJson(fundingSourcesResponse)
        .when(IGNORING_EXTRA_ARRAY_ITEMS, IGNORING_ARRAY_ORDER)
        .isEqualTo(expectedFundingSources);
  }
}
