package com.vgt.bloblo.blog.service

import com.vgt.bloblo.blog.dto.OllamaGenerateRes
import com.vgt.bloblo.blog.property.OllamaProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

/**
 * 블로그 요약 서비스
 *
 * ollama 사용
 */
@Service
class OllamaSummaryService(
    private val ollamaRestClient: RestClient,
    private val ollamaProperties: OllamaProperties
) : SummaryService {
    private val logger = LoggerFactory.getLogger(this::class.java)

    private var model = ollamaProperties.model

    override fun summarize(content: String): String {
        val prompt = """
            너는 기술 블로그 큐레이션 서비스를 위한 에디터다.
            
            아래 블로그 글을 읽고,
            처음 방문한 사용자가
            "이 글이 어떤 내용을 다루는지" 빠르게 이해하고
            더 읽어보고 싶도록 만드는 소개 문장을 작성해줘.
            
            조건:
            - 3~5문장
            - 글의 핵심 주제와 문제의식이 드러나야 한다
            - 세부 구현이나 결론은 모두 생략한다
            - 담백한 소개 톤으로 작성한다
            - 원문에 없는 내용은 추측해서 추가하지 않는다
            - 한국어로 작성한다
            
            ---
            $content
            """.trimIndent()

        return try {
            val answer = ollamaRestClient.post()
                .uri("/api/generate")
                .body(
                    mapOf(
                        "model" to model,
                        "prompt" to prompt,
                        "stream" to false
                    )
                )
                .retrieve()
                .body(OllamaGenerateRes::class.java)

            if (answer == null) {
                logger.warn("Ollama 응답이 비어 있습니다.")
                ""
            } else {
                logger.debug("올라마 응답 : {}", answer)
                answer.response.trim()
            }
        } catch (e: Exception) {
            logger.error("Ollama 요약 실패: {}", e.message, e)
            "" // 실패 시 빈 문자열 반환
        }
    }
}
