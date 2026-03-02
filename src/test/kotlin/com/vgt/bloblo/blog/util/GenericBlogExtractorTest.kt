package com.vgt.bloblo.blog.util

import org.jsoup.Jsoup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * GenericBlogExtractor 단위 테스트
 *
 * @author 박준수
 */
class GenericBlogExtractorTest {

    private lateinit var extractor: GenericBlogExtractor

    @BeforeEach
    fun setUp() {
        extractor = GenericBlogExtractor()
    }

    /* =========================
       extractTitle
     ========================= */

    @Test
    fun `extractTitle - og-title이 있으면 og-title을 반환한다`() {
        val document = parse("""
            <html>
              <head>
                <meta property="og:title" content="  OG 제목  "/>
                <title>일반 제목</title>
              </head>
            </html>
        """)

        assertEquals("OG 제목", extractor.extractTitle(document))
    }

    @Test
    fun `extractTitle - og-title이 없으면 title 태그를 반환한다`() {
        val document = parse("""
            <html>
              <head>
                <title>  HTML 제목  </title>
              </head>
              <body><h1>H1 제목</h1></body>
            </html>
        """)

        assertEquals("HTML 제목", extractor.extractTitle(document))
    }

    @Test
    fun `extractTitle - og-title과 title 태그가 없으면 h1을 반환한다`() {
        val document = parse("""
            <html>
              <body><h1>  H1 제목  </h1></body>
            </html>
        """)

        assertEquals("H1 제목", extractor.extractTitle(document))
    }

    @Test
    fun `extractTitle - 아무것도 없으면 빈 문자열을 반환한다`() {
        val document = parse("<html><body><p>본문만 있음</p></body></html>")

        assertEquals("", extractor.extractTitle(document))
    }

    /* =========================
       extractContent
     ========================= */

    @Test
    fun `extractContent - article 태그가 있으면 해당 본문을 반환한다`() {
        val document = parse("""
            <html><body>
              <article>본문 내용입니다</article>
              <main>메인 내용</main>
            </body></html>
        """)

        val result = extractor.extractContent(document)
        assertEquals("본문 내용입니다", result)
    }

    @Test
    fun `extractContent - article이 없고 main이 있으면 main 본문을 반환한다`() {
        val document = parse("""
            <html><body>
              <main>메인 내용</main>
              <div class="content">콘텐츠</div>
            </body></html>
        """)

        val result = extractor.extractContent(document)
        assertEquals("메인 내용", result)
    }

    @Test
    fun `extractContent - div post-content가 있으면 해당 본문을 반환한다`() {
        val document = parse("""
            <html><body>
              <div class="post-content">포스트 내용</div>
            </body></html>
        """)

        val result = extractor.extractContent(document)
        assertEquals("포스트 내용", result)
    }

    @Test
    fun `extractContent - 매칭되는 셀렉터가 없으면 빈 문자열을 반환한다`() {
        val document = parse("""
            <html><body>
              <div class="unknown">알 수 없는 영역</div>
            </body></html>
        """)

        assertEquals("", extractor.extractContent(document))
    }

    /* =========================
       cleanTextForLLM
     ========================= */

    @Test
    fun `cleanTextForLLM - 연속 공백이 하나로 줄어든다`() {
        val result = extractor.cleanTextForLLM("hello   world\t\ttab")
        assertEquals("hello world tab", result)
    }

    @Test
    fun `cleanTextForLLM - 3줄 이상 연속 줄바꿈이 2줄로 줄어든다`() {
        val result = extractor.cleanTextForLLM("문단 A\n\n\n\n문단 B")
        assertEquals("문단 A\n\n문단 B", result)
    }

    @Test
    fun `cleanTextForLLM - NBSP가 일반 공백으로 치환된다`() {
        val result = extractor.cleanTextForLLM("hello\u00A0world")
        assertEquals("hello world", result)
    }

    @Test
    fun `cleanTextForLLM - 각 줄 앞뒤 공백이 제거된다`() {
        val result = extractor.cleanTextForLLM("  첫 줄  \n  둘째 줄  ")
        assertEquals("첫 줄\n둘째 줄", result)
    }

    @Test
    fun `cleanTextForLLM - 전체 앞뒤 공백이 제거된다`() {
        val result = extractor.cleanTextForLLM("\n\n텍스트\n\n")
        assertEquals("텍스트", result)
    }

    @Test
    fun `cleanTextForLLM - 공백·줄바꿈·NBSP가 복합으로 정제된다`() {
        val input = "  hello\u00A0world  \n\n\n\n  foo   bar  "
        val result = extractor.cleanTextForLLM(input)
        assertEquals("hello world\n\nfoo bar", result)
    }

    /* =========================
       헬퍼
     ========================= */

    private fun parse(html: String) = Jsoup.parse(html.trimIndent())
}
