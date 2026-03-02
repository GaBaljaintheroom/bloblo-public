package com.vgt.bloblo.blog.service


import com.vgt.bloblo.blog.dto.SlackBotMessageReq
import com.vgt.bloblo.blog.property.SlackProperties
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

/**
 * 슬랙에 메시지 보내는 서비스
 *
 * @author 박준수
 */
@Service
class BlogSlackBotService(
    private var slackProperties: SlackProperties,
    private var restClient: RestClient
) {

    fun send(title: String, summaryText: String, postUrl: String) {
        val totalBlogSummaryMessage = buildBlogSummaryMessage(title, summaryText, postUrl);

        restClient.post()
            .uri(slackProperties.chatbotPostUrl)
            .header("Authorization", "Bearer " + slackProperties.botToken)
            .header("Content-Type", "application/json")
            .body(
                SlackBotMessageReq(
                    channel = slackProperties.channelId,
                    text = totalBlogSummaryMessage
                )
            )
            .retrieve()
            .toBodilessEntity()

    }

    fun buildBlogSummaryMessage(
        title: String,
        summaryText: String,
        postUrl: String
    ): String {
        return """
        📝 *새 기술 블로그 요약이 도착했어요!*
        
        📌 *제목*
        $title
        
        🧠 *요약*
        $summaryText
        
        🔗 *원문 보기*
        <$postUrl>
    """.trimIndent()
    }

}