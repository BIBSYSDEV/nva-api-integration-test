package no.sikt.nva.apitest.cristinapi.project;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_OK;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_ARRAY_ITEMS;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.PROJECTS_BASE_PATH;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import io.qameta.allure.Description;
import java.util.Map;
import java.util.stream.Stream;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("GET " + PROJECTS_BASE_PATH + "?{parameters}")
class FetchProjectsApiTest extends CristinApiTestBase {

  private static final String NMBU_INSTITUTION_ID = "192";
  private static final String NMBU_TOP_UNIT_ID = "192.0.0.0";
  private static final String DEMENTIA = "dementia";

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
    assertThatJson(searchResponse)
        .when(IGNORING_EXTRA_ARRAY_ITEMS, IGNORING_ARRAY_ORDER)
        .isEqualTo(expected);
  }

  /**
   * Search for projects using paging parameters returns list of projects and status {@code 200 Ok}
   */
  @ParameterizedTest
  @MethodSource("fetchProjectsPagingParametersProvider")
  @DisplayName("Search for projects using paging parameters returns projects")
  @Description
  void shouldReturnPagedAndSortedListOfProjects(
      Map<String, String> parameters, String expectedFile) {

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
    assertThatJson(searchResponse).isEqualTo(expected);
  }

  /** Search with incorrect parameter should return status {@code 400 Bad Request} */
  @Test
  @DisplayName("Search with incorrect parameter should return Bad Request")
  @Description
  void shouldReturnBadRequestWithInvalidSearchParameter() {
    givenUnauthenticatedJsonRequest()
        .queryParams(Map.of("invalid", "parameter"))
        .when()
        .get(PROJECTS_BASE_PATH)
        .then()
        .statusCode(HTTP_BAD_REQUEST);
  }

  private static Stream<Arguments> fetchProjectsParametersProvider() {
    return Stream.of(
        argumentSet(ID, Map.of(ID, "539326"), "id_response.json"),
        argumentSet(TITLE, Map.of(TITLE, DEMENTIA), "title_response.json"),
        argumentSet(INSTITUTION, Map.of(INSTITUTION, "7502"), "institution_response.json"),
        argumentSet(
            PROJECT_MANAGER + "(id)",
            Map.of(PROJECT_MANAGER, "3583"),
            "project_manager_id_response.json"),
        argumentSet(
            PROJECT_MANAGER + "(name)",
            Map.of(PROJECT_MANAGER, "atle fretheim"),
            "project_manager_name_response.json"),
        argumentSet(
            PARTICIPANT + "(name)",
            Map.of(PARTICIPANT, "atle fretheim"),
            "participant_name_response.json"),
        argumentSet(
            PARTICIPANT + "(id)", Map.of(PARTICIPANT, "3583"), "participant_id_response.json"),
        argumentSet(
            PARTICIPATING_ORG_FACET,
            Map.of(PARTICIPATING_ORG_FACET, NMBU_INSTITUTION_ID),
            "participating_facet_response.json"),
        argumentSet(
            RESPONSIBLE_UNIT_FACET,
            Map.of(RESPONSIBLE_UNIT_FACET, NMBU_TOP_UNIT_ID),
            "responsible_facet_response.json"),
        argumentSet(CREATOR, Map.of(CREATOR, "3583"), "creator_id_response.json"),
        argumentSet(
            COORDINATING_FACET,
            Map.of(COORDINATING_FACET, NMBU_TOP_UNIT_ID),
            "coordinating_facet_response.json"),
        argumentSet(CATEGORY, Map.of(CATEGORY, "APPLIEDRESEARCH"), "category_response.json"),
        argumentSet(FUNDING_SOURCE, Map.of(FUNDING_SOURCE, "NFR"), "funding_source_response.json"),
        argumentSet(STATUS, Map.of(STATUS, "concluded"), "status_concluded_response.json"),
        argumentSet(BIOBANK, Map.of(BIOBANK, "2052838"), "biobank_response.json"),
        argumentSet(KEYWORD, Map.of(KEYWORD, "blood"), "keyword_response.json"),
        argumentSet(UNIT, Map.of(UNIT, NMBU_TOP_UNIT_ID), "unit_response.json"),
        argumentSet(
            PARENT_UNIT_ID,
            Map.of(PARENT_UNIT_ID, NMBU_TOP_UNIT_ID),
            "parent_unit_id_response.json"),
        argumentSet(FUNDING, Map.of(FUNDING, "NFR:270819"), "funding_response.json"));
  }

  private static Stream<Arguments> fetchProjectsPagingParametersProvider() {
    return Stream.of(
        argumentSet(
            TITLE + LABEL_SEPARATOR + PER_PAGE,
            Map.of(TITLE, DEMENTIA, PER_PAGE, "10"),
            "title_per_page_response.json"),
        argumentSet(
            TITLE + LABEL_SEPARATOR + PER_PAGE + LABEL_SEPARATOR + PAGE,
            Map.of(TITLE, DEMENTIA, PER_PAGE, "10", PAGE, "2"),
            "title_per_page_page_2_response.json"),
        argumentSet(
            TITLE + LABEL_SEPARATOR + PER_PAGE + LABEL_SEPARATOR + SORT,
            Map.of(TITLE, DEMENTIA, PER_PAGE, "10", SORT, "name"),
            "title_per_page_sort_name_response.json"),
        argumentSet(
            TITLE + LABEL_SEPARATOR + PER_PAGE + LABEL_SEPARATOR + SORT + LABEL_SEPARATOR + "desc",
            Map.of(TITLE, DEMENTIA, PER_PAGE, "10", SORT, "name desc"),
            "title_per_page_sort_name_desc_response.json"));
  }
}
