package com.vgt.bloblo.blog.dto

/**
 * 슬랙 봇 메시지 전송 dto
 */
data class SlackBotMessageReq(
    val channel: String,
    val text: String
)