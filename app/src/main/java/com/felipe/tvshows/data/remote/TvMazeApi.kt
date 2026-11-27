package com.felipe.tvshows.data.remote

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
     * Catálogo inteiro do TVmaze, 250 séries por página, na ordem de cadastro (sem filtro).
     * Depois da última página a API responde 404. Usado na seção "Explorar" (rolagem infinita).
     */
    @GET("shows")
    suspend fun getShowsPage(@Query("page") page: Int): List<ShowDto>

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
