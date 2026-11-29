package com.felipe.tvshows.di

import com.felipe.tvshows.BuildConfig
import com.felipe.tvshows.data.backend.BackendApi
import com.felipe.tvshows.data.backend.DeviceIdProvider
import com.felipe.tvshows.data.backend.InsightRepositoryImpl
import com.felipe.tvshows.data.backend.ReviewRepositoryImpl
import com.felipe.tvshows.data.remote.TvMazeApi
import com.felipe.tvshows.data.repository.ShowRepositoryImpl
import com.felipe.tvshows.domain.repository.InsightRepository
import com.felipe.tvshows.domain.repository.ReviewRepository
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetAiringThisWeekUseCase
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.domain.usecase.GetShowExtrasUseCase
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.domain.usecase.GetSimilarShowsUseCase
import com.felipe.tvshows.domain.usecase.RecommendShowsUseCase
import com.felipe.tvshows.domain.usecase.SearchShowsUseCase
import com.felipe.tvshows.presentation.detail.ShowDetailViewModel
import com.felipe.tvshows.presentation.list.ShowListViewModel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/*
 * Koin = injeção de dependência, como o @Configuration + @Bean do Spring, só que sem anotação.
 *   single { }    -> um objeto só para o app inteiro (singleton, como um @Bean padrão)
 *   factory { }   -> um objeto novo a cada pedido
 *   viewModel { } -> um ViewModel por tela, que o Android guarda durante a rotação
 *   get()         -> "me dá a dependência desse tipo" (como o @Autowired)
 */

private val BACKEND = named("backend")

val networkModule = module {
    // ignoreUnknownKeys: o TVmaze devolve dezenas de campos; lemos só os que o DTO declara.
    single { Json { ignoreUnknownKeys = true; explicitNulls = false } }

    single {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
                }
            }
            .build()
    }

    single<TvMazeApi> {
        Retrofit.Builder()
            .baseUrl(BuildConfig.TVMAZE_BASE_URL)
            .client(get())
            .addConverterFactory(get<Json>().asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TvMazeApi::class.java)
    }

    single { DeviceIdProvider(androidContext()) }

    // Cliente do backend: herda o OkHttp acima e acrescenta o header X-Device-Id em toda chamada.
    single(BACKEND) {
        val deviceId = get<DeviceIdProvider>()
        get<OkHttpClient>().newBuilder()
            .readTimeout(40, TimeUnit.SECONDS) // a IA pode levar alguns segundos
            .addInterceptor { chain ->
                // runBlocking aqui é seguro: o interceptor já roda numa thread de rede do OkHttp.
                val id = runBlocking { deviceId.get() }
                chain.proceed(chain.request().newBuilder().header("X-Device-Id", id).build())
            }
            .build()
    }

    single<BackendApi> {
        Retrofit.Builder()
            // Sem URL configurada o Retrofit ainda precisa de uma base válida; nunca será chamada.
            .baseUrl(BuildConfig.BACKEND_URL.ifBlank { "http://localhost/" }.let { if (it.endsWith("/")) it else "$it/" })
            .client(get(BACKEND))
            .addConverterFactory(get<Json>().asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BackendApi::class.java)
    }
}

val repositoryModule = module {
    single<ShowRepository> { ShowRepositoryImpl(get()) }
    // casos de uso não guardam estado: um novo a cada pedido
    factory { SearchShowsUseCase(get()) }
    factory { GetShowUseCase(get()) }
    factory { GetFavoriteShowsUseCase(get()) }
    factory { GetAiringThisWeekUseCase(get()) }
    factory { RecommendShowsUseCase() }
    factory { GetShowExtrasUseCase(get()) }
    factory { GetSimilarShowsUseCase(get()) }
    // Sem backendUrl no local.properties, os dois ficam desligados e a tela esconde as seções.
    single<InsightRepository> { InsightRepositoryImpl(get(), isEnabled = BuildConfig.BACKEND_URL.isNotBlank()) }
    single<ReviewRepository> { ReviewRepositoryImpl(get(), isEnabled = BuildConfig.BACKEND_URL.isNotBlank()) }
}

val viewModelModule = module {
    viewModel { ShowListViewModel(get(), get(), get(), get()) }
    // O showId chega do Fragment via parametersOf(showId); o resto o Koin resolve com get().
    viewModel { params -> ShowDetailViewModel(showId = params.get(), get(), get(), get(), get(), get()) }
}

val appModules: List<Module> = listOf(networkModule, repositoryModule, viewModelModule)
