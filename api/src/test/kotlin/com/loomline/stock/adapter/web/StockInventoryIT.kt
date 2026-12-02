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

    private fun createMaterial(code: String, unit: String = "kg") {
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
    }

    private fun movement(
        materialCode: String,
        type: String,
        quantity: BigDecimal,
        key: String = UUID.randomUUID().toString(),
        location: String = "MAIN",
    ) = given().contentType(ContentType.JSON)
        .header("Idempotency-Key", key)
        .body(
            mapOf(
                "materialCode" to materialCode,
                "locationCode" to location,
                "type" to type,
                "quantity" to quantity,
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
    fun `receipts and issues update the derived level`() {
        val code = "MAT-THREAD-${unique()}"
        createMaterial(code)

        val receipt = movement(code, "RECEIPT", BigDecimal("100.125"))
            .then().statusCode(201)
            .body("type", equalTo("RECEIPT"))
            .extract().path<String>("id")

        given().queryParam("materialCode", code)
            .`when`().get("/api/stock/levels")
            .then().statusCode(200)
            .body("$", hasSize<Any>(2))
            .body("find { it.locationCode == 'MAIN' }.quantity", equalTo(100.125f))
            .body("find { it.locationCode == 'SECONDARY' }.quantity", equalTo(0))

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
            .body("items", hasSize<Any>(2))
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
    fun `issue cannot make a location balance negative`() {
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
    fun `concurrent issues serialize the balance check`() {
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
    fun `supervisor can read stock but cannot create materials or movements`() {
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
        assertTrue(document.contains("\"/api/stock/movements\""))
        assertTrue(document.contains("\"/api/stock/levels\""))
        assertTrue(document.contains("Idempotency-Key"))
        assertTrue(document.contains("nextCursor"))
    }
}
