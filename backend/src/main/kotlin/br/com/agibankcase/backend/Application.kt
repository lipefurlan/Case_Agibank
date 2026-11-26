package br.com.agibankcase.backend

import br.com.agibankcase.backend.config.DatabaseUrl
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class Application

fun main(args: Array<String>) {
    // O Railway entrega DATABASE_URL no formato postgresql://user:senha@host:porta/banco.
    // O JDBC precisa de jdbc:postgresql://host:porta/banco com usuário e senha separados.
    DatabaseUrl.fromEnv(System.getenv("DATABASE_URL"))?.applyAsSystemProperties()
    runApplication<Application>(*args)
}
