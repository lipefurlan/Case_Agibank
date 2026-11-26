package br.com.agibankcase.backend

import br.com.agibankcase.backend.config.DatabaseUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DatabaseUrlTest {

    @Test
    fun `converte a URL do Railway para JDBC`() {
        val db = DatabaseUrl.fromEnv("postgresql://postgres:s3nh%40@db.railway.internal:5432/railway")!!
        assertEquals("jdbc:postgresql://db.railway.internal:5432/railway", db.jdbcUrl)
        assertEquals("postgres", db.username)
        assertEquals("s3nh@", db.password)
    }

    @Test
    fun `aceita postgres sem porta e mantem query`() {
        val db = DatabaseUrl.fromEnv("postgres://u:p@host/db?sslmode=require")!!
        assertEquals("jdbc:postgresql://host:5432/db?sslmode=require", db.jdbcUrl)
    }

    @Test
    fun `ignora vazio e repassa jdbc`() {
        assertNull(DatabaseUrl.fromEnv(""))
        assertNull(DatabaseUrl.fromEnv(null))
        assertEquals("jdbc:h2:mem:x", DatabaseUrl.fromEnv("jdbc:h2:mem:x")!!.jdbcUrl)
    }
}
