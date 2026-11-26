package br.com.agibankcase.backend.ai

import br.com.agibankcase.backend.web.ClientIp
import br.com.agibankcase.backend.web.DeviceId
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/ai")
class AiController(private val service: AiService) {

    /** "Vale a pena assistir?" em até 3 frases, com um selo (yes/maybe/skip). */
    @PostMapping("/insight")
    fun insight(@Valid @RequestBody show: ShowInfo, @DeviceId deviceId: String, request: HttpServletRequest) =
        service.insight(show, deviceId, ClientIp.of(request))

    /** 5 séries parecidas (o app pode buscar cada nome no TVmaze). */
    @PostMapping("/similar")
    fun similar(@Valid @RequestBody show: ShowInfo, @DeviceId deviceId: String, request: HttpServletRequest) =
        service.similar(show, deviceId, ClientIp.of(request))
}
