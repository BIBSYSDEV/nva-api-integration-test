package no.sikt.nva.apitest.cristinservice.person;

import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsClient;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import no.sikt.nva.apitest.base.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("GET " + GetPersonEmploymentsAsThirdPartyApiTest.PERSON_EMPLOYMENTS_PATH)
class GetPersonEmploymentsAsThirdPartyApiTest extends IntegrationTestBase {

  static final String PERSON_EMPLOYMENTS_PATH = "/cristin/person/{identifier}/employment";

  /** Seeded by NVA-end-to-end-testing at Sikt (20754.0.0.0) with the employment-upsert scope. */
  private static final String EMPLOYMENT_CLIENT_SECRET = "ApiTestEmploymentUpsertClientSikt";

  /** Seeded by NVA-end-to-end-testing with the approval-upsert scope only. */
  private static final String APPROVAL_CLIENT_SECRET = "ApiTestApprovalClientUib";

  /**
   * Has employments at Sikt and at several other institutions. The same person as {@code PERSON_ID}
   * in {@code PostPersonsAffiliationsApiTest} in the cristin-api module, which only adds and
   * removes an affiliation at institution 2012.
   */
  private static final String PERSON_EMPLOYED_AT_SIKT_AND_ELSEWHERE = "43419";

  /** Has an employment at UiB (184.0.0.0) only. */
  private static final String PERSON_NOT_EMPLOYED_AT_SIKT = UIB_CREATOR.cristinIdentifier();

  private static final String SIKT_ORGANIZATION_PATTERN =
      ".*/cristin/organization/20754\\.\\d+\\.\\d+\\.\\d+$";
  private static final String HITS_ORGANIZATIONS = "hits.organization";
  private static final String HITS = "hits";

  /** A request without a token is rejected by API Gateway before it reaches the handler. */
  @Test
  @DisplayName("Get employments without token returns Unauthorized")
  @Description
  void shouldReturnUnauthorizedWithoutToken() {
    getEmployments(givenUnauthenticatedJsonRequest(), PERSON_EMPLOYED_AT_SIKT_AND_ELSEWHERE)
        .statusCode(HTTP_UNAUTHORIZED);
  }

  /** A valid client credentials token without the employment-upsert scope is rejected. */
  @Test
  @DisplayName("Get employments with token lacking employment-upsert scope returns Unauthorized")
  @Description
  void shouldReturnUnauthorizedForTokenWithoutEmploymentUpsertScope() {
    getEmployments(
            givenAuthenticatedJsonRequestAsClient(APPROVAL_CLIENT_SECRET),
            PERSON_EMPLOYED_AT_SIKT_AND_ELSEWHERE)
        .statusCode(HTTP_UNAUTHORIZED);
  }

  /**
   * A third party only sees the employments at its own institution, even when the person is
   * employed at other institutions as well.
   */
  @Test
  @DisplayName("Third party gets only the employments at its own institution")
  @Description
  void shouldReturnOnlyEmploymentsAtOwnInstitutionForThirdParty() {
    var organizations =
        getEmployments(
                givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
                PERSON_EMPLOYED_AT_SIKT_AND_ELSEWHERE)
            .statusCode(HTTP_OK)
            .extract()
            .jsonPath()
            .getList(HITS_ORGANIZATIONS, String.class);

    assertThat(organizations).isNotEmpty().allMatch(id -> id.matches(SIKT_ORGANIZATION_PATTERN));
  }

  /** A person with no employments at the third party's institution gives an empty list. */
  @Test
  @DisplayName("Third party gets no employments for a person not employed at its institution")
  @Description
  void shouldReturnNoEmploymentsForPersonNotEmployedAtOwnInstitution() {
    var hits =
        getEmployments(
                givenAuthenticatedJsonRequestAsClient(EMPLOYMENT_CLIENT_SECRET),
                PERSON_NOT_EMPLOYED_AT_SIKT)
            .statusCode(HTTP_OK)
            .extract()
            .jsonPath()
            .getList(HITS);

    assertThat(hits).isEmpty();
  }

  private static ValidatableResponse getEmployments(
      RequestSpecification request, String personIdentifier) {
    return request.when().get(PERSON_EMPLOYMENTS_PATH, personIdentifier).then();
  }
}
