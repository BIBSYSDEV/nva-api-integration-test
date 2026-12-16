package no.sikt.nva.apitest.kanalregister.findjournalserie;

import static no.sikt.nva.apitest.kanalregister.ChannelAssertions.assertCeasedChannelListsSuccessor;
import static no.sikt.nva.apitest.kanalregister.ChannelAssertions.assertCountingLevelAndXMark;
import static no.sikt.nva.apitest.kanalregister.ChannelAssertions.assertLevelDisplayMatchesLevel;
import static no.sikt.nva.apitest.kanalregister.ChannelAssertions.assertLevelForYear;
import static no.sikt.nva.apitest.kanalregister.ChannelAssertions.assertLevelHistoryIncludesYear;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.ACP;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.JCICS;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.JCICS_CEASED_YEAR;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.JCICS_SUCCESSOR_PID;
import static no.sikt.nva.apitest.kanalregister.ChannelFixtures.JCM;
import static no.sikt.nva.apitest.kanalregister.ChannelRegistryRequests.lookUp;
import static no.sikt.nva.apitest.kanalregister.ChannelSchemas.assertMatchesChannelSchema;

import io.qameta.allure.Description;
import io.qameta.allure.Issue;
import no.sikt.nva.apitest.kanalregister.ChannelRegistryTestBase;
import no.sikt.nva.apitest.kanalregister.SharedResponse;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("GET /findjournalserie/{pid}/{year}")
class FindJournalserieByPidAndYearTest extends ChannelRegistryTestBase {

  private static final String RESOURCE = "findjournalserie";

  private static final SharedResponse ACP_LOOKUP =
      new SharedResponse(env -> lookUp(env, RESOURCE, ACP.pid(), ACP.year()));

  private static final SharedResponse JCM_LOOKUP =
      new SharedResponse(env -> lookUp(env, RESOURCE, JCM.pid(), JCM.year()));

  private static final SharedResponse JCICS_LOOKUP =
      new SharedResponse(env -> lookUp(env, RESOURCE, JCICS.pid(), JCICS.year()));

  /** A lookup returns the level for the requested year, like search does. */
  @Test
  @DisplayName("Lookup returns level for the requested year")
  @Description
  @Issue("NP-51485")
  void shouldReturnLevelForRequestedYear(SoftAssertions softly) {
    assertLevelForYear(softly, ACP_LOOKUP.jsonPathForEnvironment(environment), ACP);
  }

  /** A lookup exposes levelDisplay, without which X-channels cannot be distinguished. */
  @Test
  @DisplayName("Lookup exposes levelDisplay alongside level")
  @Description
  @Issue("NP-51483")
  @Disabled("Fails in all environments and the correct behavior is unclear, see NP-51483")
  void shouldExposeLevelDisplay(SoftAssertions softly) {
    assertLevelDisplayMatchesLevel(softly, ACP_LOOKUP.jsonPathForEnvironment(environment), ACP);
  }

  /** A lookup's levelHistories includes the requested year. */
  @Test
  @DisplayName("Level history includes the requested year")
  @Description
  void shouldIncludeRequestedYearInLevelHistory(SoftAssertions softly) {
    assertLevelHistoryIncludesYear(softly, ACP_LOOKUP.jsonPathForEnvironment(environment), ACP);
  }

  /** A lookup on an X-channel has the counting level and the X mark separately. */
  @Test
  @DisplayName("X-channels carry counting level and X mark separately")
  @Description
  @Issue("NP-51486")
  void shouldExposeCountingLevelAndXMarkSeparately(SoftAssertions softly) {
    assertCountingLevelAndXMark(softly, JCM_LOOKUP.jsonPathForEnvironment(environment), JCM);
  }

  /** The levelHistories entry of an X-channel carries the counting level, never the X mark. */
  @Test
  @DisplayName("Level history of an X-channel carries the counting level")
  @Description
  @Issue("NP-52646")
  void shouldCarryCountingLevelInLevelHistoryOfXChannel(SoftAssertions softly) {
    assertLevelHistoryIncludesYear(softly, JCM_LOOKUP.jsonPathForEnvironment(environment), JCM);
  }

  /** A lookup on a ceased channel returns that channel and its level, not its successor. */
  @Test
  @DisplayName("Ceased channel is returned itself with its successor listed")
  @Description
  @Issue("NP-52646")
  void shouldReturnCeasedChannelInsteadOfSuccessor(SoftAssertions softly) {
    var response = JCICS_LOOKUP.jsonPathForEnvironment(environment);

    assertCeasedChannelListsSuccessor(
        softly, response, JCICS, JCICS_CEASED_YEAR, JCICS_SUCCESSOR_PID);
    assertLevelForYear(softly, response, JCICS);
  }

  /** The response body for a ceased channel with a successor matches the channel JSON Schema. */
  @Test
  @DisplayName("Response for a ceased channel matches the channel contract")
  @Description
  @Issue("NP-52646")
  void shouldMatchChannelContractForCeasedChannel(SoftAssertions softly) {
    assertMatchesChannelSchema(softly, JCICS_LOOKUP.bodyForEnvironment(environment));
  }

  /** The response body matches the shared channel JSON Schema. */
  @Test
  @DisplayName("Response matches the channel contract")
  @Description
  void shouldMatchChannelContract(SoftAssertions softly) {
    assertMatchesChannelSchema(softly, ACP_LOOKUP.bodyForEnvironment(environment));
  }
}
