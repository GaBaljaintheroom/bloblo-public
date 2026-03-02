package com.vgt.bloblo.blog.util

import org.jsoup.nodes.Document
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * 일반 블로그 추출 구현체
 *
 * @author 박준수
 * 
 */
@Component
class GenericBlogExtractor: BlogExtractor {

    private val logger = LoggerFactory.getLogger(this::class.java)

    override fun extractTitle(document: Document): String {
        // 1순위: og:title
        document.selectFirst("meta[property=og:title]")?.let {
            return it.attr("content").trim()
        }

        // 2순위: <title>
        document.selectFirst("title")?.let {
            return it.text().trim()
        }

        // 3순위: h1
        document.selectFirst("h1")?.let {
            return it.text().trim()
        }

        logger.warn("제목을 추출할 수 없습니다. URL: {}", document.baseUri())
        return "";
    }

    override fun extractContent(document: Document): String {
        // 우선순위 기반 selector 목록
        val candidates = setOf(
            "article",
            "post_article",
            "post-content-inner",
            "main",
            "div.post-content",
            "div.article-content",
            "div.content"
        )

        for (selector in candidates) {
            val element = document.selectFirst(selector)
            if (element != null) {
                return cleanTextForLLM(element.wholeText())
            }
        }

        logger.warn("본문을 추출할 수 없습니다. URL: {}", document.baseUri())

        return "";
    }

    /**
     * LLM 입력용 텍스트 정제
     */
    override fun cleanTextForLLM(text: String): String {
        return text
            // 여러 공백 → 하나
            .replace(Regex("[ \\t]+"), " ")

            // 3줄 이상 줄바꿈 → 2줄
            .replace(Regex("\n{3,}"), "\n\n")

            // NBSP 제거
            .replace("\u00A0", " ")

            // 문단 앞뒤 공백 제거
            .lines()
            .joinToString("\n") { it.trim() }

            // 전체 trim
            .trim()
    }

}
