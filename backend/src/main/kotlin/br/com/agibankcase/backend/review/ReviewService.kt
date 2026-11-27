package br.com.agibankcase.backend.review

import br.com.agibankcase.backend.config.AppProperties
import br.com.agibankcase.backend.ratelimit.SlidingWindowLimiter
import br.com.agibankcase.backend.web.ApiException
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.RoundingMode
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class ReviewService(
    private val repository: ReviewRepository,
    props: AppProperties,
) {
    val writeLimiter = SlidingWindowLimiter(props.limits.reviewWritesPerMinute)

    @Transactional(readOnly = true)
    fun summary(showId: Int, deviceId: String, limit: Int = 50): ReviewsSummary {
        val stats = repository.statsFor(showId)
        val latest = repository.findByShowIdOrderByCreatedAtDescIdDesc(showId, PageRequest.of(0, limit))
        val items = latest.map { it.toItem(deviceId) }.toMutableList()

        // A review do próprio aparelho sempre aparece, mesmo fora do limite
        if (items.none { it.mine }) {
            repository.findByShowIdAndDeviceId(showId, deviceId)?.let { items.add(0, it.toItem(deviceId)) }
        }

        return ReviewsSummary(
            average = stats.average?.toBigDecimal()?.setScale(2, RoundingMode.HALF_UP)?.toDouble(),
            count = stats.count,
            reviews = items,
        )
    }

    /** Cria ou atualiza a review deste aparelho para a série (upsert). */
    @Transactional
    fun upsert(showId: Int, deviceId: String, request: ReviewRequest): ReviewsSummary {
        if (!writeLimiter.allow(deviceId)) {
            throw ApiException(HttpStatus.TOO_MANY_REQUESTS, "Muitas reviews em pouco tempo, tente de novo em instantes")
        }
        val text = request.text?.trim()?.ifEmpty { null }
        val rating = requireNotNull(request.rating)

        val existing = repository.findByShowIdAndDeviceId(showId, deviceId)
        if (existing == null) {
            repository.save(Review(showId = showId, deviceId = deviceId, rating = rating, text = text))
        } else {
            existing.rating = rating
            existing.text = text
            existing.updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS)
        }
        repository.flush()
        return summary(showId, deviceId)
    }

    @Transactional
    fun deleteMine(showId: Int, deviceId: String) {
        repository.findByShowIdAndDeviceId(showId, deviceId)?.let(repository::delete)
    }

    private fun Review.toItem(me: String) = ReviewItem(rating, text, createdAt, mine = deviceId == me)
}
