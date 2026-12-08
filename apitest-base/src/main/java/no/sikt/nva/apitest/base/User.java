package no.sikt.nva.apitest.base;

import io.restassured.RestAssured;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public record User(String name, String userId, String cristinId, Collection<String> affiliations) {

  public User {
    affiliations = List.copyOf(affiliations);
  }

  public User(String name, String userId, String cristinId, String... affiliations) {
    this(name, userId, cristinId, List.of(affiliations));
  }

  public static Builder builder() {
    return new Builder();
  }

  public Builder copy() {
    return builder()
        .withName(name)
        .withUserId(userId)
        .withCristinId(cristinId)
        .withAffiliations(affiliations);
  }

  public String extractAffiliation(Affiliation affiliation) {
    return this.affiliations.stream()
        .filter(aff -> aff.equals(affiliation.getValue()))
        .findFirst()
        .get();
  }

  public String lastName() {
    return List.of(name.split(" ")).getLast();
  }

  public String firstName() {
    return name.replace(lastName(), "").trim();
  }

  public String cristinUri() {
    return "%s/cristin/person/%s".formatted(RestAssured.baseURI, cristinIdentifier());
  }

  /** The person's Cristin identifier, without the organization suffix in {@code cristinId}. */
  public String cristinIdentifier() {
    return cristinId.split("@")[0];
  }

  public static final class Builder {
    private String name;
    private String userId;
    private String cristinId;
    private Collection<String> affiliations;

    private Builder() {}

    public Builder withName(String name) {
      this.name = name;
      return this;
    }

    public Builder withUserId(String userId) {
      this.userId = userId;
      return this;
    }

    public Builder withCristinId(String cristinId) {
      this.cristinId = cristinId;
      return this;
    }

    public Builder withAffiliations(Collection<String> affiliations) {
      this.affiliations = affiliations;
      return this;
    }

    public Builder withAffiliations(Affiliation... affiliations) {
      this.affiliations = Stream.of(affiliations).map(Affiliation::getValue).toList();
      return this;
    }

    public User build() {
      return new User(name, userId, cristinId, affiliations);
    }
  }
}
