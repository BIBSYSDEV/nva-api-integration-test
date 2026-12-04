package no.sikt.nva.apitest.cristinapi.project;

import static java.net.HttpURLConnection.HTTP_OK;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import org.junit.jupiter.params.provider.MethodSource;

import io.qameta.allure.Description;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_ARRAY_ITEMS;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.PROJECTS_BASE_PATH;

@DisplayName("GET " + PROJECTS_BASE_PATH + "?{parameters}")
class FetchProjectsApiTest extends CristinApiTestBase {

  /** Search for projects returns list of projects and status {@code 200 Ok} */
  @ParameterizedTest 
  @MethodSource("fetchProjectsParametersProvider")
  @DisplayName("Search for projects returns projects") 
  @Description 
  void shouldReturnListOfProjects(Map<String, String> parameters, String expectedFile) {
    var searchResponse =
        givenUnauthenticatedJsonRequest()
            .queryParams(parameters)
            .when()
            .get(PROJECTS_BASE_PATH)
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .body()
            .asString();

    var expected = readResourceFileAsString("projects/search/" + expectedFile);
    assertThatJson(searchResponse).when(IGNORING_EXTRA_ARRAY_ITEMS).isEqualTo(expected);
  }
    private static Stream<Arguments> fetchProjectsParametersProvider() {
    return Stream.of(
      argumentSet(ID, Map.of(ID, "539326"), "id_response.json"),
      argumentSet(TITLE, Map.of(TITLE, "safety"), "title_response.json"),
      argumentSet(INSTITUTION, Map.of(INSTITUTION, "7502"), "institution_response.json"),
      // argumentSet(BIOBANK, Map.of(BIOBANK, "539326"), "id_response.json")
      // ,
      argumentSet(PROJECT_MANAGER, Map.of(PROJECT_MANAGER, "3583"), "project_manager_response.json")
      // ,
      // argumentSet(PARTICIPANT, Map.of(PARTICIPANT, "539326"), "id_response.json")
      // ,
      // argumentSet(CREATOR, Map.of(CREATOR, "539326"), "id_response.json")
      // ,
      // argumentSet(MODIFIED_SINCE, Map.of(MODIFIED_SINCE, "539326"), "id_response.json")
      // ,
      // argumentSet(KEYWORD, Map.of(KEYWORD, "539326"), "id_response.json")
      // ,
      // argumentSet(UNIT, Map.of(UNIT, "539326"), "id_response.json")
      // ,
      // argumentSet(PARENT_UNIT_ID, Map.of(PARENT_UNIT_ID, "539326"), "id_response.json")
      // ,
      // argumentSet(STATUS, Map.of(STATUS, "539326"), "id_response.json")
      // ,
      // argumentSet(PROJECT_CODE, Map.of(PROJECT_CODE, "539326"), "id_response.json")
      // ,
      // argumentSet(FUNDING_SOURCE, Map.of(FUNDING_SOURCE, "539326"), "id_response.json")
      // ,
      // argumentSet(FUNDING, Map.of(FUNDING, "539326"), "id_response.json")
      // ,
      // argumentSet(MULTIPLE, Map.of(MULTIPLE, "539326"), "id_response.json")
      // ,
      // argumentSet(PAGE, Map.of(PAGE, "539326"), "id_response.json")
      // ,
      // argumentSet(PER_PAGE, Map.of(PER_PAGE, "539326"), "id_response.json")
      // ,
      // argumentSet(SORT, Map.of(SORT, ""), "title_response.json")
    );
  }

}
