package no.sikt.nva.apitest.project.clinicaltrial;

import static io.restassured.http.Method.PUT;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_NO_CONTENT;
import static java.net.HttpURLConnection.HTTP_PRECON_FAILED;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsUser;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CONTRIBUTOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.project.ProjectFactory.CLINICAL_TRIAL_PATH;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.IF_MATCH_HEADER;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.REPORTABLE_FIELD;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.REPORTABLE_NO;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.REPORTABLE_YES;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.createClinicalTrial;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.createClinicalTrialEligibleProject;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.fetchClinicalTrial;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.fetchEntityTag;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.reportablePayload;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.updateClinicalTrial;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import no.sikt.nva.apitest.project.Project;
import no.sikt.nva.apitest.project.ProjectTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PUT " + CLINICAL_TRIAL_PATH)
class UpdateClinicalTrialTest extends ProjectTestBase {

  private static final int HTTP_PRECONDITION_REQUIRED = 428;
  private static final String NON_EXISTENT_PROJECT_ID = "000000";

  /** Update clinical trial with the entity tag from the preceding fetch returns {@code 204} */
  @Test
  @DisplayName("Update clinical trial with the entity tag from the preceding fetch")
  @Description
  void shouldUpdateClinicalTrialWhenEntityTagMatches() {
    var project = reportableClinicalTrial();

    givenAuthenticatedJsonRequestAsUser(UIB_CREATOR)
        .header(IF_MATCH_HEADER, fetchEntityTag(project, UIB_CREATOR))
        .body(reportablePayload(REPORTABLE_NO))
        .when()
        .put(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_NO_CONTENT);

    var clinicalTrial = fetchClinicalTrial(project, UIB_CREATOR).jsonPath();

    assertThat(clinicalTrial.getString(REPORTABLE_FIELD)).isEqualTo(REPORTABLE_NO);
  }

  /** Update clinical trial without an If-Match header returns {@code 428} */
  @Test
  @DisplayName("Update clinical trial without an If-Match header")
  @Description
  void shouldReturnPreconditionRequiredWhenIfMatchIsMissing() {
    var project = reportableClinicalTrial();

    givenAuthenticatedJsonRequestAsUser(UIB_CREATOR)
        .body(reportablePayload(REPORTABLE_NO))
        .when()
        .put(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_PRECONDITION_REQUIRED);
  }

  /** Update clinical trial with an outdated entity tag returns {@code 412} */
  @Test
  @DisplayName("Update clinical trial with a stale entity tag")
  @Description
  void shouldReturnPreconditionFailedWhenEntityTagIsStale() {
    var project = reportableClinicalTrial();
    var staleEntityTag = fetchEntityTag(project, UIB_CREATOR);
    updateClinicalTrial(project, UIB_CREATOR, REPORTABLE_NO, staleEntityTag);

    givenAuthenticatedJsonRequestAsUser(UIB_CREATOR)
        .header(IF_MATCH_HEADER, staleEntityTag)
        .body(reportablePayload(REPORTABLE_YES))
        .when()
        .put(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_PRECON_FAILED);
  }

  /** Update clinical trial when not the project manager returns {@code 403 Forbidden} */
  @Test
  @DisplayName("Update clinical trial when not the project manager")
  @Description
  void shouldReturnForbiddenWhenNotProjectManager() {
    var project = reportableClinicalTrial();

    givenAuthenticatedJsonRequestAsUser(UIB_CONTRIBUTOR)
        .header(IF_MATCH_HEADER, fetchEntityTag(project, UIB_CREATOR))
        .body(reportablePayload(REPORTABLE_NO))
        .when()
        .put(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_FORBIDDEN);
  }

  /** Update clinical trial when unauthenticated returns {@code 401 Unauthorized} */
  @Test
  @DisplayName("Unauthenticated request returns Unauthorized when updating clinical trial")
  @Description
  void shouldReturnUnauthorizedWhenNotAuthenticated() {
    requestWithPayloadShouldReturnUnauthorized(
        PUT, CLINICAL_TRIAL_PATH, reportablePayload(REPORTABLE_NO), NON_EXISTENT_PROJECT_ID);
  }

  private static Project reportableClinicalTrial() {
    var project = createClinicalTrialEligibleProject(UIB_CREATOR);
    createClinicalTrial(project, UIB_CREATOR, REPORTABLE_YES);
    return project;
  }
}
