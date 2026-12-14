package no.sikt.nva;

import static io.restassured.RestAssured.baseURI;
import static java.net.HttpURLConnection.HTTP_ACCEPTED;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.sikt.Category.ACADEMIC_CHAPTER;
import static no.sikt.Category.BOOK_ANTHOLOGY;
import static no.sikt.Role.CREATOR;
import static no.sikt.nva.apitest.base.CurrentTimeConstants.CURRENT_DAY;
import static no.sikt.nva.apitest.base.CurrentTimeConstants.CURRENT_MONTH;
import static no.sikt.nva.apitest.base.CurrentTimeConstants.CURRENT_YEAR;
import static no.sikt.nva.apitest.base.Polling.pollUntil;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequest;
import static no.sikt.nva.apitest.base.Requests.givenAuthenticatedJsonRequestAsUser;
import static no.sikt.nva.apitest.base.SettledCondition.settledWhen;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_PUBLISHING_CURATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_THESIS_CURATOR;
import static no.sikt.nva.apitest.publication.PublicationFields.CONTEXT_FIELD;
import static no.sikt.nva.apitest.publication.PublicationFields.CONTRIBUTORS;
import static no.sikt.nva.apitest.publication.PublicationFields.ENTITY_DESCRIPTION_FIELD;
import static no.sikt.nva.apitest.publication.PublicationFields.IDENTIFIER_FIELD;
import static no.sikt.nva.apitest.publication.PublicationFields.PROJECTS_FIELD;
import static no.sikt.nva.apitest.publication.PublicationFields.PUBLICATION_CONTEXT;
import static no.sikt.nva.apitest.publication.PublicationFields.PUBLICATION_INSTANCE;
import static no.sikt.nva.apitest.publication.PublicationFields.REFERENCE;
import static no.sikt.nva.apitest.publication.PublicationFields.TYPE;
import static no.sikt.nva.apitest.publication.PublicationPaths.publicationPath;
import static no.sikt.nva.apitest.publication.PublicationPaths.publishPublicationPath;
import static nva.commons.core.ioutils.IoUtils.stringFromResources;

import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import no.sikt.Category;
import no.sikt.Contributor;
import no.sikt.nva.apitest.base.CognitoLogin;
import no.sikt.nva.apitest.base.User;
import no.sikt.nva.apitest.publication.ContributorPayload;
import no.sikt.nva.apitest.publication.PublicationPaths;

public class PublicationFactory {

  private static final String ACCESS_TOKEN = "accessToken";
  private static final String YEAR_PLACEHOLDER = "{year}";
  private static final String RESEARCH_PROJECT_TYPE = "ResearchProject";
  private static final String RESEARCH_PROJECT_NAME = "Project for testing 20230512";
  private static final String ID_FIELD = "id";
  private static final String NAME_FIELD = "name";
  private static final String APPROVALS_FIELD = "approvals";
  private static final String STATUS_FIELD = "status";
  private static final String PUBLISHED = "PUBLISHED";
  private static final String UNPUBLISHED = "UNPUBLISHED";

  private JsonPath loadMetadataResource(String filename) {
    var template = stringFromResources(Path.of("metadata", filename));
    return new JsonPath(template.replace(YEAR_PLACEHOLDER, CURRENT_YEAR));
  }

  public Response createDraftPublication(User user) {
    return createDraftPublicationUsingToken(CognitoLogin.loginUser(user).get(ACCESS_TOKEN));
  }

  public Response createDraftPublicationUsingToken(String accessToken) {
    return givenAuthenticatedJsonRequest(accessToken)
        .post(PublicationPaths.createPublicationPath())
        .then()
        .statusCode(HTTP_CREATED)
        .extract()
        .response();
  }

  public Response updatePublication(User user, Map<String, Object> payload) {
    return updatePublicationUsingToken(CognitoLogin.loginUser(user).get(ACCESS_TOKEN), payload);
  }

  public Response updatePublicationUsingToken(String accessToken, Map<String, Object> payload) {
    return givenAuthenticatedJsonRequest(accessToken)
        .body(payload)
        .put(publicationPath(payload.get(IDENTIFIER_FIELD).toString()))
        .then()
        .statusCode(HTTP_OK)
        .extract()
        .response();
  }

  /** Fetches the publication as a payload that can be changed and sent back as an update. */
  public Map<String, Object> fetchPublication(User user, String identifier) {
    Map<String, Object> publication =
        givenAuthenticatedJsonRequestAsUser(user)
            .get(publicationPath(identifier))
            .then()
            .statusCode(HTTP_OK)
            .extract()
            .jsonPath()
            .getMap("");
    publication.remove(CONTEXT_FIELD);
    return publication;
  }

  /** Changes the publication type and keeps everything else, including the channel. */
  public void updatePublicationType(User user, String identifier, Category category) {
    var publication = fetchPublication(user, identifier);
    publicationInstanceOf(publication).put(TYPE, category.getValue());
    updatePublication(user, publication);
  }

  /** Applies the change to the entity description of the publication and keeps everything else. */
  public void updateEntityDescription(
      User user, String identifier, Consumer<Map<String, Object>> change) {
    var publication = fetchPublication(user, identifier);
    change.accept(entityDescriptionOf(publication));
    updatePublication(user, publication);
  }

  /** Replaces the contributors of the publication and keeps everything else. */
  public void updateContributors(User user, String identifier, List<Contributor> contributors) {
    var publication = fetchPublication(user, identifier);
    entityDescriptionOf(publication).put(CONTRIBUTORS, createContributors(contributors));
    updatePublication(user, publication);
  }

  /**
   * Creates a published publication of the given category with default UIB users, handling
   * category-specific requirements: chapters get a containing anthology and degrees are created and
   * published by a thesis curator. The anthology gets its own random title so that searches scoped
   * to the chapter title do not match it.
   *
   * @return the identifier of the created publication
   */
  public String createPublishedPublication(Category category, String title) {
    var contributors = List.of(new Contributor(UIB_CREATOR, CREATOR));
    return switch (category) {
      case ACADEMIC_CHAPTER -> createChapterWithAnthology(title, contributors);
      case DEGREE_PHD, DEGREE_MASTER ->
          createPublishedPublication(
              UIB_THESIS_CURATOR, title, category, contributors, UIB_THESIS_CURATOR);
      default ->
          createPublishedPublication(
              UIB_CREATOR, title, category, contributors, UIB_PUBLISHING_CURATOR);
    };
  }

  private String createChapterWithAnthology(String title, List<Contributor> contributors) {
    var anthologyIdentifier =
        createAnthologyForChapter(
            UIB_CREATOR, "chapter " + UUID.randomUUID(), UIB_PUBLISHING_CURATOR, contributors);

    return createChapterInAnthology(
        UIB_CREATOR,
        title,
        ACADEMIC_CHAPTER,
        contributors,
        UIB_PUBLISHING_CURATOR,
        anthologyIdentifier);
  }

  public String createPublishedPublication(
      User user, String title, Category category, List<Contributor> contributorList, User curator) {
    return createPublishedPublicationUsingTokens(
        CognitoLogin.loginUser(user).get(ACCESS_TOKEN),
        title,
        category,
        contributorList,
        CognitoLogin.loginUser(curator).get(ACCESS_TOKEN));
  }

  public String createPublishedPublicationUsingTokens(
      String accessToken,
      String title,
      Category category,
      List<Contributor> contributorList,
      String curatorAccessToken) {

    return createPublishedPublicationWithReferenceUsingTokens(
        accessToken, title, category, contributorList, curatorAccessToken, new HashMap<>());
  }

  public String createPublishedPublicationWithReference(
      User user,
      String title,
      Category category,
      List<Contributor> contributorList,
      User curator,
      Map<String, Object> reference) {

    return createPublishedPublicationWithReferenceUsingTokens(
        CognitoLogin.loginUser(user).get(ACCESS_TOKEN),
        title,
        category,
        contributorList,
        CognitoLogin.loginUser(curator).get(ACCESS_TOKEN),
        reference);
  }

  public String createPublishedPublicationWithReferenceUsingTokens(
      String accessToken,
      String title,
      Category category,
      List<Contributor> contributorList,
      String curatorAccessToken,
      Map<String, Object> reference) {

    return createPublishedPublicationWithProjectsUsingTokens(
        accessToken, title, category, contributorList, curatorAccessToken, reference, List.of());
  }

  public String createPublishedPublicationWithProjects(
      User user,
      String title,
      Category category,
      List<Contributor> contributorList,
      User curator,
      Map<String, Object> reference,
      Collection<String> projectIds) {

    return createPublishedPublicationWithProjectsUsingTokens(
        CognitoLogin.loginUser(user).get(ACCESS_TOKEN),
        title,
        category,
        contributorList,
        CognitoLogin.loginUser(curator).get(ACCESS_TOKEN),
        reference,
        projectIds);
  }

  /**
   * Projects sit on the publication itself rather than in the entity description, so they are added
   * alongside it rather than through the reference map.
   */
  public String createPublishedPublicationWithProjectsUsingTokens(
      String accessToken,
      String title,
      Category category,
      List<Contributor> contributorList,
      String curatorAccessToken,
      Map<String, Object> reference,
      Collection<String> projectIds) {

    var createResponse = createDraftPublicationUsingToken(accessToken);

    var identifier = createResponse.body().jsonPath().getString(IDENTIFIER_FIELD);
    Map<String, Object> responseBody = createResponse.body().jsonPath().getMap("");
    responseBody.remove(CONTEXT_FIELD);

    var entityDescription = createEntityDescription(title, category, contributorList);
    if (reference.containsKey(PUBLICATION_CONTEXT)) {
      ((Map<String, Object>) reference.get(PUBLICATION_CONTEXT))
          .forEach((key, value) ->
              ((Map<String, Object>)
                      ((Map<String, Object>) entityDescription.get(REFERENCE))
                          .get(PUBLICATION_CONTEXT))
                  .put(key, value));
    }
    if (reference.containsKey(PUBLICATION_INSTANCE)) {
      ((Map<String, Object>) reference.get(PUBLICATION_INSTANCE))
          .forEach((key, value) ->
              ((Map<String, Object>)
                      ((Map<String, Object>) entityDescription.get(REFERENCE))
                          .get(PUBLICATION_INSTANCE))
                  .put(key, value));
    }

    responseBody.put(ENTITY_DESCRIPTION_FIELD, entityDescription);
    if (!projectIds.isEmpty()) {
      responseBody.put(PROJECTS_FIELD, researchProjects(projectIds));
    }

    updatePublicationUsingToken(accessToken, responseBody);

    publishUsingToken(curatorAccessToken, identifier);

    return createResponse.jsonPath().get(IDENTIFIER_FIELD);
  }

  private static List<Map<String, Object>> researchProjects(Collection<String> projectIds) {
    return projectIds.stream().map(PublicationFactory::researchProject).toList();
  }

  private static Map<String, Object> researchProject(String projectId) {
    return Map.of(
        TYPE,
        RESEARCH_PROJECT_TYPE,
        ID_FIELD,
        projectId,
        NAME_FIELD,
        RESEARCH_PROJECT_NAME,
        APPROVALS_FIELD,
        List.of());
  }

  public Map<String, Object> buildReferenceMap(
      Map<String, Object> publicationContextMap, Map<String, Object> publicationInstanceMap) {
    return Map.of(
        PUBLICATION_CONTEXT, publicationContextMap, PUBLICATION_INSTANCE, publicationInstanceMap);
  }

  public String createChapterInAnthology(
      User user,
      String title,
      Category category,
      List<Contributor> contributorList,
      User curator,
      String anthologyIdentifier) {
    return createChapterInAnthologyUsingToken(
        CognitoLogin.loginUser(user).get(ACCESS_TOKEN),
        title,
        category,
        contributorList,
        CognitoLogin.loginUser(curator).get(ACCESS_TOKEN),
        anthologyIdentifier);
  }

  public String createChapterInAnthologyUsingToken(
      String accessToken,
      String title,
      Category category,
      List<Contributor> contributorList,
      String curatorAccessToken,
      String anthologyIdentifier) {

    var referenceMap =
        buildReferenceMap(
            new HashMap<>(Map.of("id", baseURI + publicationPath(anthologyIdentifier))),
            new HashMap<>());

    return createPublishedPublicationWithReferenceUsingTokens(
        accessToken, title, category, contributorList, curatorAccessToken, referenceMap);
  }

  public String createAnthologyForChapter(
      User user, String title, User curator, List<Contributor> anthologyEditorList) {
    return createAnthologyForChapterUsingTokens(
        CognitoLogin.loginUser(user).get(ACCESS_TOKEN),
        title,
        CognitoLogin.loginUser(curator).get(ACCESS_TOKEN),
        anthologyEditorList);
  }

  public String createAnthologyForChapterUsingTokens(
      String accessToken,
      String title,
      String curatorAccessToken,
      List<Contributor> anthologyEditorList) {
    var anthologyTitle = "Anthology for " + title;

    return createPublishedPublicationUsingTokens(
        accessToken, anthologyTitle, BOOK_ANTHOLOGY, anthologyEditorList, curatorAccessToken);
  }

  public Map<String, Object> createEntityDescription(
      String title, Category category, List<Contributor> contributorList) {

    var entityDescriptionJsonPath = loadMetadataResource("EntityDescription.json");

    Map<String, Object> entityDescription =
        entityDescriptionJsonPath.getMap(ENTITY_DESCRIPTION_FIELD);
    entityDescription.put("mainTitle", title);

    Map<String, Object> publicationDate =
        entityDescriptionJsonPath.getMap("entityDescription.publicationDate");
    publicationDate.put("day", CURRENT_DAY);
    publicationDate.put("month", CURRENT_MONTH);
    publicationDate.put("year", CURRENT_YEAR);
    entityDescription.put("publicationDate", publicationDate);

    Map<String, Object> reference = createReference(category);
    entityDescription.put(REFERENCE, reference);
    entityDescription.put(CONTRIBUTORS, createContributors(contributorList));

    return entityDescription;
  }

  public Map<String, Object> createReference(Category category) {
    var referenceJsonPath = loadMetadataResource(category.getValue() + "Reference.json");
    return referenceJsonPath.getMap(REFERENCE);
  }

  public void publish(User curator, String identifier) {
    publishUsingToken(CognitoLogin.loginUser(curator).get(ACCESS_TOKEN), identifier);
  }

  public void publishUsingToken(String curatorAccessToken, String identifier) {
    givenAuthenticatedJsonRequest(curatorAccessToken)
        .post(publishPublicationPath(identifier))
        .then()
        .statusCode(HTTP_ACCEPTED);
    awaitStatus(
        () -> givenAuthenticatedJsonRequest(curatorAccessToken).get(publicationPath(identifier)),
        PUBLISHED);
  }

  /** Unpublishes the publication as its owner and waits until the owner sees it unpublished. */
  public void unpublish(User owner, String identifier) {
    givenAuthenticatedJsonRequestAsUser(owner)
        .body(unpublishRequest())
        .put(publicationPath(identifier))
        .then()
        .statusCode(HTTP_ACCEPTED);
    awaitStatus(owner, identifier, UNPUBLISHED);
  }

  public static Map<String, String> unpublishRequest() {
    return Map.of(
        TYPE, "UnpublishPublicationRequest", "comment", "Unpublished by an API integration test");
  }

  /**
   * Polls until the reader sees the publication with the expected status. publication-api reads
   * publications from an eventually consistent index, so a change is not necessarily visible right
   * after the request that made it (NP-52125).
   */
  public void awaitStatus(User reader, String identifier, String expectedStatus) {
    awaitStatus(
        () -> givenAuthenticatedJsonRequestAsUser(reader).get(publicationPath(identifier)),
        expectedStatus);
  }

  private static void awaitStatus(Callable<Response> fetchPublication, String expectedStatus) {
    pollUntil(
        fetchPublication, settledWhen(STATUS_FIELD, expectedStatus, PublicationFactory::statusOf));
  }

  private static String statusOf(Response response) {
    return response.getStatusCode() == HTTP_OK
        ? response.jsonPath().getString(STATUS_FIELD)
        : "HTTP " + response.getStatusCode();
  }

  private static Map<String, Object> publicationInstanceOf(Map<String, Object> publication) {
    var reference = (Map<String, Object>) entityDescriptionOf(publication).get(REFERENCE);
    return (Map<String, Object>) reference.get(PUBLICATION_INSTANCE);
  }

  private static Map<String, Object> entityDescriptionOf(Map<String, Object> publication) {
    return (Map<String, Object>) publication.get(ENTITY_DESCRIPTION_FIELD);
  }

  public List<ContributorPayload> createContributors(List<Contributor> contributors) {
    return IntStream.range(0, contributors.size())
        .mapToObj(index -> ContributorPayload.from(contributors.get(index), index + 1))
        .toList();
  }
}
