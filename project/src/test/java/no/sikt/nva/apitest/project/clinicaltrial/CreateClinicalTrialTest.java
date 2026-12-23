package no.sikt.nva.apitest.project.clinicaltrial;

import static io.restassured.http.Method.POST;
import static java.net.HttpURLConnection.HTTP_CONFLICT;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsUser;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CONTRIBUTOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.project.ProjectFactory.CLINICAL_TRIAL_PATH;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.DETAIL_FIELD;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.REPORTABLE_FIELD;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.REPORTABLE_YES;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.createClinicalTrial;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.createClinicalTrialEligibleProject;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.fetchClinicalTrial;
import static no.sikt.nva.apitest.project.clinicaltrial.ClinicalTrials.reportablePayload;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import no.sikt.nva.apitest.project.ProjectTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("POST " + CLINICAL_TRIAL_PATH)
class CreateClinicalTrialTest extends ProjectTestBase {

  private static final String ALREADY_EXISTS_DETAIL = "Project already has a clinical trial";
  private static final String NON_EXISTENT_PROJECT_ID = "000000";

  /** Create clinical trial as project manager returns {@code 201 Created} */
  @Test
  @DisplayName("Create clinical trial when project manager")
  @Description
  void shouldCreateClinicalTrialWhenProjectManager() {
    var project = createClinicalTrialEligibleProject(UIB_CREATOR);

    givenAuthenticatedJsonRequestAsUser(UIB_CREATOR)
        .body(reportablePayload(REPORTABLE_YES))
        .when()
        .post(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_CREATED);

    var clinicalTrial = fetchClinicalTrial(project, UIB_CREATOR).jsonPath();

    assertThat(clinicalTrial.getString(REPORTABLE_FIELD)).isEqualTo(REPORTABLE_YES);
  }

  /** Create clinical trial when the project already has one returns {@code 409 Conflict} */
  @Test
  @DisplayName("Create clinical trial when the project already has one")
  @Description
  void shouldReturnConflictWhenProjectAlreadyHasClinicalTrial() {
    var project = createClinicalTrialEligibleProject(UIB_CREATOR);
    createClinicalTrial(project, UIB_CREATOR, REPORTABLE_YES);

    var problem =
        givenAuthenticatedJsonRequestAsUser(UIB_CREATOR)
            .body(reportablePayload(REPORTABLE_YES))
            .when()
            .post(CLINICAL_TRIAL_PATH, project.projectIdentifier())
            .then()
            .statusCode(HTTP_CONFLICT)
            .extract()
            .jsonPath();

    assertThat(problem.getString(DETAIL_FIELD)).isEqualTo(ALREADY_EXISTS_DETAIL);
  }

  /** Create clinical trial when not the project manager returns {@code 403 Forbidden} */
  @Test
  @DisplayName("Create clinical trial when not the project manager")
  @Description
  void shouldReturnForbiddenWhenNotProjectManager() {
    var project = createClinicalTrialEligibleProject(UIB_CREATOR);

    requestWithPayloadShouldReturnForbidden(
        POST,
        UIB_CONTRIBUTOR,
        CLINICAL_TRIAL_PATH,
        reportablePayload(REPORTABLE_YES),
        project.projectIdentifier());
  }

  /** Create clinical trial when unauthenticated returns {@code 401 Unauthorized} */
  @Test
  @DisplayName("Unauthenticated request returns Unauthorized when creating clinical trial")
  @Description
  void shouldReturnUnauthorizedWhenNotAuthenticated() {
    requestWithPayloadShouldReturnUnauthorized(
        POST, CLINICAL_TRIAL_PATH, reportablePayload(REPORTABLE_YES), NON_EXISTENT_PROJECT_ID);
  }
}
