package com.vgt.bloblo.blog.service

import com.vgt.bloblo.blog.repository.BlogRepository
import com.vgt.bloblo.blog.repository.PostRepository
import com.vgt.bloblo.blog.util.BlogExtractor
import com.vgt.jooq.tables.pojos.Blog
import com.vgt.jooq.tables.pojos.Post
import org.jsoup.Connection
import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.mockStatic
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import org.springframework.http.HttpEntity
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.client.RestTemplate

/**
 * BlogCrawlingService 단위 테스트
 *
 * @author 박준수
 */
@ExtendWith(MockitoExtension::class)
class BlogCrawlingServiceTest {

    @Mock
    private lateinit var blogRepository: BlogRepository

    @Mock
    private lateinit var postRepository: PostRepository

    @Mock
    private lateinit var blogExtractor: BlogExtractor

    @Mock
    private lateinit var summaryService: SummaryService

    @Mock
    private lateinit var blogSlackBotService: BlogSlackBotService

    @Mock
    private lateinit var restTemplate: RestTemplate

    @InjectMocks
    private lateinit var blogCrawlingService: BlogCrawlingService

    companion object {
        private const val BLOG_URL = "https://test-blog.com"
        private const val RSS_URL = "https://test-blog.com/rss"
        private const val POST_URL = "https://test-blog.com/post/1"
        private const val POST_TITLE = "Test Post Title"

        /**
         * Rome 파서가 인식하는 최소 유효 RSS 2.0.
         * description 텍스트는 Jsoup.parse().text() 후 100자를 초과해 HTML 폴백 없이 처리된다.
         */
        val RSS_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Test Blog</title>
                <link>$BLOG_URL</link>
                <description>Test Blog</description>
                <item>
                  <title>$POST_TITLE</title>
                  <link>$POST_URL</link>
                  <description>This is a test blog post description that has more than one hundred characters to satisfy the length check in the crawling service implementation.</description>
                  <pubDate>Fri, 28 Feb 2025 00:00:00 +0000</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()
    }

    /* =========================
       빈 블로그 목록
     ========================= */

    @Test
    fun `collectNewPostsFromBlogs - 블로그 목록이 비어있으면 아무것도 처리하지 않는다`() {
        whenever(blogRepository.findAll()).thenReturn(emptyList())

        blogCrawlingService.collectNewPostsFromBlogs()

        verifyNoInteractions(postRepository, restTemplate, summaryService, blogSlackBotService)
    }

    /* =========================
       RSS 처리
     ========================= */

    @Test
    fun `collectNewPostsFromBlogs - RSS 블로그의 rssUrl이 null이면 수집을 건너뛴다`() {
        val blog = Blog(id = 1L, sourceType = "RSS", rssUrl = null, url = BLOG_URL)
        whenever(blogRepository.findAll()).thenReturn(listOf(blog))

        blogCrawlingService.collectNewPostsFromBlogs()

        verifyNoInteractions(postRepository, restTemplate, summaryService, blogSlackBotService)
    }

    @Test
    fun `collectNewPostsFromBlogs - RSS 수집 중 네트워크 예외가 발생해도 중단 없이 처리된다`() {
        val blog = Blog(id = 1L, sourceType = "RSS", rssUrl = RSS_URL, url = BLOG_URL)
        whenever(blogRepository.findAll()).thenReturn(listOf(blog))
        doThrow(RuntimeException("network error")).whenever(restTemplate)
            .exchange(any<String>(), any<HttpMethod>(), any<HttpEntity<Void>>(), eq(ByteArray::class.java))

        blogCrawlingService.collectNewPostsFromBlogs()

        verifyNoInteractions(postRepository, summaryService, blogSlackBotService)
    }

    @Test
    fun `collectNewPostsFromBlogs - 이미 수집된 RSS 게시글은 저장하지 않는다`() {
        val blog = Blog(id = 1L, sourceType = "RSS", rssUrl = RSS_URL, url = BLOG_URL)
        whenever(blogRepository.findAll()).thenReturn(listOf(blog))
        whenever(postRepository.existsByPostUrl(POST_URL)).thenReturn(true)
        stubRssResponse()

        blogCrawlingService.collectNewPostsFromBlogs()

        verify(postRepository).existsByPostUrl(POST_URL)
        verifyNoMoreInteractions(postRepository) // insertPost 미호출 검증
        verifyNoInteractions(summaryService, blogSlackBotService)
    }

    @Test
    fun `collectNewPostsFromBlogs - 신규 RSS 게시글을 크롤링하여 저장하고 슬랙으로 전송한다`() {
        val blog = Blog(id = 1L, sourceType = "RSS", rssUrl = RSS_URL, url = BLOG_URL)
        val summary = "요약된 내용"

        whenever(blogRepository.findAll()).thenReturn(listOf(blog))
        whenever(postRepository.existsByPostUrl(POST_URL)).thenReturn(false)
        whenever(blogExtractor.cleanTextForLLM(any())).thenReturn("정제된 본문")
        whenever(summaryService.summarize(any())).thenReturn(summary)
        stubRssResponse()

        blogCrawlingService.collectNewPostsFromBlogs()

        verify(postRepository).insertPost(any<Post>())
        verify(blogSlackBotService).send(
            eq(POST_TITLE),
            eq(summary),
            eq(POST_URL)
        )
    }

    /* =========================
       HTML 처리
     ========================= */

    @Test
    fun `collectNewPostsFromBlogs - 이미 수집된 HTML 게시글은 저장하지 않는다`() {
        val blogUrl = "https://html-blog.com"
        val postUrl = "https://html-blog.com/post/123"
        val blog = Blog(id = 1L, sourceType = "HTML", rssUrl = null, url = blogUrl)

        // mockStatic 진입 전에 실제 Jsoup.parse로 Document 생성
        val htmlDocument = Jsoup.parse(
            """<html><body><a href="$postUrl">Post</a></body></html>""",
            blogUrl
        )

        whenever(blogRepository.findAll()).thenReturn(listOf(blog))
        whenever(postRepository.existsByPostUrl(postUrl)).thenReturn(true)

        mockStatic(Jsoup::class.java).use { mockedJsoup ->
            val mockConnection = mock<Connection>()
            mockedJsoup.`when`<Connection> { Jsoup.connect(blogUrl) }.thenReturn(mockConnection)
            whenever(mockConnection.userAgent(any())).thenReturn(mockConnection)
            whenever(mockConnection.timeout(any())).thenReturn(mockConnection)
            whenever(mockConnection.get()).thenReturn(htmlDocument)

            blogCrawlingService.collectNewPostsFromBlogs()
        }

        verify(postRepository).existsByPostUrl(postUrl)
        verifyNoMoreInteractions(postRepository) // insertPost 미호출 검증
        verifyNoInteractions(summaryService, blogSlackBotService)
    }

    /* =========================
       헬퍼
     ========================= */

    /**
     * restTemplate.exchange()가 유효한 RSS XML을 담은 200 응답을 반환하도록 스텁
     */
    private fun stubRssResponse() {
        val response: ResponseEntity<ByteArray> = ResponseEntity(RSS_XML.toByteArray(Charsets.UTF_8), HttpStatus.OK)
        doReturn(response).whenever(restTemplate)
            .exchange(any<String>(), any<HttpMethod>(), any<HttpEntity<Void>>(), eq(ByteArray::class.java))
    }
}
