package com.vgt.bloblo.blog.config

import com.vgt.bloblo.blog.property.OllamaProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient

@Configuration
class OllamaRestClientConfig(private val ollamaProperties: OllamaProperties) {

    @Bean
    fun ollamaRestClient(): RestClient =
        RestClient.builder()
            .baseUrl(ollamaProperties.serverUrl)
            .build();
}