package com.loomline.equipment.adapter.web

import com.loomline.equipment.application.EquipmentApplicationService
import com.loomline.equipment.domain.Equipment
import com.loomline.equipment.domain.EquipmentInput
import com.loomline.equipment.domain.EquipmentSummary
import com.loomline.equipment.domain.EquipmentWriteResult
import io.quarkus.security.identity.SecurityIdentity
import jakarta.inject.Inject
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.GET
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.Produces
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.QueryParam
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import java.util.UUID

data class EquipmentErrorResponse(
    val code: String,
    val message: String,
    val fieldErrors: Map<String, String>? = null,
)

class CreateEquipmentRequest {
    var referenceCode: String? = null
    var label: String? = null
    var type: String? = null
    var status: String? = null
    var locationNote: String? = null

    fun toInput() = EquipmentInput(referenceCode, label, type, status, locationNote)
}

data class EquipmentResponse(
    val id: UUID,
    val referenceCode: String,
    val label: String,
    val type: String,
    val status: String,
    val locationNote: String?,
    val createdAt: java.time.Instant,
) {
    companion object {
        fun from(equipment: Equipment) = EquipmentResponse(
            id = equipment.id,
            referenceCode = equipment.referenceCode,
            label = equipment.label,
            type = equipment.type.name,
            status = equipment.status.name,
            locationNote = equipment.locationNote,
            createdAt = equipment.createdAt,
        )
    }
}

@Path("/api/equipment")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
class EquipmentResource(
    private val service: EquipmentApplicationService,
    private val policy: com.loomline.identity.adapter.web.AccessPolicy,
) {

    @Inject
    lateinit var identity: SecurityIdentity

    @GET
    @Path("")
    fun listEquipment(
        @QueryParam("type") type: String?,
        @QueryParam("status") status: String?,
        @QueryParam("q") query: String?,
    ): Response {
        policy.require("equipment")
        val summaries = service.listEquipmentRaw(type, status, query)
        return Response.ok(summaries.map { EquipmentResponse.from(it.equipment) }).build()
    }

    @POST
    @Path("")
    fun createEquipment(request: CreateEquipmentRequest): Response {
        policy.require("equipment", manage = true)
        return when (val result = service.createEquipment(request.toInput())) {
            is EquipmentWriteResult.Saved ->
                Response.status(Response.Status.CREATED)
                    .entity(EquipmentResponse.from(result.equipment))
                    .build()
            is EquipmentWriteResult.Invalid ->
                invalid("The equipment could not be saved.", result.fieldErrors)
            EquipmentWriteResult.Duplicate ->
                conflict("DUPLICATE", "An equipment with this reference code already exists.")
        }
    }

    @POST
    @Path("{referenceCode}/deactivate")
    fun deactivateEquipment(@PathParam("referenceCode") referenceCode: String): Response {
        policy.require("equipment", manage = true)
        val equipment = service.deactivateEquipment(referenceCode)
        return when (equipment) {
            null -> notFound("Equipment not found: $referenceCode")
            else -> Response.ok(EquipmentResponse.from(equipment)).build()
        }
    }

    @POST
    @Path("{referenceCode}/reactivate")
    fun reactivateEquipment(@PathParam("referenceCode") referenceCode: String): Response {
        policy.require("equipment", manage = true)
        val equipment = service.reactivateEquipment(referenceCode)
        return when (equipment) {
            null -> notFound("Equipment not found: $referenceCode")
            else -> Response.ok(EquipmentResponse.from(equipment)).build()
        }
    }

    private fun invalid(message: String, fieldErrors: Map<String, String>) =
        Response.status(Response.Status.BAD_REQUEST)
            .entity(
                EquipmentErrorResponse(
                    code = "VALIDATION_FAILED",
                    message = message,
                    fieldErrors = fieldErrors,
                ),
            )
            .build()

    private fun conflict(code: String, message: String) =
        Response.status(Response.Status.CONFLICT)
            .entity(EquipmentErrorResponse(code = code, message = message))
            .build()

    private fun notFound(message: String) =
        Response.status(Response.Status.NOT_FOUND)
            .entity(EquipmentErrorResponse(code = "NOT_FOUND", message = message))
            .build()
}
