package no.sikt.nva.apitest.approvals;

import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_NOT_MODIFIED;
import static java.net.HttpURLConnection.HTTP_OK;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;
import static no.sikt.nva.apitest.approvals.ApprovalClients.UIB_CLIENT_SECRET;
import static no.sikt.nva.apitest.approvals.ApprovalClients.UIB_IDENTIFIER_NAME;
import static no.sikt.nva.apitest.approvals.ApprovalPaths.SOURCE_PATH;
import static no.sikt.nva.apitest.approvals.Approvals.ETAG_HEADER;
import static no.sikt.nva.apitest.approvals.Approvals.IF_NONE_MATCH_HEADER;
import static no.sikt.nva.apitest.approvals.Approvals.approvalPayload;
import static no.sikt.nva.apitest.approvals.Approvals.createApproval;
import static no.sikt.nva.apitest.approvals.Approvals.identifierOf;
import static no.sikt.nva.apitest.approvals.Approvals.source;
import static no.sikt.nva.apitest.base.Polling.pollUntil;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsClient;
import static no.sikt.nva.apitest.base.Requests.givenUnauthenticatedJsonRequest;
import static no.sikt.nva.apitest.base.SettledCondition.settledWhen;
import static org.assertj.core.api.Assertions.assertThat;

import io.qameta.allure.Description;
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
@DisplayName("GET " + SOURCE_PATH)
class FetchApprovalSourceTest extends IntegrationTestBase {

  private static final String ID_FIELD = "id";
  private static final String STATUS_CODE = "status code";
  private static final Duration SNAPSHOT_TIMEOUT = Duration.ofSeconds(30);

  private static String approvalIdentifier;

  @BeforeAll
  static void createApprovalWithSource() {
    approvalIdentifier =
        identifierOf(createApproval(UIB_CLIENT_SECRET, approvalPayload(UIB_IDENTIFIER_NAME)));
  }

  /**
   * The source is snapshotted when the approval is created, and the latest snapshot is served as
   * the document the source answered with, so it identifies itself by the source URI.
   */
  @Test
  @DisplayName("Get latest source document")
  @Description
  void shouldReturnLatestSourceDocument(SoftAssertions softly) {
    var sourceDocument = awaitSource();

    softly.assertThat(sourceDocument.jsonPath().getString(ID_FIELD)).isEqualTo(source());
    softly.assertThat(sourceDocument.header(ETAG_HEADER)).isNotBlank();
  }

  /**
   * A client holding the latest source document sends its entity tag back as If-None-Match and is
   * told that nothing changed.
   */
  @Test
  @DisplayName("Get source document that has not changed since its entity tag was issued")
  @Description
  void shouldReturnNotModifiedWhenEntityTagMatchesLatestSnapshot() {
    var entityTag = awaitSource().header(ETAG_HEADER);
    assertThat(entityTag).isNotBlank();

    givenAuthenticatedJsonRequestAsClient(UIB_CLIENT_SECRET)
        .header(IF_NONE_MATCH_HEADER, entityTag)
        .get(SOURCE_PATH, approvalIdentifier)
        .then()
        .statusCode(HTTP_NOT_MODIFIED);
  }

  /** An approval identifier that is well formed but unknown has no source document. */
  @Test
  @DisplayName("Get source document of an approval that does not exist")
  @Description
  void shouldReturnNotFoundWhenApprovalDoesNotExist() {
    givenAuthenticatedJsonRequestAsClient(UIB_CLIENT_SECRET)
        .get(SOURCE_PATH, UUID.randomUUID())
        .then()
        .statusCode(HTTP_NOT_FOUND);
  }

  /** The source document is fetched with the customer's credentials, so it is not open. */
  @Test
  @DisplayName("Get source document unauthenticated")
  @Description
  void shouldReturnUnauthorizedWhenRequestIsUnauthenticated() {
    givenUnauthenticatedJsonRequest()
        .get(SOURCE_PATH, approvalIdentifier)
        .then()
        .statusCode(HTTP_UNAUTHORIZED);
  }

  private static Response awaitSource() {
    return pollUntil(
        SNAPSHOT_TIMEOUT,
        () ->
            givenAuthenticatedJsonRequestAsClient(UIB_CLIENT_SECRET)
                .get(SOURCE_PATH, approvalIdentifier),
        settledWhen(STATUS_CODE, HTTP_OK, Response::statusCode));
  }
}
