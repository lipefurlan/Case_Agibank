package br.com.agibankcase.backend.review

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.time.temporal.ChronoUnit

@Entity
@Table(name = "reviews")
class Review(
    @Column(name = "show_id", nullable = false)
    val showId: Int,

    @Column(name = "device_id", nullable = false, length = 64)
    val deviceId: String,

    @Column(nullable = false)
    var rating: Int,

    @Column(length = 1000)
    var text: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = Instant.now().truncatedTo(ChronoUnit.MICROS),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now().truncatedTo(ChronoUnit.MICROS),

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
)
