package no.sikt;

import no.sikt.nva.apitest.base.User;

public record Contributor(User user, Role role, boolean verified) {

  public Contributor(User user, Role role) {
    this(user, role, true);
  }

  public static Contributor asCreator(User user) {
    return new Contributor(user, Role.CREATOR);
  }

  public static Contributor asUnverifiedCreator(User user) {
    return new Contributor(user, Role.CREATOR, false);
  }

  public boolean isCreator() {
    return Role.CREATOR == role;
  }
}
