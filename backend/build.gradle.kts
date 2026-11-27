// Build do backend (equivale ao pom.xml do Maven, mas em Kotlin).
plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.spring") version "2.2.21" // abre as classes para os proxies do Spring
    kotlin("plugin.jpa") version "2.2.21"    // gera construtor vazio para as @Entity
    id("org.springframework.boot") version "3.5.16"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "br.com.agibankcase"
version = "1.0.0"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

repositories { mavenCentral() }

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // Banco: Postgres em produção, H2 (modo Postgres) para rodar local e nos testes
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("com.h2database:h2")

    // IA: SDK oficial da Anthropic para Java/Kotlin
    implementation("com.anthropic:anthropic-java:3.14.0")
    // Cache em memória com expiração (respostas de IA por 24h)
    implementation("com.github.ben-manes.caffeine:caffeine")

    testImplementation("org.springframework.boot:spring-boot-starter-test") {
        exclude(module = "mockito-core") // usamos MockK, que é o "Mockito do Kotlin"
    }
    testImplementation("io.mockk:mockk:1.14.12")
    testImplementation("com.ninja-squad:springmockk:4.0.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

tasks.withType<Test> { useJUnitPlatform() }

// Gera só o jar executável (app.jar), sem o "-plain"
tasks.jar { enabled = false }
tasks.bootJar { archiveFileName = "app.jar" }
