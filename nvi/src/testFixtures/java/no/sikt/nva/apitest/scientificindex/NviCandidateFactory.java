package no.sikt.nva.apitest.scientificindex;

import static java.util.Objects.nonNull;
import static no.sikt.nva.apitest.base.Polling.pollUntil;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsUser;
import static no.sikt.nva.apitest.base.SettledCondition.settledWhen;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_NVI_CURATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_PUBLISHING_CURATOR;
import static no.sikt.nva.apitest.scientificindex.ScientificIndexPaths.CANDIDATES_PATH;
import static no.sikt.nva.apitest.scientificindex.ScientificIndexPaths.CANDIDATE_BY_PUBLICATION_PATH;
import static no.sikt.nva.apitest.scientificindex.ScientificIndexPaths.CANDIDATE_NOTES_PATH;

import io.restassured.response.Response;
import java.net.HttpURLConnection;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import no.sikt.Category;
import no.sikt.Contributor;
import no.sikt.nva.PublicationFactory;
import no.sikt.nva.apitest.base.User;

public class NviCandidateFactory {

  private static final Duration CANDIDATE_EVALUATION_TIMEOUT = Duration.ofMinutes(5);
  private static final Duration CANDIDATE_INDEXING_TIMEOUT = Duration.ofMinutes(5);
  private static final int SEARCH_PAGE_SIZE = 100;
  private static final String IDENTIFIER_FIELD_IN_CANDIDATE = "identifier";

  private final PublicationFactory publicationFactory;

  public NviCandidateFactory(PublicationFactory publicationFactory) {
    this.publicationFactory = publicationFactory;
  }

  public NviCandidate createCandidate(String title) {
    var contributors = List.of(Contributor.asCreator(UIB_CREATOR));
    return createCandidate(title, UIB_PUBLISHING_CURATOR, contributors);
  }

  public NviCandidate createCandidate(String title, User curator, List<Contributor> contributors) {
    var publicationIdentifier =
        publicationFactory.createPublishedPublication(
            curator, title, Category.ACADEMIC_ARTICLE, contributors, curator);
    var candidateIdentifier = awaitCandidate(publicationIdentifier);
    return new NviCandidate(candidateIdentifier, publicationIdentifier, title, contributors);
  }

  public Response fetchCandidateByPublicationIdentifier(User user, String publicationIdentifier) {
    return givenAuthenticatedJsonRequestAsUser(user)
        .get(CANDIDATE_BY_PUBLICATION_PATH, publicationIdentifier)
        .then()
        .extract()
        .response();
  }

  public Response searchCandidates(User curator, String query) {
    return givenAuthenticatedJsonRequestAsUser(curator)
        .queryParam("query", query)
        .queryParam("size", SEARCH_PAGE_SIZE)
        .get(CANDIDATES_PATH)
        .then()
        .extract()
        .response();
  }

  public Response createCandidateWithNote(String title, User user) {
    return createCandidateWithNote(
        title, "NVI integration test candidate note " + UUID.randomUUID(), user);
  }

  public Response createCandidateWithNote(String title, String noteText, User user) {

    return pollUntil(
        awaitCreateCandidateWithNote(title, noteText, user), NviCandidateFactory::isNotConflict);
  }

  public Callable<Response> awaitCreateCandidateWithNote(String title, User user) {
    return awaitCreateCandidateWithNote(
        title, "NVI integration test candidate note " + UUID.randomUUID(), user);
  }

  public Callable<Response> awaitCreateCandidateWithNote(String title, String noteText, User user) {
    return () -> {
      var candidate = createCandidate(title, user, List.of(Contributor.asCreator(user)));
      var candidateIdentifier = candidate.candidateIdentifier();

      var candidateNote = Map.of("text", noteText);

      return givenAuthenticatedJsonRequestAsUser(user)
          .body(candidateNote)
          .when()
          .post(CANDIDATE_NOTES_PATH, candidateIdentifier);
    };
  }

  /**
   * Polls the candidate search by title until the candidate is indexed, since indexing runs
   * asynchronously after evaluation.
   *
   * @return the settled search response containing the candidate
   */
  public Response awaitCandidateInSearchIndex(User curator, NviCandidate candidate) {
    return pollUntil(
        CANDIDATE_INDEXING_TIMEOUT,
        searchCandidatesRequest(curator, candidate.title()),
        containsCandidate(candidate.publicationId()));
  }

  /**
   * Polls the candidate search until the candidate is indexed with the given title. The index is
   * updated after the candidate is re-evaluated, so this shows that a publication update which set
   * that title has been evaluated.
   *
   * @return the settled search response
   */
  public Response awaitIndexedTitle(User curator, NviCandidate candidate, String title) {
    return pollUntil(
        CANDIDATE_INDEXING_TIMEOUT,
        searchCandidatesRequest(curator, title),
        settledWhen(
            "indexed title",
            title,
            response -> indexedTitleOf(response, candidate.publicationId())));
  }

  /**
   * Polls until every approval on the candidate has the expected status, since the candidate is
   * re-evaluated asynchronously after the publication is updated.
   *
   * @return the settled candidate response
   */
  public Response awaitAllApprovalsWithStatus(NviCandidate candidate, String expectedStatus) {
    return pollUntil(
        CANDIDATE_EVALUATION_TIMEOUT,
        fetchCandidateRequest(candidate.publicationIdentifier()),
        settledWhen(
            "approval statuses", Set.of(expectedStatus), NviCandidateFactory::approvalStatusesOf));
  }

  /**
   * Polls until the candidate has exactly the expected approval status per institution id.
   *
   * @return the settled candidate response
   */
  public Response awaitApprovalStatuses(
      NviCandidate candidate, Map<String, String> expectedStatusByInstitution) {
    return pollUntil(
        CANDIDATE_EVALUATION_TIMEOUT,
        fetchCandidateRequest(candidate.publicationIdentifier()),
        settledWhen(
            "approval status by institution",
            expectedStatusByInstitution,
            NviCandidateFactory::approvalStatusByInstitution));
  }

  /** Polls until the publication is no longer served as a candidate. */
  public void awaitNotCandidate(NviCandidate candidate) {
    pollUntil(
        CANDIDATE_EVALUATION_TIMEOUT,
        fetchCandidateRequest(candidate.publicationIdentifier()),
        settledWhen("status code", HttpURLConnection.HTTP_NOT_FOUND, Response::statusCode));
  }

  /**
   * Returns a GPath expression selecting the search hit for the given publication id, independent
   * of result ordering.
   */
  public static String indexedCandidateByPublicationId(String publicationId) {
    return "hits.find { it.publicationDetails?.id == '%s' }".formatted(publicationId);
  }

  /** Returns the publication ids of every hit in a search response. */
  public static List<String> indexedPublicationIds(Response response) {
    return response.jsonPath().getList("hits.publicationDetails.id", String.class);
  }

  private Callable<Response> searchCandidatesRequest(User curator, String title) {
    return () -> searchCandidates(curator, title);
  }

  private static Predicate<Response> containsCandidate(String publicationId) {
    return response ->
        response.statusCode() == HttpURLConnection.HTTP_OK
            && nonNull(response.jsonPath().getMap(indexedCandidateByPublicationId(publicationId)));
  }

  /**
   * Waits until the candidate is fully evaluated, not just fetchable, since a 200 response may
   * arrive before the evaluator has populated approvals and points.
   *
   * @return the candidate identifier from the settled response
   */
  private String awaitCandidate(String publicationId) {
    var evaluatedCandidate =
        pollUntil(
            CANDIDATE_EVALUATION_TIMEOUT,
            fetchCandidateRequest(publicationId),
            this::isFullyEvaluated);
    return evaluatedCandidate.jsonPath().getString(IDENTIFIER_FIELD_IN_CANDIDATE);
  }

  private Callable<Response> fetchCandidateRequest(String publicationIdentifier) {
    return () -> fetchCandidateByPublicationIdentifier(UIB_NVI_CURATOR, publicationIdentifier);
  }

  private boolean isFullyEvaluated(Response response) {
    var fullyEvaluated = false;
    if (response.statusCode() == HttpURLConnection.HTTP_OK) {
      var candidate = response.jsonPath();
      var approvals = candidate.getList("approvals");
      var totalPoints = candidate.get("totalPoints");
      fullyEvaluated =
          nonNull(approvals)
              && !approvals.isEmpty()
              && totalPoints instanceof Number points
              && points.doubleValue() > 0;
    }
    return fullyEvaluated;
  }

  private static Object approvalStatusesOf(Response response) {
    return response.statusCode() == HttpURLConnection.HTTP_OK
        ? Set.copyOf(response.jsonPath().getList("approvals.status", String.class))
        : "HTTP " + response.statusCode();
  }

  private static Object indexedTitleOf(Response response, String publicationId) {
    var titlePath = indexedCandidateByPublicationId(publicationId) + "?.publicationDetails?.title";
    return response.statusCode() == HttpURLConnection.HTTP_OK
        ? response.jsonPath().getString(titlePath)
        : "HTTP " + response.statusCode();
  }

  private static Object approvalStatusByInstitution(Response response) {
    return response.statusCode() == HttpURLConnection.HTTP_OK
        ? response.jsonPath().<Map<String, Object>>getList("approvals").stream()
            .collect(
                Collectors.toMap(
                    approval -> String.valueOf(approval.get("institutionId")),
                    approval -> String.valueOf(approval.get("status"))))
        : "HTTP " + response.statusCode();
  }

  private static boolean isNotConflict(Response response) {
    return response.statusCode() != HttpURLConnection.HTTP_CONFLICT;
  }
}
