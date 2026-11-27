package com.felipe.tvshows.data.remote

import com.felipe.tvshows.data.remote.dto.ScheduleItemDto
import com.felipe.tvshows.data.remote.dto.SearchResultDto
import com.felipe.tvshows.data.remote.dto.ShowDto
import com.felipe.tvshows.data.remote.dto.ShowWithEmbedsDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit: você declara a interface e ele gera a implementação HTTP em tempo de execução.
 * É a mesma ideia do Feign Client no Spring Cloud.
 */
interface TvMazeApi {

    @GET("search/shows")
    suspend fun searchShows(@Query("q") query: String): List<SearchResultDto>

    /**
     * Episódios de um dia (formato 2026-11-27) na TV de um país; cada item traz a série em `show`.
     * O TVmaze não tem um endpoint de "em alta"; a agenda da semana + o `weight` fazem esse papel.
     */
    @GET("schedule")
    suspend fun getSchedule(@Query("country") country: String, @Query("date") date: String): List<ScheduleItemDto>

    /** Episódios de um dia nos streamings (Netflix, Apple TV+...). Aqui a série vem em `_embedded.show`. */
    @GET("schedule/web")
    suspend fun getWebSchedule(@Query("date") date: String): List<ScheduleItemDto>

    /** Melhor resultado para um nome (usado no carrossel de favoritas do topo). */
    @GET("singlesearch/shows")
    suspend fun singleSearch(@Query("q") name: String): ShowDto

    /** Usado só quando o detalhe abre sem a série em memória (ex.: o Android matou o processo). */
    @GET("shows/{id}")
    suspend fun getShow(@Path("id") id: Int): ShowDto

    /** Elenco e episódios num pedido só (o TVmaze "embute" os dois na resposta). */
    @GET("shows/{id}?embed[]=cast&embed[]=episodes")
    suspend fun getShowWithEmbeds(@Path("id") id: Int): ShowWithEmbedsDto
}
