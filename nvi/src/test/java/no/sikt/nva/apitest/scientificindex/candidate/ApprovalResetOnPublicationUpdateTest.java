package no.sikt.nva.apitest.scientificindex.candidate;

import static java.net.HttpURLConnection.HTTP_OK;
import static java.util.UUID.randomUUID;
import static no.sikt.Category.ACADEMIC_ARTICLE;
import static no.sikt.Category.ACADEMIC_REVIEW_ARTICLE;
import static no.sikt.Category.PROFESSIONAL_ARTICLE;
import static no.sikt.Contributor.asCreator;
import static no.sikt.Contributor.asUnverifiedCreator;
import static no.sikt.nva.apitest.base.Affiliation.OSLO_MET;
import static no.sikt.nva.apitest.base.Affiliation.UIB;
import static no.sikt.nva.apitest.base.Affiliation.UIS;
import static no.sikt.nva.apitest.base.CurrentTimeConstants.CURRENT_DAY;
import static no.sikt.nva.apitest.base.UserFixtures.OSLO_MET_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CONTRIBUTOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_NVI_CURATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_PUBLISHING_CURATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIS_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIS_NVI_CURATOR;
import static no.sikt.nva.apitest.publication.PublicationFields.CONTRIBUTORS;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.APPROVED;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.NEW;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.PENDING;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.REJECTED;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.updateApprovalStatus;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import io.qameta.allure.Description;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import no.sikt.Category;
import no.sikt.Contributor;
import no.sikt.nva.apitest.base.Affiliation;
import no.sikt.nva.apitest.scientificindex.NviCandidate;
import no.sikt.nva.apitest.scientificindex.ScientificIndexTestBase;
import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(SoftAssertionsExtension.class)
@DisplayName("NVI approvals after a published publication is updated")
class ApprovalResetOnPublicationUpdateTest extends ScientificIndexTestBase {

  private static final String REJECTION_REASON = "Rejected by API integration test";
  private static final String FINALIZED_BY = "finalizedBy";
  private static final String FINALIZED_DATE = "finalizedDate";
  private static final String REASON = "reason";
  private static final String MAIN_TITLE = "mainTitle";
  private static final String PUBLICATION_DATE = "publicationDate";
  private static final String DAY = "day";
  private static final String FIRST_DAY = "1";
  private static final String SECOND_DAY = "2";
  private static final String APPROVALS_FIELD = "approvals";
  private static final String STATUS = "status";
  private static final String FINALIZED_BY_FIELD = "approvals.finalizedBy";
  private static final String FINALIZED_DATE_FIELD = "approvals.finalizedDate";
  private static final String REASON_FIELD = "approvals.reason";

  private static String title() {
    return "NVI - Approval reset test - %s".formatted(randomUUID());
  }

  /**
   * Changing the publication type resets the approvals of every institution, both the rejected and
   * the approved one. The curators stay assigned, so the status is Pending and not New.
   */
  @Test
  @DisplayName("Changed publication type resets all approvals")
  @Description
  void shouldResetAllApprovalsWhenPublicationTypeChanges(SoftAssertions softly) {
    var candidate = createCandidateDecidedByBothInstitutions();

    updatePublicationType(candidate, ACADEMIC_REVIEW_ARTICLE);

    var response = CANDIDATE_FACTORY.awaitAllApprovalsWithStatus(candidate, PENDING).jsonPath();
    softly.assertThat(response.getList(APPROVALS_FIELD)).hasSize(2);
    softly.assertThat(response.getList(FINALIZED_BY_FIELD)).containsOnlyNulls();
    softly.assertThat(response.getList(FINALIZED_DATE_FIELD)).containsOnlyNulls();
    softly.assertThat(response.getList(REASON_FIELD)).containsOnlyNulls();
  }

  /**
   * A publication that stops being a candidate loses its approvals. When it becomes a candidate
   * again, every institution gets a new, unassigned approval instead of its earlier decision.
   */
  @Test
  @DisplayName("Publication that becomes candidate again gets new approvals")
  @Description
  void shouldCreateNewApprovalsWhenPublicationBecomesCandidateAgain(SoftAssertions softly) {
    var candidate = createCandidateDecidedByBothInstitutions();

    updatePublicationType(candidate, PROFESSIONAL_ARTICLE);
    CANDIDATE_FACTORY.awaitNotCandidate(candidate);
    updatePublicationType(candidate, ACADEMIC_ARTICLE);

    var response = CANDIDATE_FACTORY.awaitAllApprovalsWithStatus(candidate, NEW).jsonPath();
    softly.assertThat(response.getList(APPROVALS_FIELD)).hasSize(2);
    softly.assertThat(response.getList(FINALIZED_BY_FIELD)).containsOnlyNulls();
    softly.assertThat(response.getList(FINALIZED_DATE_FIELD)).containsOnlyNulls();
    softly.assertThat(response.getList(REASON_FIELD)).containsOnlyNulls();
  }

  /**
   * A change in the creators of one institution resets the approval of that institution only. The
   * other institution has the same creators and the same points, and keeps its decision.
   */
  @ParameterizedTest
  @MethodSource("creatorChangeProvider")
  @DisplayName("Changed creator resets only the approval of the creator's institution")
  @Description
  void shouldOnlyResetInstitutionWhereCreatorChanges(
      Contributor creator, Contributor updatedCreator, SoftAssertions softly) {
    var candidate = createCandidateDecidedByBothInstitutions(creator);

    updateCreators(candidate, List.of(updatedCreator, asCreator(UIS_CREATOR)));

    var expectedStatuses = Map.of(UIB.getValue(), PENDING, UIS.getValue(), APPROVED);
    var response = CANDIDATE_FACTORY.awaitApprovalStatuses(candidate, expectedStatuses).jsonPath();
    softly.assertThat(response.getString(approvalField(UIB, FINALIZED_BY))).isNull();
    softly.assertThat(response.getString(approvalField(UIB, FINALIZED_DATE))).isNull();
    softly.assertThat(response.getString(approvalField(UIB, REASON))).isNull();
    softly.assertThat(response.getString(approvalField(UIS, FINALIZED_BY))).isNotNull();
  }

  private static Stream<Arguments> creatorChangeProvider() {
    var renamedCreator = UIB_CREATOR.copy().withName("Renamed UiB ApiTestUser").build();
    return Stream.of(
        argumentSet(
            "Creator replaced by another", asCreator(UIB_CREATOR), asCreator(UIB_CONTRIBUTOR)),
        argumentSet(
            "Verified creator becomes unverified",
            asCreator(UIB_CREATOR),
            asUnverifiedCreator(UIB_CREATOR)),
        argumentSet(
            "Unverified creator becomes verified",
            asUnverifiedCreator(UIB_CREATOR),
            asCreator(UIB_CREATOR)),
        argumentSet(
            "Unverified creator is renamed",
            asUnverifiedCreator(UIB_CREATOR),
            asUnverifiedCreator(renamedCreator)));
  }

  /**
   * A creator from a new institution changes the number of creator shares, so the points of every
   * institution change. All existing approvals are reset and the new institution gets a new one.
   */
  @Test
  @DisplayName("Creator from new institution resets all approvals")
  @Description
  void shouldResetAllApprovalsWhenCreatorFromNewInstitutionIsAdded(SoftAssertions softly) {
    var candidate = createCandidateDecidedByBothInstitutions();

    updateCreators(
        candidate,
        List.of(asCreator(UIB_CREATOR), asCreator(UIS_CREATOR), asCreator(OSLO_MET_CREATOR)));

    var expectedStatuses =
        Map.of(UIB.getValue(), PENDING, UIS.getValue(), PENDING, OSLO_MET.getValue(), NEW);
    var response = CANDIDATE_FACTORY.awaitApprovalStatuses(candidate, expectedStatuses).jsonPath();
    softly.assertThat(response.getList(FINALIZED_BY_FIELD)).containsOnlyNulls();
    softly.assertThat(response.getList(FINALIZED_DATE_FIELD)).containsOnlyNulls();
    softly.assertThat(response.getList(REASON_FIELD)).containsOnlyNulls();
  }

  /**
   * A creator who moves to another institution removes the approval of the old institution and
   * gives the new institution a new one. The number of creator shares is the same, so the third
   * institution has the same creators and the same points, and keeps its decision.
   */
  @Test
  @DisplayName("Creator moved to another institution keeps the approval of the others")
  @Description
  void shouldKeepApprovalOfOtherInstitutionWhenCreatorMovesToNewInstitution(SoftAssertions softly) {
    var candidate = createCandidateDecidedByBothInstitutions();
    var creatorMovedToOsloMet = UIB_CREATOR.copy().withAffiliations(OSLO_MET).build();

    updateCreators(candidate, List.of(asCreator(creatorMovedToOsloMet), asCreator(UIS_CREATOR)));

    var expectedStatuses = Map.of(UIS.getValue(), APPROVED, OSLO_MET.getValue(), NEW);
    var response = CANDIDATE_FACTORY.awaitApprovalStatuses(candidate, expectedStatuses).jsonPath();
    softly.assertThat(response.getString(approvalField(UIS, FINALIZED_BY))).isNotNull();
    softly.assertThat(response.getString(approvalField(OSLO_MET, FINALIZED_BY))).isNull();
  }

  /**
   * A change that does not affect creators, points, channel, type or year keeps every approval. The
   * title is changed together with each change, so the test can wait until the candidate is indexed
   * with the new title and know that the update has been evaluated.
   */
  @ParameterizedTest
  @MethodSource("unrelatedChangeProvider")
  @DisplayName("Change that does not affect NVI keeps all approvals")
  @Description
  void shouldKeepApprovalsWhenChangeDoesNotAffectNvi(
      Consumer<Map<String, Object>> change, SoftAssertions softly) {
    var candidate = createCandidateDecidedByBothInstitutions();
    var updatedTitle = title();

    PUBLICATION_FACTORY.updateEntityDescription(
        UIB_PUBLISHING_CURATOR,
        candidate.publicationIdentifier(),
        change.andThen(entityDescription -> entityDescription.put(MAIN_TITLE, updatedTitle)));
    CANDIDATE_FACTORY.awaitIndexedTitle(UIB_NVI_CURATOR, candidate, updatedTitle);

    var response =
        CANDIDATE_FACTORY
            .fetchCandidateByPublicationIdentifier(
                UIB_NVI_CURATOR, candidate.publicationIdentifier())
            .jsonPath();
    softly.assertThat(response.getString(approvalField(UIB, STATUS))).isEqualTo(REJECTED);
    softly.assertThat(response.getString(approvalField(UIB, REASON))).isEqualTo(REJECTION_REASON);
    softly.assertThat(response.getString(approvalField(UIS, STATUS))).isEqualTo(APPROVED);
    softly.assertThat(response.getList(FINALIZED_BY_FIELD)).hasSize(2).doesNotContainNull();
  }

  private static Stream<Arguments> unrelatedChangeProvider() {
    return Stream.of(
        unrelatedChange("Only the title", entityDescription -> {}),
        unrelatedChange(
            "Publication day within the same year",
            ApprovalResetOnPublicationUpdateTest::changePublicationDay),
        unrelatedChange(
            "Order of the creators", ApprovalResetOnPublicationUpdateTest::swapCreators));
  }

  private static Arguments unrelatedChange(String name, Consumer<Map<String, Object>> change) {
    return argumentSet(name, change);
  }

  private static void changePublicationDay(Map<String, Object> entityDescription) {
    var publicationDate = (Map<String, Object>) entityDescription.get(PUBLICATION_DATE);
    publicationDate.put(DAY, FIRST_DAY.equals(CURRENT_DAY) ? SECOND_DAY : FIRST_DAY);
  }

  private static void swapCreators(Map<String, Object> entityDescription) {
    var swappedCreators = List.of(asCreator(UIS_CREATOR), asCreator(UIB_CREATOR));
    entityDescription.put(CONTRIBUTORS, PUBLICATION_FACTORY.createContributors(swappedCreators));
  }

  private static NviCandidate createCandidateDecidedByBothInstitutions() {
    return createCandidateDecidedByBothInstitutions(asCreator(UIB_CREATOR));
  }

  private static NviCandidate createCandidateDecidedByBothInstitutions(Contributor uibCreator) {
    var contributors = List.of(uibCreator, asCreator(UIS_CREATOR));
    var candidate =
        CANDIDATE_FACTORY.createCandidate(title(), UIB_PUBLISHING_CURATOR, contributors);
    updateApprovalStatus(UIB_NVI_CURATOR, candidate, REJECTED, REJECTION_REASON)
        .then()
        .statusCode(HTTP_OK);
    updateApprovalStatus(UIS_NVI_CURATOR, candidate, APPROVED).then().statusCode(HTTP_OK);
    return candidate;
  }

  private static String approvalField(Affiliation institution, String field) {
    return "approvals.find { it.institutionId == '%s' }.%s"
        .formatted(institution.getValue(), field);
  }

  private static void updateCreators(NviCandidate candidate, List<Contributor> creators) {
    PUBLICATION_FACTORY.updateContributors(
        UIB_PUBLISHING_CURATOR, candidate.publicationIdentifier(), creators);
  }

  private static void updatePublicationType(NviCandidate candidate, Category category) {
    PUBLICATION_FACTORY.updatePublicationType(
        UIB_PUBLISHING_CURATOR, candidate.publicationIdentifier(), category);
  }
}
