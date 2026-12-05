package com.pharmacyflow

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.builder.SpringApplicationBuilder
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.RabbitMQContainer
import java.sql.DriverManager

/** Starts real infrastructure and verifies migrations and Hibernate validation. */
class InfrastructureSmokeTest :
    FunSpec({
        val postgres = PostgreSQLContainer<Nothing>("postgres:17.6")
        val rabbit = RabbitMQContainer("rabbitmq:4.1.4-management")
        beforeSpec {
            postgres.start()
            try {
                rabbit.start()
            } catch (error: Exception) {
                postgres.stop()
                throw error
            }
        }
        afterSpec {
            rabbit.stop()
            postgres.stop()
        }
        test("test profile migrates and validates an isolated database") {
            val context =
                SpringApplicationBuilder(PharmacyFlowApplication::class.java)
                    .profiles("test")
                    .properties(
                        "server.port=0",
                        "spring.datasource.url=${postgres.jdbcUrl}",
                        "spring.datasource.username=${postgres.username}",
                        "spring.datasource.password=${postgres.password}",
                        "spring.rabbitmq.host=${rabbit.host}",
                        "spring.rabbitmq.port=${rabbit.amqpPort}",
                        "spring.rabbitmq.username=${rabbit.adminUsername}",
                        "spring.rabbitmq.password=${rabbit.adminPassword}",
                    ).run()
            try {
                val factory = context.getBean(CachingConnectionFactory::class.java)
                factory.isPublisherConfirms shouldBe true
                factory.isPublisherReturns shouldBe true
                context
                    .getBean(RabbitTemplate::class.java)
                    .isMandatoryFor(Message(byteArrayOf(), MessageProperties())) shouldBe true
                DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
                    connection.createStatement().use { statement ->
                        statement.executeQuery("SELECT count(*) FROM medications").use { rows ->
                            rows.next()
                            rows.getInt(1) shouldBe 0
                        }
                    }
                }
            } finally {
                context.close()
            }
        }
    })
