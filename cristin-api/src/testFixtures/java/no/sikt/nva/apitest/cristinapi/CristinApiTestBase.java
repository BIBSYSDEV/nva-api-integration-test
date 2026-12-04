package no.sikt.nva.apitest.cristinapi;

import static java.net.HttpURLConnection.HTTP_OK;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;

import io.restassured.RestAssured;
import no.sikt.nva.apitest.base.IntegrationTestBase;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedCristinJsonRequest;
import static no.sikt.nva.apitest.cristinapi.CristinPaths.PERSON_AFFILIATIONS_PATH;
import static nva.commons.core.ioutils.IoUtils.stringFromResources;

public class CristinApiTestBase extends IntegrationTestBase {

  // search parameters
  public static final String ID = "id";
  public static final String NAME = "name";
  public static final String INSTITUTION = "institution";
  public static final String PARENT_UNIT_ID = "parent_unit_id";
  public static final String COUNTRY = "country";
  public static final String LEVELS = "levels";
  public static final String LABEL_SEPARATOR = " + ";
  public static final String TITLE = "title";
  public static final String BIOBANK = "biobank";
  public static final String PROJECT_MANAGER = "project_manager";
  public static final String PARTICIPANT = "participant";
  public static final String PARTICIPATING_ORG_FACET = "facet_participating";
  public static final String RESPONSIBLE_UNIT_FACET = "facet_responsible";
  public static final String CREATOR = "creator";
  public static final String MODIFIED_SINCE = "modified_since";
  public static final String KEYWORD = "keyword";
  public static final String UNIT = "unit";
  public static final String STATUS = "status";
  public static final String CATEGORY = "category";
  public static final String PROJECT_CODE = "project_code";
  public static final String FUNDING_SOURCE = "funding_source";
  public static final String FUNDING = "funding";
  public static final String MULTIPLE = "multiple";
  public static final String COORDINATING_FACET = "facet_coordinating";
  public static final String PAGE = "page";
  public static final String PER_PAGE = "per_page";
  public static final String SORT = "sort";
  public static final String CRISTIN_REPRESENTING_INSTITUTION = "Cristin-Representing-Institution";
  public static final String APPLICATION_MERGE_PATCH_JSON = "application/merge-patch+json";

  @BeforeAll
  static void initCristinApiTests() {
    RestAssured.baseURI = "https://api.cristin-test.uio.no/v2/";
  }

  public static String readResourceFileAsString(String filename) {
    return stringFromResources(Path.of(filename));
  }

  public static String findExistingAffiliationId(String personId, String institutionId) {
    return givenAuthenticatedCristinJsonRequest()
        .when()
        .get(PERSON_AFFILIATIONS_PATH, personId)
        .then()
        .statusCode(HTTP_OK)
        .extract()
        .jsonPath()
        .param("institutionId", institutionId)
        .getString(
            "find { it.affiliation.institution.cristin_institution_id == institutionId }.id");
  }
}
