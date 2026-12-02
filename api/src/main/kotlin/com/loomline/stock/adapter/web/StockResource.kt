package com.loomline.stock.adapter.web

import com.loomline.identity.adapter.web.AccessPolicy
import com.loomline.stock.application.StockApplicationService
import com.loomline.stock.domain.Material
import com.loomline.stock.domain.MaterialDeactivateResult
import com.loomline.stock.domain.MaterialDeleteResult
import com.loomline.stock.domain.MaterialInput
import com.loomline.stock.domain.MaterialListResult
import com.loomline.stock.domain.MaterialSummary
import com.loomline.stock.domain.MaterialWriteResult
import com.loomline.stock.domain.MovementInput
import com.loomline.stock.domain.MovementPagePosition
import com.loomline.stock.domain.MovementWriteResult
import com.loomline.stock.domain.StockLevel
import com.loomline.stock.domain.StockMovement
import io.quarkus.security.identity.SecurityIdentity
import org.eclipse.microprofile.openapi.annotations.media.Content
import org.eclipse.microprofile.openapi.annotations.media.Schema
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse
import jakarta.inject.Inject
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.GET
import jakarta.ws.rs.HeaderParam
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.time.DateTimeException
import java.time.Instant
import java.util.Base64
import java.util.UUID

data class StockErrorResponse(
    val code: String,
    val message: String,
    val fieldErrors: Map<String, String>? = null,
)

class CreateMaterialRequest {
    var code: String? = null
    var label: String? = null
    var kind: String? = null
    var unit: String? = null
    var supplierRef: String? = null

    fun toInput() = MaterialInput(code, label, kind, unit, supplierRef)
}

class PostMovementRequest {
    var materialCode: String? = null
    var locationCode: String? = null
    var type: String? = null
    var quantity: BigDecimal? = null
    var reason: String? = null

    fun toInput() = MovementInput(materialCode, locationCode, type, quantity, reason)
}

data class MaterialResponse(
    val id: UUID,
    val code: String,
    val label: String,
    val kind: String,
    val unit: String,
    val supplierRef: String?,
    val active: Boolean,
    @field:Schema(description = "True when movement history prevents hard deletion.")
    val hasMovements: Boolean,
) {
    companion object {
        fun from(material: Material, hasMovements: Boolean = false) = MaterialResponse(
            id = material.id,
            code = material.code,
            label = material.label,
            kind = material.kind.name,
            unit = material.unit,
            supplierRef = material.supplierRef,
            active = material.active,
            hasMovements = hasMovements,
        )

        fun from(summary: MaterialSummary) =
            from(summary.material, summary.hasMovements)
    }
}

data class StockMovementResponse(
    val id: UUID,
    val materialId: UUID,
    val materialCode: String,
    val locationCode: String,
    val type: String,
    val quantity: BigDecimal,
    val reason: String?,
    val actorId: String,
    val createdAt: Instant,
) {
    companion object {
        fun from(movement: StockMovement) = StockMovementResponse(
            id = movement.id,
            materialId = movement.materialId,
            materialCode = movement.materialCode,
            locationCode = movement.locationCode,
            type = movement.type.name,
            quantity = movement.quantity,
            reason = movement.reason,
            actorId = movement.actorId,
            createdAt = movement.createdAt,
        )
    }
}

data class StockMovementPageResponse(
    val items: List<StockMovementResponse>,
    val nextCursor: String?,
)

data class StockLevelResponse(
    val materialId: UUID,
    val materialCode: String,
    val materialLabel: String,
    val locationCode: String,
    val unit: String,
    val quantity: BigDecimal,
) {
    companion object {
        fun from(level: StockLevel) = StockLevelResponse(
            materialId = level.materialId,
            materialCode = level.materialCode,
            materialLabel = level.materialLabel,
            locationCode = level.locationCode,
            unit = level.unit,
            quantity = level.quantity,
        )
    }
}

@Path("/api/stock")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
class StockResource(
    private val service: StockApplicationService,
    private val policy: AccessPolicy,
) {

    @Inject
    lateinit var identity: SecurityIdentity

    @GET
    @Path("/materials")
    fun materials(
        @QueryParam("kind") kind: String?,
        @QueryParam("q") query: String?,
    ): Response {
        policy.require("stock")
        return when (val result = service.listMaterials(kind, query)) {
            is MaterialListResult.Found ->
                Response.ok(result.materials.map { MaterialResponse.from(it) }).build()
            is MaterialListResult.Invalid ->
                invalid("The material filter is invalid.", result.fieldErrors)
        }
    }

    @POST
    @Path("/materials")
    fun createMaterial(request: CreateMaterialRequest): Response {
        policy.require("stock", manage = true)
        return when (val result = service.createMaterial(request.toInput())) {
            is MaterialWriteResult.Saved ->
                Response.status(Response.Status.CREATED)
                    .entity(MaterialResponse.from(result.material))
                    .build()
            is MaterialWriteResult.Invalid ->
                invalid("The material could not be saved.", result.fieldErrors)
            MaterialWriteResult.Duplicate ->
                conflict("DUPLICATE", "A material with this code already exists.")
        }
    }

    @POST
    @Path("/materials/{id}/deactivate")
    @APIResponse(
        responseCode = "200",
        description = "The material is inactive and remains readable with its movement history.",
        content = [Content(schema = Schema(implementation = MaterialResponse::class))],
    )
    @APIResponse(
        responseCode = "404",
        description = "The material does not exist.",
        content = [Content(schema = Schema(implementation = StockErrorResponse::class))],
    )
    fun deactivateMaterial(@PathParam("id") id: UUID): Response {
        policy.require("stock", manage = true)
        return when (val result = service.deactivateMaterial(id)) {
            is MaterialDeactivateResult.Deactivated ->
                Response.ok(MaterialResponse.from(result.summary)).build()
            MaterialDeactivateResult.NotFound ->
                notFound("MATERIAL_NOT_FOUND", "The material does not exist.")
        }
    }

    @DELETE
    @Path("/materials/{id}")
    @APIResponse(responseCode = "204", description = "The unused material was deleted.")
    @APIResponse(
        responseCode = "404",
        description = "The material does not exist.",
        content = [Content(schema = Schema(implementation = StockErrorResponse::class))],
    )
    @APIResponse(
        responseCode = "409",
        description = "The material has movement history and cannot be deleted.",
        content = [Content(schema = Schema(implementation = StockErrorResponse::class))],
    )
    fun deleteMaterial(@PathParam("id") id: UUID): Response {
        policy.require("stock", manage = true)
        return when (service.deleteMaterial(id)) {
            MaterialDeleteResult.Deleted -> Response.noContent().build()
            MaterialDeleteResult.NotFound ->
                notFound("MATERIAL_NOT_FOUND", "The material does not exist.")
            MaterialDeleteResult.HasMovements ->
                conflict("MATERIAL_HAS_MOVEMENTS", "Materials with movement history cannot be deleted.")
        }
    }

    @GET
    @Path("/movements")
    @APIResponse(
        responseCode = "200",
        description = "A page of stock movements in descending creation order.",
        content = [Content(schema = Schema(implementation = StockMovementPageResponse::class))],
    )
    @APIResponse(
        responseCode = "400",
        description = "The page size or cursor is invalid.",
        content = [Content(schema = Schema(implementation = StockErrorResponse::class))],
    )
    fun movements(
        @QueryParam("materialCode") materialCode: String?,
        @QueryParam("limit") limitValue: String?,
        @QueryParam("cursor") cursor: String?,
    ): Response {
        policy.require("stock")
        val limit = limitValue?.toIntOrNull()
            ?: if (limitValue == null) DEFAULT_MOVEMENT_PAGE_SIZE else null
        if (limit == null || limit !in 1..MAX_MOVEMENT_PAGE_SIZE) {
            return invalid(
                "The movement page size is invalid.",
                mapOf("limit" to "Limit must be between 1 and $MAX_MOVEMENT_PAGE_SIZE."),
            )
        }
        val before = try {
            decodeMovementCursor(cursor)
        } catch (_: IllegalArgumentException) {
            return invalid("The movement cursor is invalid.", mapOf("cursor" to "Cursor is invalid."))
        } catch (_: DateTimeException) {
            return invalid("The movement cursor is invalid.", mapOf("cursor" to "Cursor is invalid."))
        }

        val results = service.listMovements(materialCode, before, limit + 1)
        val hasMore = results.size > limit
        val items = results.take(limit)
        val nextCursor = if (hasMore) encodeMovementCursor(items.last()) else null
        return Response.ok(
            StockMovementPageResponse(
                items = items.map(StockMovementResponse::from),
                nextCursor = nextCursor,
            ),
        ).build()
    }

    @POST
    @Path("/movements")
    fun postMovement(
        @HeaderParam("Idempotency-Key") idempotencyKey: String?,
        request: PostMovementRequest,
    ): Response {
        policy.require("stock", manage = true)
        return when (
            val result = service.postMovement(
                identity.principal.name,
                idempotencyKey,
                request.toInput(),
            )
        ) {
            is MovementWriteResult.Saved ->
                Response.status(Response.Status.CREATED)
                    .entity(StockMovementResponse.from(result.movement))
                    .build()
            is MovementWriteResult.Invalid ->
                invalid("The movement could not be posted.", result.fieldErrors)
            MovementWriteResult.IdempotencyKeyReused ->
                conflict(
                    "IDEMPOTENCY_KEY_REUSED",
                    "The Idempotency-Key was already used with a different movement.",
                )
            MovementWriteResult.InactiveMaterial ->
                conflict("MATERIAL_INACTIVE", "Inactive materials cannot receive new movements.")
            MovementWriteResult.InsufficientStock ->
                conflict("INSUFFICIENT_STOCK", "The movement would make the stock level negative.")
        }
    }

    @GET
    @Path("/levels")
    fun levels(@QueryParam("materialCode") materialCode: String?): List<StockLevelResponse> {
        policy.require("stock")
        return service.listLevels(materialCode).map(StockLevelResponse::from)
    }

    private fun invalid(message: String, fieldErrors: Map<String, String>) =
        Response.status(Response.Status.BAD_REQUEST)
            .entity(
                StockErrorResponse(
                    code = "VALIDATION_FAILED",
                    message = message,
                    fieldErrors = fieldErrors,
                ),
            )
            .build()

    private fun conflict(code: String, message: String) =
        Response.status(Response.Status.CONFLICT)
            .entity(StockErrorResponse(code = code, message = message))
            .build()

    private fun notFound(code: String, message: String) =
        Response.status(Response.Status.NOT_FOUND)
            .entity(StockErrorResponse(code = code, message = message))
            .build()

    private fun encodeMovementCursor(movement: StockMovement): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(
            "v1\n${movement.createdAt}\n${movement.id}".toByteArray(StandardCharsets.UTF_8),
        )

    private fun decodeMovementCursor(cursor: String?): MovementPagePosition? {
        if (cursor == null) return null
        require(cursor.length <= MAX_MOVEMENT_CURSOR_LENGTH)
        val decoded = String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8)
        val parts = decoded.split('\n')
        require(parts.size == 3 && parts[0] == "v1")
        val createdAt = Instant.parse(parts[1])
        val id = UUID.fromString(parts[2])
        require(id.toString() == parts[2])
        return MovementPagePosition(createdAt, id)
    }

    private companion object {
        const val DEFAULT_MOVEMENT_PAGE_SIZE = 50
        const val MAX_MOVEMENT_PAGE_SIZE = 100
        const val MAX_MOVEMENT_CURSOR_LENGTH = 256
    }
}
