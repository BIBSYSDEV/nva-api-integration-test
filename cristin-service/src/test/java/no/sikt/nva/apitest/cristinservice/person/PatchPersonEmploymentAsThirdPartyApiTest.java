package no.sikt.nva.apitest.cristinservice.person;

import static io.restassured.http.Method.PATCH;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_NO_CONTENT;
import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;
import static java.util.Objects.nonNull;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedCristinJsonRequest;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsClient;
import static no.sikt.nva.apitest.cristinservice.CristinServicePaths.PERSON_EMPLOYMENTS_PATH;
import static no.sikt.nva.apitest.cristinservice.CristinServicePaths.PERSON_EMPLOYMENT_PATH;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.util.HashMap;
import java.util.Map;
import no.sikt.nva.apitest.base.IntegrationTestBase;
import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@DisplayName("PATCH " + PERSON_EMPLOYMENT_PATH)
@ExtendWith(SoftAssertionsExtension.class)
class PatchPersonEmploymentAsThirdPartyApiTest extends IntegrationTestBase {

  /** Cristin's own API, used only to set up the employments the tests update. */
  private static final String CRISTIN_API_URI = "https://api.cristin-test.uio.no/v2";

  private static final String CRISTIN_PERSON_AFFILIATIONS_PATH = "/persons/{id}/affiliations";
  private static final String CRISTIN_PERSON_AFFILIATION_PATH = "/persons/{id}/affiliations/{uid}";
  private static final String CRISTIN_REPRESENTING_INSTITUTION = "Cristin-Representing-Institution";

  /** Seeded by NVA-end-to-end-testing at Sikt (20754.0.0.0) with the employment-upsert scope. */
  private static final String EMPLOYMENT_CLIENT_SECRET = "ApiTestEmploymentUpsertClientSikt";

  /** Seeded by NVA-end-to-end-testing with the approval-upsert scope only. */
  private static final String APPROVAL_CLIENT_SECRET = "ApiTestApprovalClientUib";

  /**
   * The same person as in the GET and POST tests. Its existing Sikt employments are at 20754.0.0.0
   * and the POST test uses 20754.2.0.0, so the employments set up here, at {@link
   * #SIKT_UNIT_FOR_UPDATE} and {@link #SIKT_UNIT_FOR_REMOVING_END_DATE}, are the only ones these
   * tests change.
   */
  private static final String PERSON_IDENTIFIER = "43419";

  private static final String SIKT_INSTITUTION = "20754";
  private static final String SIKT_UNIT_FOR_UPDATE = "20754.3.0.0";
  private static final String SIKT_UNIT_FOR_REMOVING_END_DATE = "20754.4.0.0";
  private static final String UIB_UNIT = "184.0.0.0";

  /**
   * An institution where the person has employments that no other test changes. Used to check that
   * a third party can not update an employment at another institution.
   */
  private static final String OTHER_INSTITUTION = "194";

  /** Not an employment of the person. */
  private static final String UNKNOWN_EMPLOYMENT_IDENTIFIER = "999999999";

  private static final String POSITION_CODE_ASSOCIATE_PROFESSOR = "1011";

  /** vCristin can only read dates with milliseconds, which NVA adds when it calls Cristin. */
  private static final String START_DATE = "2024-01-01T00:00:00Z";

  private static final String CRISTIN_START_DATE = "2024-01-01T00:00:00.000Z";

  private static final String CRISTIN_END_DATE = "2025-12-31T00:00:00.000Z";
  private static final String UPDATED_END_DATE = "2026-06-30T00:00:00Z";

  private static final int FULL_TIME_EQUIVALENT_PERCENTAGE = 80;

  private static final String START_DATE_FIELD = "startDate";
  private static final String END_DATE_FIELD = "endDate";
  private static final String ORGANIZATION_FIELD = "organization";

  private static String employmentToUpdate;
  private static String employmentToRemoveEndDateFrom;
  private static String employmentAtOtherInstitution;

  /**
   * Replaces the employments left by an earlier run with new ones, so each run starts from the same
   * data. It matches on the unit rather than the institution, so the person's other Sikt
   * employments, which the GET tests rely on, are left alone.
   */
  @BeforeAll
  static void setUp() {
    employmentToUpdate = recreateEmploymentAtUnit(SIKT_UNIT_FOR_UPDATE);
    employmentToRemoveEndDateFrom = recreateEmploymentAtUnit(SIKT_UNIT_FOR_REMOVING_END_DATE);
    employmentAtOtherInstitution = findAffiliationIdAtInstitution(OTHER_INSTITUTION);
  }

  /** A request without a token is rejected by API Gateway before it reaches the handler. */
  @Test
  @DisplayName("Update employment without token returns Unauthorized")
  @Description
  void shouldReturnUnauthorizedWithoutToken() {
    requestShouldReturnUnauthorized(
        PATCH, PERSON_EMPLOYMENT_PATH, PERSON_IDENTIFIER, employmentToUpdate);
  }

  /** A valid client credentials token without the employment-upsert scope is rejected. */
  @Test
  @DisplayName("Update employment with token lacking employment-upsert scope returns Unauthorized")
  @Description
  void shouldReturnUnauthorizedForTokenWithoutEmploymentUpsertScope() {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(APPROVAL_CLIENT_SECRET),
            employmentToUpdate,
            Map.of(END_DATE_FIELD, UPDATED_END_DATE))
        .statusCode(HTTP_UNAUTHORIZED);
  }

  /** A third party can update an employment at its own institution. Other fields are kept. */
  @Test
  @DisplayName("Third party updates an employment at its own institution")
  @Description
  void shouldUpdateEmploymentAtOwnInstitutionForThirdParty(SoftAssertions softly) {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
            employmentToUpdate,
            Map.of(END_DATE_FIELD, UPDATED_END_DATE))
        .statusCode(HTTP_NO_CONTENT);

    var employment = fetchEmployment(employmentToUpdate);
    softly.assertThat(employment.get(END_DATE_FIELD)).isEqualTo(UPDATED_END_DATE);
    softly.assertThat(employment.get(START_DATE_FIELD)).isEqualTo(START_DATE);
  }

  /** {@code endDate} is the only field a third party can set to null, which removes it. */
  @Test
  @DisplayName("Third party removes the end date of an employment by sending null")
  @Description
  void shouldRemoveEndDateWhenThirdPartySendsNullEndDate() {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
            employmentToRemoveEndDateFrom,
            nullValueFor(END_DATE_FIELD))
        .statusCode(HTTP_NO_CONTENT);

    assertThat(fetchEmployment(employmentToRemoveEndDateFrom).get(END_DATE_FIELD)).isNull();
  }

  /** A third party can not remove data, so null for any field other than endDate is rejected. */
  @Test
  @DisplayName("Third party sending null for a field other than endDate returns Bad Request")
  @Description
  void shouldReturnBadRequestWhenThirdPartySendsNullForOtherFieldThanEndDate() {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
            employmentToUpdate,
            nullValueFor(START_DATE_FIELD))
        .statusCode(HTTP_BAD_REQUEST);
  }

  /** A third party can not move an employment to another institution. */
  @Test
  @DisplayName("Third party moving an employment to another institution returns Forbidden")
  @Description
  void shouldReturnForbiddenWhenThirdPartyMovesEmploymentToOtherInstitution() {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
            employmentToUpdate,
            Map.of(ORGANIZATION_FIELD, UIB_UNIT))
        .statusCode(HTTP_FORBIDDEN);
  }

  /** A third party can not update an employment at another institution. */
  @Test
  @DisplayName("Third party updating an employment at another institution returns Forbidden")
  @Description
  void shouldReturnForbiddenWhenThirdPartyUpdatesEmploymentAtOtherInstitution() {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
            employmentAtOtherInstitution,
            Map.of(END_DATE_FIELD, UPDATED_END_DATE))
        .statusCode(HTTP_FORBIDDEN);
  }

  /** An employment the person does not have is not found. */
  @Test
  @DisplayName("Third party updating an unknown employment returns Not Found")
  @Description
  void shouldReturnNotFoundWhenThirdPartyUpdatesUnknownEmployment() {
    updateEmployment(
            givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
            UNKNOWN_EMPLOYMENT_IDENTIFIER,
            Map.of(END_DATE_FIELD, UPDATED_END_DATE))
        .statusCode(HTTP_NOT_FOUND);
  }

  private static ValidatableResponse updateEmployment(
      RequestSpecification request, String employmentIdentifier, Map<String, Object> body) {
    return request
        .body(body)
        .when()
        .patch(PERSON_EMPLOYMENT_PATH, PERSON_IDENTIFIER, employmentIdentifier)
        .then();
  }

  // Map.of does not allow null values.
  private static Map<String, Object> nullValueFor(String field) {
    var body = new HashMap<String, Object>();
    body.put(field, null);
    return body;
  }

  /** The employment as the third party sees it through the GET endpoint. */
  private static Map<String, Object> fetchEmployment(String employmentIdentifier) {
    return givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET)
        .when()
        .get(PERSON_EMPLOYMENTS_PATH, PERSON_IDENTIFIER)
        .then()
        .statusCode(HTTP_OK)
        .extract()
        .jsonPath()
        .param("idSuffix", "/employment/" + employmentIdentifier)
        .getMap("hits.find { it.id.endsWith(idSuffix) }");
  }

  private static String recreateEmploymentAtUnit(String unit) {
    var existing = findAffiliationIdAtUnit(unit);
    if (nonNull(existing)) {
      deleteAffiliation(existing);
    }
    createAffiliation(unit);
    return findAffiliationIdAtUnit(unit);
  }

  private static void createAffiliation(String unit) {
    givenAuthenticatedCristinJsonRequest()
        .baseUri(CRISTIN_API_URI)
        .header(CRISTIN_REPRESENTING_INSTITUTION, SIKT_INSTITUTION)
        .body(
            Map.of(
                "affiliation", Map.of("unit", Map.of("cristin_unit_id", unit)),
                "position", Map.of("code", POSITION_CODE_ASSOCIATE_PROFESSOR),
                "start_date", CRISTIN_START_DATE,
                "end_date", CRISTIN_END_DATE,
                "fte_percentage", FULL_TIME_EQUIVALENT_PERCENTAGE))
        .when()
        .post(CRISTIN_PERSON_AFFILIATIONS_PATH, PERSON_IDENTIFIER)
        .then()
        .statusCode(HTTP_CREATED);
  }

  private static void deleteAffiliation(String affiliationId) {
    givenAuthenticatedCristinJsonRequest()
        .baseUri(CRISTIN_API_URI)
        .header(CRISTIN_REPRESENTING_INSTITUTION, SIKT_INSTITUTION)
        .when()
        .delete(CRISTIN_PERSON_AFFILIATION_PATH, PERSON_IDENTIFIER, affiliationId)
        .then()
        .statusCode(HTTP_OK);
  }

  private static String findAffiliationIdAtUnit(String unit) {
    return fetchAffiliations()
        .param("unit", unit)
        .getString("find { it.affiliation.unit.cristin_unit_id == unit }.id");
  }

  private static String findAffiliationIdAtInstitution(String institution) {
    return fetchAffiliations()
        .param("institution", institution)
        .getString("find { it.affiliation.institution.cristin_institution_id == institution }.id");
  }

  private static JsonPath fetchAffiliations() {
    return givenAuthenticatedCristinJsonRequest()
        .baseUri(CRISTIN_API_URI)
        .when()
        .get(CRISTIN_PERSON_AFFILIATIONS_PATH, PERSON_IDENTIFIER)
        .then()
        .statusCode(HTTP_OK)
        .extract()
        .jsonPath();
  }
}
