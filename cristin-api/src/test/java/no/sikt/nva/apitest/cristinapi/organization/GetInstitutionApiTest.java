package no.sikt.nva.apitest.cristinapi.organization;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.INSTITUTION_PATH;

import io.qameta.allure.Description;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("GET " + INSTITUTION_PATH)
class GetInstitutionApiTest extends CristinApiTestBase {

  /** Get institution returns institution and status {@code 200 Ok} */
  @Test
  @DisplayName("Returns institution")
  @Description
  void shouldGetInstitution() {

    var institutionResponse =
        givenUnauthenticatedJsonRequest()
            .queryParam("lang", "en,nb")
            .when()
            .get(INSTITUTION_PATH, "7502")
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .asString();

    var expectedResponse = readResourceFileAsString("organizations/get_institution_response.json");
    assertThatJson(institutionResponse).isEqualTo(expectedResponse);
  }

  /** Get institution with non-existing institution id returns status {@code 404 Not Found} */
  @Test
  @DisplayName("Get institution with non-existing institution id returns status Not Found")
  @Description
  void shouldReturnNotFoundWithNonExistingInstitutionId() {
    givenUnauthenticatedJsonRequest()
        .when()
        .get(INSTITUTION_PATH, "1234567890")
        .then()
        .statusCode(HTTP_NOT_FOUND);
  }

  /** Get Institution with invalid institution id returns {@code 400 Bad Request} */
  @Test
  @DisplayName("Get Institution with invalid institution id returns Bad Request")
  @Description
  void shouldReturnBadRequestWithInvalidInstitutionId() {
    givenUnauthenticatedJsonRequest()
        .when()
        .get(INSTITUTION_PATH, "invalid")
        .then()
        .statusCode(HTTP_BAD_REQUEST);
  }
}
