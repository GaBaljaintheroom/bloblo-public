package com.vgt.bloblo.blog.property

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "ollama")
class OllamaProperties (
    var serverUrl: String,
    var model: String
)