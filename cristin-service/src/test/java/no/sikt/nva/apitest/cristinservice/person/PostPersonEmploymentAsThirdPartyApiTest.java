package no.sikt.nva.apitest.cristinservice.person;

import static io.restassured.http.Method.POST;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;
import static java.util.Objects.nonNull;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedCristinJsonRequest;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsClient;
import static no.sikt.nva.apitest.cristinservice.CristinServicePaths.PERSON_EMPLOYMENTS_PATH;

import io.qameta.allure.Description;
import io.restassured.RestAssured;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.util.Map;
import no.sikt.nva.apitest.base.IntegrationTestBase;
import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@DisplayName("POST " + PERSON_EMPLOYMENTS_PATH)
@ExtendWith(SoftAssertionsExtension.class)
class PostPersonEmploymentAsThirdPartyApiTest extends IntegrationTestBase {

  /** Cristin's own API, used only to remove the employment the test creates. */
  private static final String CRISTIN_API_URI = "https://api.cristin-test.uio.no/v2";

  private static final String CRISTIN_PERSON_AFFILIATIONS_PATH = "/persons/{id}/affiliations";
  private static final String CRISTIN_PERSON_AFFILIATION_PATH = "/persons/{id}/affiliations/{uid}";
  private static final String CRISTIN_REPRESENTING_INSTITUTION = "Cristin-Representing-Institution";

  /** Seeded by NVA-end-to-end-testing at Sikt (20754.0.0.0) with the employment-upsert scope. */
  private static final String EMPLOYMENT_CLIENT_SECRET = "ApiTestEmploymentUpsertClientSikt";

  /** Seeded by NVA-end-to-end-testing with the approval-upsert scope only. */
  private static final String APPROVAL_CLIENT_SECRET = "ApiTestApprovalClientUib";

  /**
   * The same person as in {@code GetPersonEmploymentsAsThirdPartyApiTest}. Its existing Sikt
   * employments are at 20754.0.0.0, so the employment created here, at {@link #SIKT_UNIT}, is the
   * only one the cleanup removes.
   */
  private static final String PERSON_IDENTIFIER = "43419";

  private static final String SIKT_INSTITUTION = "20754";
  private static final String SIKT_UNIT = "20754.2.0.0";
  private static final String UIB_UNIT = "184.0.0.0";

  private static final String POSITION_HEAD_ENGINEER =
      "https://api.e2e.nva.aws.unit.no/cristin/position#1087";
  private static final String START_DATE = "2024-01-01T00:00:00Z";
  private static final String END_DATE = "2025-12-31T00:00:00Z";
  private static final double FULL_TIME_EQUIVALENT_PERCENTAGE = 80.0;

  /**
   * Removes the employment at {@link #SIKT_UNIT} left by an earlier run, since Cristin rejects a
   * duplicate employment. It matches on the unit rather than the institution, so the person's other
   * Sikt employments, which the GET tests rely on, are left alone.
   */
  @BeforeAll
  static void cleanup() {
    var affiliationId = findAffiliationIdAtUnit(PERSON_IDENTIFIER, SIKT_UNIT);

    if (nonNull(affiliationId)) {
      givenAuthenticatedCristinJsonRequest()
          .baseUri(CRISTIN_API_URI)
          .header(CRISTIN_REPRESENTING_INSTITUTION, SIKT_INSTITUTION)
          .when()
          .delete(CRISTIN_PERSON_AFFILIATION_PATH, PERSON_IDENTIFIER, affiliationId)
          .then()
          .statusCode(HTTP_OK);
    }
  }

  /** A request without a token is rejected by API Gateway before it reaches the handler. */
  @Test
  @DisplayName("Create employment without token returns Unauthorized")
  @Description
  void shouldReturnUnauthorizedWithoutToken() {
    requestShouldReturnUnauthorized(POST, PERSON_EMPLOYMENTS_PATH, PERSON_IDENTIFIER);
  }

  /** A valid client credentials token without the employment-upsert scope is rejected. */
  @Test
  @DisplayName("Create employment with token lacking employment-upsert scope returns Unauthorized")
  @Description
  void shouldReturnUnauthorizedForTokenWithoutEmploymentUpsertScope() {
    createEmployment(
            givenAuthenticatedJsonRequestAsClient(APPROVAL_CLIENT_SECRET), employment(SIKT_UNIT))
        .statusCode(HTTP_UNAUTHORIZED);
  }

  /** A third party can create an employment at its own institution. */
  @Test
  @DisplayName("Third party creates an employment at its own institution")
  @Description
  void shouldCreateEmploymentAtOwnInstitutionForThirdParty(SoftAssertions softly) {
    var created =
        createEmployment(
                givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
                employment(SIKT_UNIT))
            .statusCode(HTTP_CREATED)
            .extract()
            .jsonPath();

    softly.assertThat(created.getString("id")).isNotBlank();
    softly.assertThat(created.getString("type")).isEqualTo(POSITION_HEAD_ENGINEER);
    softly
        .assertThat(created.getString("organization"))
        .isEqualTo(RestAssured.baseURI + "/cristin/organization/" + SIKT_UNIT);
    softly.assertThat(created.getString("startDate")).isEqualTo(START_DATE);
    softly.assertThat(created.getString("endDate")).isEqualTo(END_DATE);
    softly
        .assertThat(created.getDouble("fullTimeEquivalentPercentage"))
        .isEqualTo(FULL_TIME_EQUIVALENT_PERCENTAGE);
  }

  /** A third party can not create an employment at another institution. */
  @Test
  @DisplayName("Third party creating an employment at another institution returns Forbidden")
  @Description
  void shouldReturnForbiddenWhenThirdPartyCreatesEmploymentAtOtherInstitution() {
    createEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET), employment(UIB_UNIT))
        .statusCode(HTTP_FORBIDDEN);
  }

  private static Map<String, Object> employment(String unit) {
    return Map.of(
        "type", POSITION_HEAD_ENGINEER,
        "organization", unit,
        "startDate", START_DATE,
        "endDate", END_DATE,
        "fullTimeEquivalentPercentage", FULL_TIME_EQUIVALENT_PERCENTAGE);
  }

  private static ValidatableResponse createEmployment(
      RequestSpecification request, Map<String, Object> employment) {
    return request.body(employment).when().post(PERSON_EMPLOYMENTS_PATH, PERSON_IDENTIFIER).then();
  }

  private static String findAffiliationIdAtUnit(String personId, String unitId) {
    return givenAuthenticatedCristinJsonRequest()
        .baseUri(CRISTIN_API_URI)
        .when()
        .get(CRISTIN_PERSON_AFFILIATIONS_PATH, personId)
        .then()
        .statusCode(HTTP_OK)
        .extract()
        .jsonPath()
        .param("unitId", unitId)
        .getString("find { it.affiliation.unit.cristin_unit_id == unitId }.id");
  }
}
