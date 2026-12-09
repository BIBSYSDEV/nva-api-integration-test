# Cristin service tests

Tests for the endpoints under `/cristin/` in NVA's API, served by
[nva-cristin-service](https://github.com/BIBSYSDEV/nva-cristin-service) in front of Cristin. The tests
of Cristin's own API are in `cristin-api`. The two are kept apart because the `cristin-api` tests
point RestAssured's global base URI at Cristin's API, while these tests use NVA's API, which
`IntegrationTestBase` sets.

## Person lookup by national identity number

`LookupPersonByNinApiTest` tests `POST /cristin/person/identityNumber` in nva-cristin-service as a
third party. API Gateway accepts the request only with the `third-party/person-lookup-by-nin`
scope, and the handler has no scope check of its own, so these tests are where the scope rejection
is verified.

The tests check that a lookup without a token, and a lookup with a valid token that lacks the
scope, are both rejected. The token comes from `ApiTestApprovalClientUib`, the external client
the approval tests use, which is seeded by
[NVA-end-to-end-testing](https://github.com/BIBSYSDEV/NVA-end-to-end-testing) with the
`third-party/approval-upsert` scope only.

The request body carries a synthetic national identity number. The number is redacted from
the Allure report, and request logging on failure is turned off for these requests, so it never
reaches test output.

## Person employments as a third party

`GetPersonEmploymentsAsThirdPartyApiTest` tests `GET /cristin/person/{identifier}/employment` in
nva-cristin-service as a third party. API Gateway accepts a client credentials token only with the
`third-party/employment-upsert` scope, and the handler then returns only the employments at the
client's own institution.

The tests use `ApiTestEmploymentUpsertClientSikt` (client name `api-test-employment-upsert-sikt`),
seeded by [NVA-end-to-end-testing](https://github.com/BIBSYSDEV/NVA-end-to-end-testing) at Sikt
(`20754.0.0.0`) with the `third-party/employment-upsert` scope. They check that:

- a request without a token, or with a token lacking the scope, is rejected,
- a person employed at Sikt and elsewhere is returned with only the Sikt employments,
- a person not employed at Sikt is returned with no employments.

## Creating employments as a third party

`PostPersonEmploymentAsThirdPartyApiTest` tests `POST /cristin/person/{identifier}/employment` as a
third party, with the same clients as the GET tests. It checks that:

- a request without a token, or with a token lacking the scope, is rejected,
- the Sikt client can create an employment at Sikt,
- the Sikt client can not create an employment at another institution (`403 Forbidden`).

The employment is created on person 43419 at the Sikt unit `20754.2.0.0`. Cristin rejects a
duplicate employment, so the test first removes any employment at that unit left by an earlier run,
through Cristin's own API. It matches on the unit, not the institution, so the person's other Sikt
employments, which the GET tests rely on, are left alone.
