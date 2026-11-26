package com.felipe.tvshows.di

import org.koin.core.module.Module

/*
 * Koin = injeção de dependência, como o @Configuration + @Bean do Spring, só que sem anotação.
 * Os módulos (rede, repositórios, ViewModels) entram aqui conforme as camadas forem criadas.
 */
val appModules: List<Module> = emptyList()
