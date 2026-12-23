package no.sikt.nva.apitest.project.clinicaltrial;

import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_NO_CONTENT;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.sikt.nva.apitest.base.Affiliation.UIB;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsUser;
import static no.sikt.nva.apitest.project.ProjectContributor.asProjectManager;
import static no.sikt.nva.apitest.project.ProjectFactory.CLINICAL_TRIAL_PATH;
import static no.sikt.nva.apitest.project.ProjectFactory.createProjectPayload;

import io.restassured.RestAssured;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import no.sikt.nva.apitest.base.User;
import no.sikt.nva.apitest.project.Project;
import no.sikt.nva.apitest.project.ProjectFactory;

public final class ClinicalTrials {

  public static final String REPORTABLE_FIELD = "reportable";
  public static final String DETAIL_FIELD = "detail";
  public static final String REPORTABLE_YES = "Yes";
  public static final String REPORTABLE_NO = "No";
  public static final String IF_MATCH_HEADER = "If-Match";

  private static final ProjectFactory PROJECT_FACTORY = new ProjectFactory();
  private static final String ETAG_HEADER = "ETag";
  private static final String TYPE_FIELD = "type";
  private static final String PROJECT_TITLE_PREFIX = "Clinical trial API test project ";

  private ClinicalTrials() {}

  public static Project createClinicalTrialEligibleProject(User projectManager) {
    var payload =
        new HashMap<>(
            createProjectPayload(projectTitle(), UIB, List.of(asProjectManager(projectManager))));
    payload.put(
        "healthProjectData", Map.of(TYPE_FIELD, "Drugstudy", "clinicalTrialPhase", "PhaseII"));
    payload.put("linkedApprovals", List.of(Map.of(TYPE_FIELD, "Approval", "id", approvalId())));

    return PROJECT_FACTORY.createProject(projectManager, payload);
  }

  public static Map<String, Object> reportablePayload(String reportable) {
    return Map.of(REPORTABLE_FIELD, reportable);
  }

  public static void createClinicalTrial(Project project, User user, String reportable) {
    givenAuthenticatedJsonRequestAsUser(user)
        .body(reportablePayload(reportable))
        .when()
        .post(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_CREATED);
  }

  public static void updateClinicalTrial(
      Project project, User user, String reportable, String entityTag) {
    givenAuthenticatedJsonRequestAsUser(user)
        .header(IF_MATCH_HEADER, entityTag)
        .body(reportablePayload(reportable))
        .when()
        .put(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_NO_CONTENT);
  }

  public static String fetchEntityTag(Project project, User user) {
    return fetchClinicalTrial(project, user).header(ETAG_HEADER);
  }

  public static ExtractableResponse<Response> fetchClinicalTrial(Project project, User user) {
    return givenAuthenticatedJsonRequestAsUser(user)
        .when()
        .get(CLINICAL_TRIAL_PATH, project.projectIdentifier())
        .then()
        .statusCode(HTTP_OK)
        .extract();
  }

  private static String projectTitle() {
    return PROJECT_TITLE_PREFIX + UUID.randomUUID();
  }

  private static String approvalId() {
    return "%s/approval/%s".formatted(RestAssured.baseURI, UUID.randomUUID());
  }
}
