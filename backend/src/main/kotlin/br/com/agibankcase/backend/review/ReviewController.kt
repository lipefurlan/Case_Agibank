package br.com.agibankcase.backend.review

import br.com.agibankcase.backend.web.DeviceId
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/** Reviews anônimas: 1 por aparelho e série. `showId` é o id da série no TVmaze. */
@RestController
@Validated
@RequestMapping("/shows/{showId}/reviews")
class ReviewController(private val service: ReviewService) {

    @GetMapping
    fun list(
        @PathVariable @Min(1) showId: Int,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) limit: Int,
        @DeviceId deviceId: String,
    ): ReviewsSummary = service.summary(showId, deviceId, limit)

    @PostMapping
    fun upsert(
        @PathVariable @Min(1) showId: Int,
        @Valid @RequestBody body: ReviewRequest,
        @DeviceId deviceId: String,
    ): ReviewsSummary = service.upsert(showId, deviceId, body)

    @DeleteMapping("/me")
    fun deleteMine(
        @PathVariable @Min(1) showId: Int,
        @DeviceId deviceId: String,
    ): ResponseEntity<Unit> {
        service.deleteMine(showId, deviceId)
        return ResponseEntity.noContent().build()
    }
}
