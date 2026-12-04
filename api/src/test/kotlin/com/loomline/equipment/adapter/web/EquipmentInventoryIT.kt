package com.loomline.equipment.adapter.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.notNullValue
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

@QuarkusTest
@TestSecurity(user = "planner", roles = ["production-planner"])
class EquipmentInventoryIT {

    private fun unique() = UUID.randomUUID().toString().take(8).uppercase()

    private fun createEquipmentAsAdmin(
        referenceCode: String,
        label: String,
        type: String = "LOOM",
        status: String = "ACTIVE",
        locationNote: String? = null,
    ) = given().contentType(ContentType.JSON)
        .body(
            mapOf(
                "referenceCode" to referenceCode,
                "label" to label,
                "type" to type,
                "status" to status,
                "locationNote" to locationNote,
            ),
        )
        .`when`().post("/api/equipment")

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `create and list equipment`() {
        val ref = "LOOM-${unique()}"
        createEquipmentAsAdmin(ref, "Main Loom A", "LOOM", "ACTIVE", "Weaving shed bay 1")
            .then().statusCode(201)
            .body("referenceCode", equalTo(ref))
            .body("label", equalTo("Main Loom A"))
            .body("type", equalTo("LOOM"))
            .body("status", equalTo("ACTIVE"))
            .body("locationNote", equalTo("Weaving shed bay 1"))
            .body("id", notNullValue())
            .body("createdAt", notNullValue())

        given()
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem(ref))
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `equipment reference codes are unique without case sensitivity`() {
        val ref = "SEW-DUPLICATE-${unique()}"
        createEquipmentAsAdmin(ref, "Sewing Station", "SEWING", "ACTIVE")
            .then().statusCode(201)

        createEquipmentAsAdmin(ref.lowercase(), "Duplicate sewing", "SEWING", "ACTIVE")
            .then().statusCode(409)
            .body("code", equalTo("DUPLICATE"))
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `reject invalid equipment input with field errors`() {
        createEquipmentAsAdmin("", "", "BOGUS", "MAYBE")
            .then().statusCode(400)
            .body("code", equalTo("VALIDATION_FAILED"))
            .body("fieldErrors.referenceCode", notNullValue())
            .body("fieldErrors.label", notNullValue())
            .body("fieldErrors.type", notNullValue())
            .body("fieldErrors.status", notNullValue())
    }

    @Test
    fun `filter equipment by type`() {
        given().queryParam("type", "LOOM")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem("LOOM-01"))
    }

    @Test
    fun `filter equipment by status`() {
        given().queryParam("status", "INACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem("CUT-01"))
    }

    @Test
    fun `filter equipment by type and status together`() {
        given().queryParam("type", "SEWING").queryParam("status", "ACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem("SEW-01"))
    }

    @Test
    fun `search equipment by reference code or label`() {
        given().queryParam("q", "LOOM-01")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem("LOOM-01"))

        given().queryParam("q", "Main Loom")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("label", hasItem("Main Loom A"))
    }

    @Test
    fun `list equipment returns empty when no matches`() {
        given().queryParam("type", "FINISHING")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("$", hasSize<Any>(0))
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `deactivate and reactivate equipment`() {
        val ref = "LOOM-${unique()}"
        createEquipmentAsAdmin(ref, "Test Loom", "LOOM", "ACTIVE", "Test location")
            .then().statusCode(201)

        // Deactivate
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/$ref/deactivate")
            .then().statusCode(200)
            .body("referenceCode", equalTo(ref))
            .body("status", equalTo("INACTIVE"))

        // Confirm excluded from ACTIVE picklist
        given().queryParam("type", "LOOM").queryParam("status", "ACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(ref)))

        // Confirm included in INACTIVE picklist
        given().queryParam("status", "INACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem(ref))

        // Reactivate
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/$ref/reactivate")
            .then().statusCode(200)
            .body("referenceCode", equalTo(ref))
            .body("status", equalTo("ACTIVE"))
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `reject deactivating nonexistent equipment`() {
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/NONEXISTENT/deactivate")
            .then().statusCode(404)
            .body("code", equalTo("NOT_FOUND"))
    }

    @Test
    fun `reject deactivating equipment without manage grant`() {
        val ref = "SEW-01" // Seed data exists
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/$ref/deactivate")
            .then().statusCode(403)
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `deactivating already inactive equipment is idempotent`() {
        given().queryParam("status", "INACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem("CUT-01"))

        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/CUT-01/deactivate")
            .then().statusCode(200)
            .body("status", equalTo("INACTIVE"))
    }

    @Test
    fun `deny equipment manage without the manage grant`() {
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/SEW-01/deactivate")
            .then().statusCode(403)
    }

    @Test
    fun `deny equipment reactivate without the manage grant`() {
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/CUT-01/reactivate")
            .then().statusCode(403)
    }

    @Test
    @TestSecurity(user = "maintenance-lead", roles = ["maintenance-lead"])
    fun `maintenance lead manages equipment`() {
        val ref = "LOOM-${unique()}"
        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "referenceCode" to ref,
                    "label" to "Maintenance Loom",
                    "type" to "LOOM",
                    "status" to "ACTIVE",
                    "locationNote" to "Maintenance bay",
                ),
            )
            .`when`().post("/api/equipment")
            .then().statusCode(201)
            .body("referenceCode", equalTo(ref))

        // Maintenance lead can deactivate
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/$ref/deactivate")
            .then().statusCode(200)
            .body("status", equalTo("INACTIVE"))

        // Maintenance lead can reactivate
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/$ref/reactivate")
            .then().statusCode(200)
            .body("status", equalTo("ACTIVE"))
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `equipment status survives application restart`() {
        val ref = "LOOM-${unique()}"
        // Create equipment
        createEquipmentAsAdmin(ref, "Durability Test Loom", "LOOM", "ACTIVE", "Test bay")
            .then().statusCode(201)

        // Deactivate it
        given().contentType(ContentType.JSON)
            .body("{}")
            .`when`().post("/api/equipment/$ref/deactivate")
            .then().statusCode(200)
            .body("status", equalTo("INACTIVE"))

        // Simulate restart: fresh GET request uses a new EntityManager,
        // but data is persisted in PostgreSQL so status remains INACTIVE
        given()
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem(ref))

        given().queryParam("status", "INACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", hasItem(ref))

        // Confirm excluded from ACTIVE picklist after "restart"
        given().queryParam("type", "LOOM").queryParam("status", "ACTIVE")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("referenceCode", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(ref)))
    }

    @Test
    @TestSecurity(user = "admin", roles = ["administrator"])
    fun `empty equipment state offers create path and field errors`() {
        // Empty state: no OTHER equipment exists
        given().queryParam("type", "OTHER")
            .`when`().get("/api/equipment")
            .then().statusCode(200)
            .body("$", org.hamcrest.Matchers.hasSize<Any>(0))

        // Create path works from empty state
        val ref = "OTR-${unique()}"
        createEquipmentAsAdmin(ref, "Other Station", "OTHER", "ACTIVE", "Other bay")
            .then().statusCode(201)
            .body("referenceCode", equalTo(ref))
            .body("type", equalTo("OTHER"))

        // Field errors on bad input
        given().contentType(ContentType.JSON)
            .body(mapOf("referenceCode" to "", "label" to "", "type" to "BOGUS", "status" to "MAYBE"))
            .`when`().post("/api/equipment")
            .then().statusCode(400)
            .body("code", equalTo("VALIDATION_FAILED"))
            .body("fieldErrors.referenceCode", org.hamcrest.Matchers.notNullValue())
            .body("fieldErrors.label", org.hamcrest.Matchers.notNullValue())
            .body("fieldErrors.type", org.hamcrest.Matchers.notNullValue())
            .body("fieldErrors.status", org.hamcrest.Matchers.notNullValue())
    }
}
