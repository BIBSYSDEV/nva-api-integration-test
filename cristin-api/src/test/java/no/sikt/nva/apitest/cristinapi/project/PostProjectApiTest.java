package no.sikt.nva.apitest.cristinapi.project;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.qameta.allure.Description;
import no.sikt.nva.apitest.cristinapi.CristinApiTestBase;

class PostProjectApiTest extends CristinApiTestBase {

    /** Creates a new project and returns status {@code 201 Created} */
    @Test 
    @DisplayName("Creates a new project")
    @Description 
    void shouldCreateProject() {

    }

    /** When not authenticated returns status {@code 401 Unauthorized}  */
    @Test 
    @DisplayName("Returns Unauthorized when not authenticated")
    @Description 
    void shouldReturnUnauthorizedWhenNotAuthenticated() {

    }



}
