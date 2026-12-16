package no.sikt.nva.apitest.kanalregister.findjournalserie;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_MOVED_PERM;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static no.sikt.nva.apitest.kanalregister.ChannelAssertions.assertLevelIsForCurrentYearOrAbsent;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.ACP;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.JCM;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.JCM_SUPERSEDED_PID;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.MALFORMED_PID;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.UNKNOWN_PID;
import static no.sikt.nva.apitest.kanalregister.ChannelRegistryRequests.lookUpWithoutStatusCheckOrRedirect;
import static no.sikt.nva.apitest.kanalregister.ChannelRegistryRequests.lookUpWithoutYear;
import static no.sikt.nva.apitest.kanalregister.ChannelSchemas.assertMatchesChannelSchema;

import io.qameta.allure.Description;
import io.qameta.allure.Issue;
import no.sikt.nva.apitest.kanalregister.ChannelRegistryTestBase;
import no.sikt.nva.apitest.kanalregister.SharedResponse;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("GET /findjournalserie/{pid}")
class FindJournalserieByPidTest extends ChannelRegistryTestBase {

  private static final String RESOURCE = "findjournalserie";

  private static final SharedResponse ACP_LOOKUP =
      new SharedResponse(env -> lookUpWithoutYear(env, RESOURCE, ACP.pid()));

  /** A lookup without year returns the current year's level or null. */
  @Test
  @DisplayName("Lookup without year does not return the highest-year level")
  @Description
  void shouldNotReturnHighestYearLevel(SoftAssertions softly) {
    assertLevelIsForCurrentYearOrAbsent(softly, ACP_LOOKUP.jsonPathForEnvironment(environment));
  }

  /** A superseded PID answers 301 with a Location header pointing to the current PID. */
  @Test
  @DisplayName("Superseded PID redirects to the current PID")
  @Description
  @Issue("NP-52646")
  void shouldRedirectSupersededPidToCurrentPid(SoftAssertions softly) {
    var response = lookUpWithoutStatusCheckOrRedirect(environment, RESOURCE, JCM_SUPERSEDED_PID);

    softly.assertThat(response.statusCode()).as("status code").isEqualTo(HTTP_MOVED_PERM);
    softly
        .assertThat(response.getHeader("Location"))
        .as("Location")
        .isEqualTo("%s/%s/%s".formatted(environment.getApiHost(), RESOURCE, JCM.pid()));
  }

  /** A well-formed PID that does not exist answers 404, and a malformed PID answers 400. */
  @Test
  @DisplayName("Unknown PID is not found and malformed PID is a bad request")
  @Description
  @Issue("NP-52646")
  void shouldRejectUnknownAndMalformedPid(SoftAssertions softly) {
    var unknownPid = lookUpWithoutStatusCheckOrRedirect(environment, RESOURCE, UNKNOWN_PID);
    var malformedPid = lookUpWithoutStatusCheckOrRedirect(environment, RESOURCE, MALFORMED_PID);

    softly.assertThat(unknownPid.statusCode()).as("unknown PID").isEqualTo(HTTP_NOT_FOUND);
    softly.assertThat(malformedPid.statusCode()).as("malformed PID").isEqualTo(HTTP_BAD_REQUEST);
  }

  /** The response body matches the shared channel JSON Schema. */
  @Test
  @DisplayName("Response matches the channel contract")
  @Description
  void shouldMatchChannelContract(SoftAssertions softly) {
    assertMatchesChannelSchema(softly, ACP_LOOKUP.bodyForEnvironment(environment));
  }
}
