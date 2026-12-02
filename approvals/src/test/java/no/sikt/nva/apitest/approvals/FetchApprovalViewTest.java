package no.sikt.nva.apitest.approvals;

import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_NOT_MODIFIED;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.sikt.nva.apitest.approvals.ApprovalClients.UIB_CLIENT_SECRET;
import static no.sikt.nva.apitest.approvals.ApprovalClients.UIB_IDENTIFIER_NAME;
import static no.sikt.nva.apitest.approvals.ApprovalPaths.CURRENT_CONTEXT_PATH;
import static no.sikt.nva.apitest.approvals.ApprovalPaths.VIEW_PATH;
import static no.sikt.nva.apitest.approvals.ApprovalPaths.absolute;
import static no.sikt.nva.apitest.approvals.Approvals.ETAG_HEADER;
import static no.sikt.nva.apitest.approvals.Approvals.IF_NONE_MATCH_HEADER;
import static no.sikt.nva.apitest.approvals.Approvals.approvalPayload;
import static no.sikt.nva.apitest.approvals.Approvals.createApproval;
import static no.sikt.nva.apitest.approvals.Approvals.identifierOf;
import static no.sikt.nva.apitest.approvals.Approvals.uniqueValue;
import static no.sikt.nva.apitest.approvals.ClinicalTrialSource.INVESTIGATOR_PERSON_URI;
import static no.sikt.nva.apitest.approvals.ClinicalTrialSource.TRIAL_IDENTIFIER;
import static no.sikt.nva.apitest.approvals.ClinicalTrialSource.TRIAL_SITE_ORGANIZATION_URI;
import static no.sikt.nva.apitest.approvals.ClinicalTrialSource.publishClinicalTrial;
import static no.sikt.nva.apitest.base.Polling.pollUntil;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.base.SettledCondition.settledWhen;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import java.time.Duration;
import java.util.UUID;
import no.sikt.nva.apitest.base.IntegrationTestBase;
import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(SoftAssertionsExtension.class)
@DisplayName("GET " + VIEW_PATH)
class FetchApprovalViewTest extends IntegrationTestBase {

  private static final String CLINICAL_TRIAL_VIEW_TYPE = "ClinicalTrialView";
  private static final String BASIC_SOURCE_VIEW_TYPE = "BasicSourceView";
  private static final String CONTEXT_FIELD = "@context";
  private static final String TYPE_FIELD = "type";
  private static final String ID_FIELD = "id";
  private static final String IDENTIFIER_FIELD = "identifier";
  private static final String WAS_DERIVED_FROM_FIELD = "wasDerivedFrom";
  private static final String TRIAL_SITES_FIELD = "trialSites";
  private static final String TRIAL_SITE_ORGANIZATION_IDS_FIELD = "trialSites.organization.id";
  private static final String INVESTIGATOR_PERSON_IDS_FIELD = "trialSites.investigator.person.id";
  private static final String STATUS_CODE = "status code";
  private static final String VIEW_ID_FORMAT = "%s/view";
  private static final String CHANGE_ID_PREFIX_FORMAT = "%s/change/";
  private static final Duration INDEXING_TIMEOUT = Duration.ofMinutes(3);

  private static String clinicalTrialApproval;
  private static String organizationApproval;

  /**
   * The mapping of a source is named on the source config it matches in the customer's identifier
   * policy. The seeded UiB policy names the clinical trial mapping on the fixture bucket and none
   * on the API root, so one approval of each kind covers both views.
   */
  @BeforeAll
  static void createApprovalsToView() {
    clinicalTrialApproval =
        createApproval(
            UIB_CLIENT_SECRET,
            approvalPayload(UIB_IDENTIFIER_NAME, uniqueValue(), publishClinicalTrial().toString()));
    organizationApproval = createApproval(UIB_CLIENT_SECRET, approvalPayload(UIB_IDENTIFIER_NAME));
  }

  /**
   * A source with a mapping is framed into the view of its kind. The view is open, names the
   * snapshot it was built from, and identifies the agents of a trial site by their NVA URIs.
   */
  @Test
  @DisplayName("Get view of a clinical trial source")
  @Description
  void shouldReturnClinicalTrialViewWhenSourceHasMapping(SoftAssertions softly) {
    var view = awaitView(clinicalTrialApproval);

    softly.assertThat(view.getString(TYPE_FIELD)).isEqualTo(CLINICAL_TRIAL_VIEW_TYPE);
    softly.assertThat(view.getString(CONTEXT_FIELD)).isEqualTo(absolute(CURRENT_CONTEXT_PATH));
    softly.assertThat(view.getString(ID_FIELD)).isEqualTo(viewId(clinicalTrialApproval));
    softly
        .assertThat(view.getString(WAS_DERIVED_FROM_FIELD))
        .startsWith(changeIdPrefix(clinicalTrialApproval));
    softly.assertThat(view.getString(IDENTIFIER_FIELD)).isEqualTo(TRIAL_IDENTIFIER);
    softly
        .assertThat(view.getList(TRIAL_SITE_ORGANIZATION_IDS_FIELD, String.class))
        .contains(TRIAL_SITE_ORGANIZATION_URI.toString());
    softly
        .assertThat(view.getList(INVESTIGATOR_PERSON_IDS_FIELD, String.class))
        .contains(INVESTIGATOR_PERSON_URI.toString());
  }

  /** A source without a mapping still gets a view, holding only what every view has. */
  @Test
  @DisplayName("Get view of a source without a mapping")
  @Description
  void shouldReturnBasicViewWhenSourceHasNoMapping(SoftAssertions softly) {
    var view = awaitView(organizationApproval);

    softly.assertThat(view.getString(TYPE_FIELD)).isEqualTo(BASIC_SOURCE_VIEW_TYPE);
    softly.assertThat(view.getString(CONTEXT_FIELD)).isEqualTo(absolute(CURRENT_CONTEXT_PATH));
    softly.assertThat(view.getList(TRIAL_SITES_FIELD)).isNull();
    softly.assertThat(view.getString(ID_FIELD)).isEqualTo(viewId(organizationApproval));
    softly
        .assertThat(view.getString(WAS_DERIVED_FROM_FIELD))
        .startsWith(changeIdPrefix(organizationApproval));
  }

  /**
   * A client holding the current view sends its entity tag back as If-None-Match and is told that
   * nothing changed.
   */
  @Test
  @DisplayName("Get view that has not changed since its entity tag was issued")
  @Description
  void shouldReturnNotModifiedWhenEntityTagMatchesCurrentView() {
    var entityTag = awaitViewResponse(organizationApproval).header(ETAG_HEADER);
    assertThat(entityTag).isNotBlank();

    givenUnauthenticatedJsonRequest()
        .header(IF_NONE_MATCH_HEADER, entityTag)
        .get(VIEW_PATH, identifierOf(organizationApproval))
        .then()
        .statusCode(HTTP_NOT_MODIFIED);
  }

  /** An approval identifier that is well formed but unknown has no view. */
  @Test
  @DisplayName("Get view of an approval that does not exist")
  @Description
  void shouldReturnNotFoundWhenApprovalDoesNotExist() {
    givenUnauthenticatedJsonRequest()
        .get(VIEW_PATH, UUID.randomUUID())
        .then()
        .statusCode(HTTP_NOT_FOUND);
  }

  private static JsonPath awaitView(String approvalLocation) {
    return awaitViewResponse(approvalLocation).jsonPath();
  }

  /**
   * The view is built when the approval is indexed, which happens after the approval itself can be
   * read, so the view is not found until then.
   */
  private static Response awaitViewResponse(String approvalLocation) {
    return pollUntil(
        INDEXING_TIMEOUT,
        () -> givenUnauthenticatedJsonRequest().get(VIEW_PATH, identifierOf(approvalLocation)),
        settledWhen(STATUS_CODE, HTTP_OK, Response::statusCode));
  }

  private static String viewId(String approvalLocation) {
    return VIEW_ID_FORMAT.formatted(approvalLocation);
  }

  private static String changeIdPrefix(String approvalLocation) {
    return CHANGE_ID_PREFIX_FORMAT.formatted(approvalLocation);
  }
}
