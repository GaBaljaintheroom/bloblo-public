package com.vgt.bloblo.blog.property

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 슬랙 프로퍼티
 *
 * @author 박준수
 * 
 */
@ConfigurationProperties("slack")
class SlackProperties (
    var botToken: String,
    var channelId: String,
    var chatbotPostUrl: String
)
