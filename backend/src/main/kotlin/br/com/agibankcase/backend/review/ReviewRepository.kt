package br.com.agibankcase.backend.review

import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface ReviewStats {
    val average: Double?
    val count: Long
}

/** Spring Data JPA: as queries simples saem do nome do método. */
interface ReviewRepository : JpaRepository<Review, Long> {

    fun findByShowIdAndDeviceId(showId: Int, deviceId: String): Review?

    fun findByShowIdOrderByCreatedAtDescIdDesc(showId: Int, pageable: Pageable): List<Review>

    @Query("select avg(r.rating) as average, count(r) as count from Review r where r.showId = :showId")
    fun statsFor(showId: Int): ReviewStats
}
