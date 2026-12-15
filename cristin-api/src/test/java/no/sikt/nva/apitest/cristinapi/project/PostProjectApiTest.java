package no.sikt.nva.apitest.cristinapi.project;

import static io.restassured.http.Method.POST;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_FIELDS;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedCristinJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.PROJECTS_BASE_PATH;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import java.util.Map;
import java.util.UUID;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("POST " + PROJECTS_BASE_PATH)
class PostProjectApiTest extends CristinApiTestBase {

  private static final String DUMMY_TITLE_EN = "<dummy_title_en>";
  private static final String DUMMY_TITLE_NB = "<dummy_title_nb>";
  private static final String INSTITUTION_ID = "2012";

  /** Creates a new project and returns status {@code 201 Created} */
  @Test
  @Disabled("Disabled to avoid creating too many projects in cristin test.")
  @DisplayName("Creates a new project")
  @Description
  void shouldCreateProject() {

    var testUuid = UUID.randomUUID().toString();
    String projectTitleNb = "Api testprosjekt " + testUuid;
    String projectTitleEn = "Api test project " + testUuid;

    var createPayload =
        readResourceFileAsString("projects/post_project_payload.json")
            .replace(DUMMY_TITLE_NB, projectTitleNb)
            .replace(DUMMY_TITLE_EN, projectTitleEn);

    var newProjectResponse =
        givenAuthenticatedCristinJsonRequest()
            .header("Cristin-Representing-Institution", INSTITUTION_ID)
            .body(createPayload)
            .when()
            .post(PROJECTS_BASE_PATH)
            .then()
            .statusCode(HTTP_CREATED)
            .extract()
            .response();

    var expectedResponse =
        readResourceFileAsString("projects/post_project_response.json")
            .replace(DUMMY_TITLE_NB, projectTitleNb)
            .replace(DUMMY_TITLE_EN, projectTitleEn);

    assertThatJson(newProjectResponse.body().asString())
        .when(IGNORING_EXTRA_FIELDS)
        .isEqualTo(expectedResponse);

    var projectId = newProjectResponse.jsonPath().getString("cristin_project_id");
    assertThat(newProjectResponse.header("location")).endsWith(projectId);
  }

  /** When not authenticated returns status {@code 401 Unauthorized} */
  @Test
  @DisplayName("Returns Unauthorized when not authenticated")
  @Description
  void shouldReturnUnauthorizedWhenNotAuthenticated() {
    Map<String, Object> dummyPayload = Map.of("dummy", "payload");

    requestWithPayloadShouldReturnUnauthorized(POST, PROJECTS_BASE_PATH, dummyPayload);
  }

  /** Illegal payload returns status {@code Bad Request} */
  @Test
  @DisplayName("Illegal payload returns Bad Request")
  @Description
  void shouldReturnBadRequestWithIllegalPayload() {
    var payload = Map.of("illegal", "payload");

    givenAuthenticatedCristinJsonRequest()
        .header("Cristin-Representing-Institution", INSTITUTION_ID)
        .body(payload)
        .when()
        .post(PROJECTS_BASE_PATH)
        .then()
        .statusCode(HTTP_BAD_REQUEST);
  }
}
