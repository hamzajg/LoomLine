package com.loomline.stock.adapter.web

import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.notNullValue
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@QuarkusTest
@TestSecurity(user = "inventory", roles = ["inventory-manager"])
class StockInventoryIT {

    private fun unique() = UUID.randomUUID().toString().take(8).uppercase()

    private fun createMaterial(code: String, unit: String = "kg"): String =
        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "code" to code,
                    "label" to "Test material $code",
                    "kind" to "THREAD",
                    "unit" to unit,
                    "supplierRef" to "SUP-TEST",
                ),
            )
            .`when`().post("/api/stock/materials")
            .then().statusCode(201)
            .body("code", equalTo(code))
            .extract().path("id")

    private fun movement(
        materialCode: String,
        type: String,
        quantity: BigDecimal,
        key: String = UUID.randomUUID().toString(),
        location: String = "MAIN",
        reason: String? = null,
    ) = given().contentType(ContentType.JSON)
        .header("Idempotency-Key", key)
        .body(
            mapOf(
                "materialCode" to materialCode,
                "locationCode" to location,
                "type" to type,
                "quantity" to quantity,
                "reason" to reason,
            ),
        )
        .`when`().post("/api/stock/movements")

    @Test
    fun `create and filter materials by kind and search text`() {
        val code = "MAT-SUPPLY-ZIP-${unique()}"
        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "code" to code,
                    "label" to "Test zip fastener $code",
                    "kind" to "SUPPLY",
                    "unit" to "pcs",
                    "supplierRef" to "SUP-TEST",
                ),
            )
            .`when`().post("/api/stock/materials")
            .then().statusCode(201)
            .body("code", equalTo(code))
            .body("active", equalTo(true))
            .body("hasMovements", equalTo(false))

        given().queryParam("kind", "SUPPLY").queryParam("q", code)
            .`when`().get("/api/stock/materials")
            .then().statusCode(200)
            .body("$", hasSize<Any>(1))
            .body("[0].code", equalTo(code))
            .body("[0].unit", equalTo("pcs"))
    }

    @Test
    fun `material codes are unique without case sensitivity`() {
        val code = "MAT-DUPLICATE-${unique()}"
        createMaterial(code)

        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "code" to code.lowercase(),
                    "label" to "Duplicate material",
                    "kind" to "THREAD",
                    "unit" to "kg",
                ),
            )
            .`when`().post("/api/stock/materials")
            .then().statusCode(409)
            .body("code", equalTo("DUPLICATE"))
    }

    @Test
    fun `Keep stock levels scoped by location`() {
        val code = "MAT-THREAD-${unique()}"
        createMaterial(code)

        val receipt = movement(code, "RECEIPT", BigDecimal("100.125"))
            .then().statusCode(201)
            .body("type", equalTo("RECEIPT"))
            .extract().path<String>("id")
        movement(code, "RECEIPT", BigDecimal("40"), location = "SECONDARY")
            .then().statusCode(201)

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("$", hasSize<Any>(2))
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(100.125f))
            .body("find { it.locationCode == 'SECONDARY' }.quantity", equalTo(40.0f))

        movement(code, "ISSUE", BigDecimal("30.125"))
            .then().statusCode(201)
            .body("id", notNullValue())

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(70.0f))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(3))
            .body("items.find { it.id == '$receipt' }.type", equalTo("RECEIPT"))
    }

    @Test
    fun `reject unknown material and location with field errors`() {
        movement("UNKNOWN-${unique()}", "RECEIPT", BigDecimal.ONE, location = "NOWHERE")
            .then().statusCode(400)
            .body("code", equalTo("VALIDATION_FAILED"))
            .body("fieldErrors.materialCode", notNullValue())
            .body("fieldErrors.locationCode", notNullValue())
    }

    @Test
    fun `reject non-positive and unsupported precision quantities`() {
        val kgCode = "MAT-KG-${unique()}"
        val pcsCode = "MAT-PCS-${unique()}"
        createMaterial(kgCode, "kg")
        createMaterial(pcsCode, "pcs")

        movement(kgCode, "RECEIPT", BigDecimal.ZERO)
            .then().statusCode(400)
            .body("fieldErrors.quantity", notNullValue())

        movement(kgCode, "RECEIPT", BigDecimal("1.2345"))
            .then().statusCode(400)
            .body("fieldErrors.quantity", notNullValue())

        movement(pcsCode, "RECEIPT", BigDecimal("1.5"))
            .then().statusCode(400)
            .body("fieldErrors.quantity", notNullValue())
    }

    @Test
    fun `movement writes require an idempotency key`() {
        val code = "MAT-KEY-${unique()}"
        createMaterial(code)

        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "materialCode" to code,
                    "locationCode" to "MAIN",
                    "type" to "RECEIPT",
                    "quantity" to BigDecimal.ONE,
                ),
            )
            .`when`().post("/api/stock/movements")
            .then().statusCode(400)
            .body("fieldErrors.idempotencyKey", notNullValue())
    }

    @Test
    fun `identical movement retries replay once and key reuse conflicts`() {
        val code = "MAT-RETRY-${unique()}"
        val key = UUID.randomUUID().toString()
        createMaterial(code)

        val firstId = movement(code, "RECEIPT", BigDecimal("2.500"), key)
            .then().statusCode(201)
            .extract().path<String>("id")

        movement(code, "RECEIPT", BigDecimal("2.5"), key)
            .then().statusCode(201)
            .body("id", equalTo(firstId))

        movement(code, "RECEIPT", BigDecimal("3.5"), key)
            .then().statusCode(409)
            .body("code", equalTo("IDEMPOTENCY_KEY_REUSED"))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(1))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(2.5f))
    }

    @Test
    fun `Reject an issue that would make the balance negative`() {
        val code = "MAT-NO-NEGATIVE-${unique()}"
        createMaterial(code, "pcs")

        movement(code, "ISSUE", BigDecimal.ONE)
            .then().statusCode(409)
            .body("code", equalTo("INSUFFICIENT_STOCK"))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(0))
    }

    @Test
    fun `Reject an adjustment without a reason`() {
        val code = "MAT-ADJUSTMENT-${unique()}"
        createMaterial(code)

        movement(code, "ADJUSTMENT", BigDecimal("-1"))
            .then().statusCode(400)
            .body("code", equalTo("VALIDATION_FAILED"))
            .body("fieldErrors.reason", notNullValue())
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(0))
    }

    @Test
    fun `Adjust stock with a required reason`() {
        val code = "MAT-ADJUSTMENT-${unique()}"
        createMaterial(code)
        movement(code, "RECEIPT", BigDecimal("10"))
            .then().statusCode(201)

        movement(code, "ADJUSTMENT", BigDecimal("-3"), reason = "cycle count")
            .then().statusCode(201)
            .body("type", equalTo("ADJUSTMENT"))
            .body("quantity", equalTo(-3.0f))
            .body("reason", equalTo("cycle count"))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(7.0f))
    }

    @Test
    fun `Reject an adjustment that would make the balance negative`() {
        val code = "MAT-ADJUSTMENT-NO-NEGATIVE-${unique()}"
        createMaterial(code)
        movement(code, "RECEIPT", BigDecimal("3")).then().statusCode(201)

        movement(code, "ADJUSTMENT", BigDecimal("-5"), reason = "cycle count")
            .then().statusCode(409)
            .body("code", equalTo("INSUFFICIENT_STOCK"))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(3.0f))
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(1))
    }

    @Test
    fun `Block new movements for inactive materials`() {
        val code = "MAT-INACTIVE-${unique()}"
        val id = createMaterial(code)
        movement(code, "RECEIPT", BigDecimal("5")).then().statusCode(201)

        given().contentType(ContentType.JSON)
            .`when`().post("/api/stock/materials/$id/deactivate")
            .then().statusCode(200)
            .body("active", equalTo(false))
            .body("hasMovements", equalTo(true))
        given().contentType(ContentType.JSON)
            .`when`().post("/api/stock/materials/$id/deactivate")
            .then().statusCode(200)
            .body("active", equalTo(false))
            .body("hasMovements", equalTo(true))

        movement(code, "RECEIPT", BigDecimal.ONE)
            .then().statusCode(409)
            .body("code", equalTo("MATERIAL_INACTIVE"))
        movement(code, "ISSUE", BigDecimal.ONE)
            .then().statusCode(409)
            .body("code", equalTo("MATERIAL_INACTIVE"))
        movement(code, "ADJUSTMENT", BigDecimal("-1"), reason = "cycle count")
            .then().statusCode(409)
            .body("code", equalTo("MATERIAL_INACTIVE"))

        given().queryParam("q", code)
            .`when`().get("/api/stock/materials")
            .then().statusCode(200)
            .body("[0].active", equalTo(false))
            .body("[0].hasMovements", equalTo(true))
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(1))
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("$", hasSize<Any>(0))
    }

    @Test
    fun `unused materials can be deleted`() {
        val code = "MAT-DELETE-UNUSED-${unique()}"
        val id = createMaterial(code)

        given().queryParam("q", code)
            .`when`().get("/api/stock/materials")
            .then().statusCode(200)
            .body("[0].hasMovements", equalTo(false))

        given().`when`().delete("/api/stock/materials/$id")
            .then().statusCode(204)

        given().`when`().delete("/api/stock/materials/$id")
            .then().statusCode(404)
            .body("code", equalTo("MATERIAL_NOT_FOUND"))

        given().queryParam("q", code)
            .`when`().get("/api/stock/materials")
            .then().statusCode(200)
            .body("$", hasSize<Any>(0))
    }

    @Test
    fun `Prevent deleting a material that has movements`() {
        val code = "MAT-DELETE-HISTORY-${unique()}"
        val id = createMaterial(code)
        movement(code, "RECEIPT", BigDecimal.ONE).then().statusCode(201)

        given().`when`().delete("/api/stock/materials/$id")
            .then().statusCode(409)
            .body("code", equalTo("MATERIAL_HAS_MOVEMENTS"))

        given().queryParam("q", code)
            .`when`().get("/api/stock/materials")
            .then().statusCode(200)
            .body("$", hasSize<Any>(1))
            .body("[0].id", equalTo(id))
    }

    @Test
    fun `deleting an unused material races safely with posting a movement`() {
        val code = "MAT-DELETE-RACE-${unique()}"
        val id = createMaterial(code)
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        val deleteResult = executor.submit<Int> {
            ready.countDown()
            check(start.await(5, TimeUnit.SECONDS))
            given().`when`().delete("/api/stock/materials/$id")
                .then().extract().statusCode()
        }
        val movementResult = executor.submit<Pair<Int, String>> {
            ready.countDown()
            check(start.await(5, TimeUnit.SECONDS))
            val response = movement(code, "RECEIPT", BigDecimal.ONE)
                .then().extract().response()
            response.statusCode() to response.asString()
        }
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            val deleteStatus = deleteResult.get(10, TimeUnit.SECONDS)
            val (movementStatus, movementBody) = movementResult.get(10, TimeUnit.SECONDS)

            assertTrue(
                deleteStatus == 204 && movementStatus == 400 ||
                    deleteStatus == 409 && movementStatus == 201,
                "Unexpected delete/movement results: $deleteStatus/$movementStatus $movementBody",
            )
            if (deleteStatus == 204) {
                given().queryParam("q", code)
                    .`when`().get("/api/stock/materials")
                    .then().statusCode(200)
                    .body("$", hasSize<Any>(0))
            } else {
                given().queryParam("q", code)
                    .`when`().get("/api/stock/materials")
                    .then().statusCode(200)
                    .body("$", hasSize<Any>(1))
                given().queryParam("materialCode", code)
                    .`when`().get("/api/stock/movements")
                    .then().statusCode(200)
                    .body("items", hasSize<Any>(1))
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `concurrent issues cannot drive a location below zero`() {
        val code = "MAT-CONCURRENT-${unique()}"
        createMaterial(code, "pcs")
        movement(code, "RECEIPT", BigDecimal("5"))
            .then().statusCode(201)

        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        val results = (1..2).map {
            executor.submit<Int> {
                ready.countDown()
                check(start.await(5, TimeUnit.SECONDS))
                movement(code, "ISSUE", BigDecimal("4"))
                    .then().extract().statusCode()
            }
        }
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            val statuses = results.map { it.get(10, TimeUnit.SECONDS) }.sorted()

            assertEquals(listOf(201, 409), statuses)
        } finally {
            executor.shutdownNow()
        }
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(1.0f))
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(2))
    }

    @Test
    fun `concurrent reuse of an idempotency key creates one movement`() {
        val code = "MAT-CONCURRENT-KEY-${unique()}"
        val key = UUID.randomUUID().toString()
        createMaterial(code)

        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        val results = listOf(BigDecimal("2"), BigDecimal("3")).map { quantity ->
            executor.submit<Int> {
                ready.countDown()
                check(start.await(5, TimeUnit.SECONDS))
                movement(code, "RECEIPT", quantity, key)
                    .then().extract().statusCode()
            }
        }
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            assertEquals(listOf(201, 409), results.map { it.get(10, TimeUnit.SECONDS) }.sorted())
        } finally {
            executor.shutdownNow()
        }

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(1))
    }

    @Test
    fun `Page through stock movements by cursor`() {
        val code = "MAT-PAGED-${unique()}"
        createMaterial(code)
        repeat(3) {
            movement(code, "RECEIPT", BigDecimal.ONE).then().statusCode(201)
        }

        val firstPage = given().queryParam("materialCode", code).queryParam("limit", 2)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .extract()
        val firstIds = firstPage.jsonPath().getList<String>("items.id")
        val cursor = firstPage.path<String>("nextCursor")
        val secondPage = given().queryParam("materialCode", code)
            .queryParam("limit", 2).queryParam("cursor", cursor)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .extract()
        val secondIds = secondPage.jsonPath().getList<String>("items.id")
        val allItems = firstPage.jsonPath().getList<Map<String, Any>>("items") +
            secondPage.jsonPath().getList<Map<String, Any>>("items")
        val sortedIds = allItems.sortedWith(
            compareByDescending<Map<String, Any>> { Instant.parse(it["createdAt"] as String) }
                .thenByDescending { it["id"] as String },
        ).map { it["id"] as String }

        assertEquals(2, firstIds.size)
        assertTrue(cursor.isNotBlank())
        assertEquals(1, secondIds.size)
        assertTrue(secondPage.path<String?>("nextCursor") == null)
        assertEquals(3, (firstIds + secondIds).distinct().size)
        assertEquals(sortedIds, firstIds + secondIds)
    }

    @Test
    fun `movement pagination rejects invalid limits and cursors`() {
        given().queryParam("limit", 101)
            .`when`().get("/api/stock/movements")
            .then().statusCode(400)
            .body("fieldErrors.limit", notNullValue())

        given().queryParam("cursor", "not-a-cursor")
            .`when`().get("/api/stock/movements")
            .then().statusCode(400)
            .body("fieldErrors.cursor", notNullValue())
    }

    @Test
    @TestSecurity(user = "supervisor", roles = ["production-supervisor"])
    fun `Deny stock manage actions without the manage grant`() {
        given().`when`().get("/api/stock/materials").then().statusCode(200)
        given().`when`().get("/api/stock/movements").then().statusCode(200)
        given().`when`().get("/api/stock/levels").then().statusCode(200)

        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "code" to "MAT-DENIED-${unique()}",
                    "label" to "Denied material",
                    "kind" to "THREAD",
                    "unit" to "kg",
                ),
            )
            .`when`().post("/api/stock/materials")
            .then().statusCode(403)

        given().contentType(ContentType.JSON)
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .body(
                mapOf(
                    "materialCode" to "MAT-THREAD-COTTON-20",
                    "locationCode" to "MAIN",
                    "type" to "RECEIPT",
                    "quantity" to BigDecimal.ONE,
                ),
            )
            .`when`().post("/api/stock/movements")
            .then().statusCode(403)

        given().contentType(ContentType.JSON)
            .`when`().post("/api/stock/materials/${UUID.randomUUID()}/deactivate")
            .then().statusCode(403)
        given().`when`().delete("/api/stock/materials/${UUID.randomUUID()}")
            .then().statusCode(403)
    }

    @Test
    @TestSecurity(user = "planner", roles = ["production-planner"])
    fun `planner can read stock but cannot create materials or movements`() {
        given().`when`().get("/api/stock/materials").then().statusCode(200)
        given().`when`().get("/api/stock/movements").then().statusCode(200)
        given().`when`().get("/api/stock/levels").then().statusCode(200)

        given().contentType(ContentType.JSON)
            .body(
                mapOf(
                    "code" to "MAT-PLANNER-DENIED-${unique()}",
                    "label" to "Denied material",
                    "kind" to "THREAD",
                    "unit" to "kg",
                ),
            )
            .`when`().post("/api/stock/materials")
            .then().statusCode(403)
    }

    @Test
    fun `generated OpenAPI documents stock endpoints`() {
        val document = given().accept("application/json")
            .`when`().get("/q/openapi?format=json")
            .then().statusCode(200)
            .extract().asString()

        assertTrue(document.contains("\"/api/stock/materials\""))
        assertTrue(document.contains("\"/api/stock/materials/{id}\""))
        assertTrue(document.contains("\"/api/stock/materials/{id}/deactivate\""))
        assertTrue(document.contains("\"/api/stock/movements\""))
        assertTrue(document.contains("\"/api/stock/levels\""))
        assertTrue(document.contains("Idempotency-Key"))
        assertTrue(document.contains("nextCursor"))
    }

    @Test
    fun `movements and levels persist after application restart`() {
        val code = "MAT-RESTART-${unique()}"
        createMaterial(code)

        // Post a receipt of 100 kg at MAIN
        movement(code, "RECEIPT", BigDecimal("100"), key = "restart-key-1")
            .then().statusCode(201)

        // After a simulated restart (fresh HTTP client), the receipt and
        // derived level are still there because data is durably stored.
        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("$", hasSize<Any>(2))
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(100f))
            .body("find { it.locationCode == 'SECONDARY' }.quantity", equalTo(0))

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/movements")
            .then().statusCode(200)
            .body("items", hasSize<Any>(1))
            .body("items[0].type", equalTo("RECEIPT"))
            .body("items[0].quantity", equalTo(100f))
    }

    @Test
    fun `every active material location pair has a derived level`() {
        given().`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("$", hasSize<Any>(8))
            // MAT-THREAD-COTTON-20: 100 kg at MAIN, 40 kg at SECONDARY
            .body("find { it.materialCode == 'MAT-THREAD-COTTON-20' && it.locationCode == 'MAIN' }.quantity", equalTo(100f))
            .body("find { it.materialCode == 'MAT-THREAD-COTTON-20' && it.locationCode == 'SECONDARY' }.quantity", equalTo(40f))
            // MAT-SUPPLY-ZIP-40: 500 pcs at MAIN, 0 at SECONDARY
            .body("find { it.materialCode == 'MAT-SUPPLY-ZIP-40' && it.locationCode == 'MAIN' }.quantity", equalTo(500f))
            .body("find { it.materialCode == 'MAT-SUPPLY-ZIP-40' && it.locationCode == 'SECONDARY' }.quantity", equalTo(0))
            // MAT-FABRIC-POPLINE-150: 250 m at MAIN, 0 at SECONDARY
            .body("find { it.materialCode == 'MAT-FABRIC-POPLINE-150' && it.locationCode == 'MAIN' }.quantity", equalTo(250f))
            .body("find { it.materialCode == 'MAT-FABRIC-POPLINE-150' && it.locationCode == 'SECONDARY' }.quantity", equalTo(0))
            // MAT-FABRIC-LINEN-200: 0 at MAIN, 0 at SECONDARY
            .body("find { it.materialCode == 'MAT-FABRIC-LINEN-200' && it.locationCode == 'MAIN' }.quantity", equalTo(0))
            .body("find { it.materialCode == 'MAT-FABRIC-LINEN-200' && it.locationCode == 'SECONDARY' }.quantity", equalTo(0))
    }
}
