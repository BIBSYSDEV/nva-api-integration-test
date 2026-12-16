package no.sikt.nva.apitest.kanalregister;

/** The two Kanalregister environments; every test runs identically against both. */
public enum ChannelRegistryEnvironment {
  PRODUCTION("https://kr-nva.dataporten-api.no/nva-api", true),
  TEST("https://kar-test.dataporten-api.no/nva-api", false);

  private final String apiHost;
  private final boolean xMarkInSearchHits;

  ChannelRegistryEnvironment(String apiHost, boolean xMarkInSearchHits) {
    this.apiHost = apiHost;
    this.xMarkInSearchHits = xMarkInSearchHits;
  }

  public String getApiHost() {
    return apiHost;
  }

  /**
   * As of 2026-12-16, search hits in the test environment do not mark X-channels at all:
   * levelDisplay carries the counting level and underDiscussion is false, even though lookups there
   * return X and true. The X mark in search hits is therefore only tested in the production
   * environment.
   */
  public boolean hasXMarkInSearchHits() {
    return xMarkInSearchHits;
  }
}
