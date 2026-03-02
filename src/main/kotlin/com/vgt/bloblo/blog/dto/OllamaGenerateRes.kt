package com.vgt.bloblo.blog.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

@JsonIgnoreProperties(ignoreUnknown = true)
data class OllamaGenerateRes(
    val response: String
)