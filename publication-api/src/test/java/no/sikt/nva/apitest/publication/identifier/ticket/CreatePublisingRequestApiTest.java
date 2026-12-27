package no.sikt.nva.apitest.publication.identifier.ticket;

import static no.sikt.Category.ACADEMIC_ARTICLE;
import static no.sikt.nva.apitest.base.UserFixtures.UIB_CREATOR;
import static no.sikt.nva.apitest.publication.file.FileUploadFlow.completeUpload;
import static no.sikt.nva.apitest.publication.file.FileUploadFlow.createFileUpload;
import static no.sikt.nva.apitest.publication.file.FileUploadFlow.prepareFileUpload;
import static no.sikt.nva.apitest.publication.file.FileUploadFlow.uploadToPresignedUrl;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import no.sikt.nva.apitest.publication.PublicationTestBase;

@ExtendWith(SoftAssertionsExtension.class)
class CreatePublisingRequestApiTest extends PublicationTestBase {

  /** Creating a publishing request on a Publication returns {@code 201 Created} */
  @Test
  void shouldCreatePublishingRequest(SoftAssertions softly) {
    var publicationIdentifier =
        PUBLICATION_FACTORY.createPublishedPublication(ACADEMIC_ARTICLE, randomTitle());

    var upload = createFileUpload(UIB_CREATOR, publicationIdentifier);
    var eTag = uploadToPresignedUrl(prepareFileUpload(UIB_CREATOR, publicationIdentifier, upload));
    var completeResponse = completeUpload(UIB_CREATOR, publicationIdentifier, upload, eTag);

    softly.assertThat(publishingRequest.owner()).isEqualTo(UIB_CREATOR.cristinId());
    softly.assertThat(publishingRequest.isOwnedBy(UIB)).isTrue();
    softly.assertThat(publishingRequest.publicationIdentifier()).isEqualTo(publicationIdentifier);
  }

}
