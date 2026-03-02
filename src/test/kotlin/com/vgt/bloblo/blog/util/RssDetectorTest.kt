package com.vgt.bloblo.blog.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.whenever
import org.springframework.web.client.RestClient

/**
 * RssDetector 단위 테스트
 *
 * detect()는 세 단계로 RSS URL을 탐색한다:
 *  1. detectFromHtml   - <link rel="alternate" type="…rss…|atom…">
 *  2. detectRssFromLi  - <li class="rss"> a[href]
 *  3. detectByConvention - /rss, /rss.xml, /feed, /atom.xml 순으로 유효성 검사
 *
 * @author 박준수
 */
@ExtendWith(MockitoExtension::class)
class RssDetectorTest {

    @Mock
    private lateinit var restClient: RestClient

    private lateinit var rssDetector: RssDetector

    // RestClient 빌더 체인 mock
    @Mock
    private lateinit var getSpec: RestClient.RequestHeadersUriSpec<*>

    @Mock
    private lateinit var responseSpec: RestClient.ResponseSpec

    companion object {
        private const val BLOG_URL = "https://example.com"
        private const val RSS_URL = "https://example.com/rss"

        /** Rome이 파싱할 수 있는 최소 유효 RSS 2.0 XML */
        private val VALID_RSS_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Test</title>
                <link>$BLOG_URL</link>
                <description>desc</description>
              </channel>
            </rss>
        """.trimIndent()
    }

    @BeforeEach
    fun setUp() {
        rssDetector = RssDetector(restClient)

        // restClient.get() → getSpec
        whenever(restClient.get()).thenReturn(getSpec)
        // getSpec.uri(any) → getSpec (자기 자신 반환으로 체이닝)
        doReturn(getSpec).whenever(getSpec).uri(any<String>())
        // getSpec.retrieve() → responseSpec
        whenever(getSpec.retrieve()).thenReturn(responseSpec)
    }

    /* =========================
       detectFromHtml (1단계)
     ========================= */

    @Test
    fun `detect - RSS type alternate link가 있으면 해당 URL을 반환한다`() {
        val html = """
            <html>
              <head>
                <link rel="alternate" type="application/rss+xml" href="$RSS_URL"/>
              </head>
            </html>
        """
        whenever(responseSpec.body(String::class.java)).thenReturn(html)

        assertEquals(RSS_URL, rssDetector.detect(BLOG_URL))
    }

    @Test
    fun `detect - Atom type alternate link가 있으면 해당 URL을 반환한다`() {
        val atomUrl = "https://example.com/atom.xml"
        val html = """
            <html>
              <head>
                <link rel="alternate" type="application/atom+xml" href="$atomUrl"/>
              </head>
            </html>
        """
        whenever(responseSpec.body(String::class.java)).thenReturn(html)

        assertEquals(atomUrl, rssDetector.detect(BLOG_URL))
    }

    @Test
    fun `detect - type이 rss도 atom도 아닌 alternate link는 무시한다`() {
        // alternate link는 있지만 타입이 text/html → 무시
        // li.rss도 없고 convention도 실패 → null
        val html = """
            <html>
              <head>
                <link rel="alternate" type="text/html" href="https://example.com/other"/>
              </head>
            </html>
        """
        whenever(responseSpec.body(String::class.java)).thenReturn(html)
        whenever(responseSpec.body(ByteArray::class.java)).thenReturn(null)

        assertNull(rssDetector.detect(BLOG_URL))
    }

    /* =========================
       detectRssFromLi (2단계)
     ========================= */

    @Test
    fun `detect - alternate link가 없고 li-rss가 있으면 해당 URL을 반환한다`() {
        // alternate link 없음, li.rss 있음
        val html = """
            <html>
              <body>
                <ul>
                  <li class="rss"><a href="$RSS_URL">RSS</a></li>
                </ul>
              </body>
            </html>
        """
        // detectFromHtml, detectRssFromLi 두 번 모두 같은 HTML 반환
        whenever(responseSpec.body(String::class.java)).thenReturn(html)

        assertEquals(RSS_URL, rssDetector.detect(BLOG_URL))
    }

    /* =========================
       detectByConvention (3단계)
     ========================= */

    @Test
    fun `detect - HTML에서 못 찾으면 관례 URL 중 유효한 첫 번째를 반환한다`() {
        // 1, 2단계 모두 실패 (body String → null)
        whenever(responseSpec.body(String::class.java)).thenReturn(null)
        // 3단계: body ByteArray → 유효한 RSS XML
        whenever(responseSpec.body(ByteArray::class.java))
            .thenReturn(VALID_RSS_XML.toByteArray(Charsets.UTF_8))

        // candidates 첫 번째가 "$BLOG_URL/rss"
        assertEquals("$BLOG_URL/rss", rssDetector.detect(BLOG_URL))
    }

    @Test
    fun `detect - 관례 URL 첫 번째가 유효하지 않으면 다음 후보를 시도한다`() {
        whenever(responseSpec.body(String::class.java)).thenReturn(null)
        // 첫 번째 호출(rss) → 빈 배열 → 파싱 실패 → false
        // 두 번째 호출(rss.xml) → 유효한 RSS → true
        whenever(responseSpec.body(ByteArray::class.java))
            .thenReturn(ByteArray(0))                                 // /rss   실패
            .thenReturn(VALID_RSS_XML.toByteArray(Charsets.UTF_8))   // /rss.xml 성공

        assertEquals("$BLOG_URL/rss.xml", rssDetector.detect(BLOG_URL))
    }

    @Test
    fun `detect - 모든 탐지 전략이 실패하면 null을 반환한다`() {
        whenever(responseSpec.body(String::class.java)).thenReturn(null)
        whenever(responseSpec.body(ByteArray::class.java)).thenReturn(null)

        assertNull(rssDetector.detect(BLOG_URL))
    }

    /* =========================
       예외 처리
     ========================= */

    @Test
    fun `detect - restClient에서 예외가 발생하면 null을 반환한다`() {
        whenever(getSpec.retrieve())
            .thenThrow(RuntimeException("network error"))

        assertNull(rssDetector.detect(BLOG_URL))
    }

    @Test
    fun `detect - 후행 슬래시가 있는 URL도 올바른 관례 URL을 생성한다`() {
        whenever(responseSpec.body(String::class.java)).thenReturn(null)
        whenever(responseSpec.body(ByteArray::class.java))
            .thenReturn(VALID_RSS_XML.toByteArray(Charsets.UTF_8))

        // 후행 슬래시 제거 후 /rss 추가 → "https://example.com/rss"
        assertEquals("$BLOG_URL/rss", rssDetector.detect("$BLOG_URL/"))
    }
}
