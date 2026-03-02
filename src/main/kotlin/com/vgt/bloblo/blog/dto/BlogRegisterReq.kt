package com.vgt.bloblo.blog.dto

/**
 * 블로그 생성 req
 *
 * @author 박준수
 * 
 */
data class BlogRegisterReq (
    val name: String,
    var url: String
)
