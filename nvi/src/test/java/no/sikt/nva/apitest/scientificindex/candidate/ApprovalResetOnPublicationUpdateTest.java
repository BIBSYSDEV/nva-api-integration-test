package no.sikt.nva.apitest.scientificindex.candidate;

import static java.net.HttpURLConnection.HTTP_OK;
import static java.util.UUID.randomUUID;
import static no.sikt.Category.ACADEMIC_ARTICLE;
import static no.sikt.Category.ACADEMIC_REVIEW_ARTICLE;
import static no.sikt.Category.PROFESSIONAL_ARTICLE;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_NVI_CURATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_PUBLISHING_CURATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIS_CREATOR;
import static no.sikt.nva.apitest.base.UserFixtures.UIS_NVI_CURATOR;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.APPROVED;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.NEW;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.PENDING;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.REJECTED;
import static no.sikt.nva.apitest.scientificindex.NviApprovals.updateApprovalStatus;

import io.qameta.allure.Description;
import java.util.List;
import no.sikt.Category;
import no.sikt.Contributor;
import no.sikt.nva.apitest.scientificindex.NviCandidate;
import no.sikt.nva.apitest.scientificindex.ScientificIndexTestBase;
import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(SoftAssertionsExtension.class)
@DisplayName("NVI approvals after a published publication is updated")
class ApprovalResetOnPublicationUpdateTest extends ScientificIndexTestBase {

  private static final String REJECTION_REASON = "Rejected by API integration test";
  private static final String APPROVALS_FIELD = "approvals";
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

  private static NviCandidate createCandidateDecidedByBothInstitutions() {
    var contributors =
        List.of(Contributor.asCreator(UIB_CREATOR), Contributor.asCreator(UIS_CREATOR));
    var candidate =
        CANDIDATE_FACTORY.createCandidate(title(), UIB_PUBLISHING_CURATOR, contributors);
    updateApprovalStatus(UIB_NVI_CURATOR, candidate, REJECTED, REJECTION_REASON)
        .then()
        .statusCode(HTTP_OK);
    updateApprovalStatus(UIS_NVI_CURATOR, candidate, APPROVED).then().statusCode(HTTP_OK);
    return candidate;
  }

  private static void updatePublicationType(NviCandidate candidate, Category category) {
    PUBLICATION_FACTORY.updatePublicationType(
        UIB_PUBLISHING_CURATOR, candidate.publicationIdentifier(), category);
  }
}
