package no.sikt.nva.apitest.cristinservice;

/** Paths used by the tests in this module. */
public final class CristinServicePaths {

  private static final String PERSON_BASE_PATH = "/cristin/person";

  public static final String PERSON_LOOKUP_PATH = PERSON_BASE_PATH + "/identityNumber";
  public static final String PERSON_EMPLOYMENTS_PATH =
      PERSON_BASE_PATH + "/{identifier}/employment";
  public static final String PERSON_EMPLOYMENT_PATH =
      PERSON_EMPLOYMENTS_PATH + "/{employmentIdentifier}";

  private CristinServicePaths() {}
}
