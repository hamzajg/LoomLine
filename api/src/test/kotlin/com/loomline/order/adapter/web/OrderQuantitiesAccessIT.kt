package com.loomline.order.adapter.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

@QuarkusTest
class OrderQuantitiesAccessIT {

    @Test
    @TestSecurity(user = "supervisor", roles = ["production-supervisor"])
    fun `supervisor can read quantity breakdowns but cannot change them`() {
        val missingOrderId = "00000000-0000-0000-0000-000000000001"

        given()
            .`when`()
            .get("/api/orders/{id}/quantities", missingOrderId)
            .then()
            .statusCode(404)
            .body("code", equalTo("ORDER_NOT_FOUND"))

        given()
            .contentType(ContentType.JSON)
            .body(mapOf("lines" to emptyList<Any>()))
            .`when`()
            .put("/api/orders/{id}/quantities", missingOrderId)
            .then()
            .statusCode(403)
            .body("code", equalTo("FORBIDDEN"))
    }
}
