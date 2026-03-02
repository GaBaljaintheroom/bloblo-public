package com.vgt.bloblo.blog.service

import com.vgt.bloblo.blog.dto.BlogRegisterReq
import com.vgt.bloblo.blog.repository.BlogRepository
import com.vgt.bloblo.blog.constants.BlogSourceType
import com.vgt.bloblo.blog.util.RssDetector
import com.vgt.jooq.tables.pojos.Blog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

/**
 * BlogService 단위 테스트
 *
 * @author 박준수
 */
@ExtendWith(MockitoExtension::class)
class BlogServiceTest {

    @Mock
    private lateinit var blogRepository: BlogRepository

    @Mock
    private lateinit var rssDetector: RssDetector

    @InjectMocks
    private lateinit var blogService: BlogService

    /* =========================
       registerBlog
     ========================= */

    @Test
    fun `registerBlog - RSS URL이 감지되면 RSS 타입으로 등록된다`() {
        val req = BlogRegisterReq(name = "테스트 블로그", url = "https://example.com")
        val rssUrl = "https://example.com/rss"
        val expectedBlog = Blog(id = 1L, name = req.name, url = req.url, rssUrl = rssUrl, sourceType = "RSS")

        whenever(blogRepository.existsByNameOrUrl(req.name, req.url)).thenReturn(false)
        whenever(rssDetector.detect(req.url)).thenReturn(rssUrl)
        whenever(blogRepository.insertBlog(req.name, req.url, rssUrl, BlogSourceType.RSS)).thenReturn(expectedBlog)

        val result = blogService.registerBlog(req)

        assertEquals(expectedBlog, result)
        verify(blogRepository).insertBlog(req.name, req.url, rssUrl, BlogSourceType.RSS)
    }

    @Test
    fun `registerBlog - RSS URL이 없으면 HTML 타입으로 등록된다`() {
        val req = BlogRegisterReq(name = "HTML 블로그", url = "https://html-blog.com")
        val expectedBlog = Blog(id = 2L, name = req.name, url = req.url, rssUrl = null, sourceType = "HTML")

        whenever(blogRepository.existsByNameOrUrl(req.name, req.url)).thenReturn(false)
        whenever(rssDetector.detect(req.url)).thenReturn(null)
        whenever(blogRepository.insertBlog(req.name, req.url, null, BlogSourceType.HTML)).thenReturn(expectedBlog)

        val result = blogService.registerBlog(req)

        assertEquals(expectedBlog, result)
        verify(blogRepository).insertBlog(req.name, req.url, null, BlogSourceType.HTML)
    }

    @Test
    fun `registerBlog - 이름 또는 URL이 중복이면 예외가 발생하고 insertBlog는 호출되지 않는다`() {
        val req = BlogRegisterReq(name = "중복 블로그", url = "https://duplicate.com")

        whenever(blogRepository.existsByNameOrUrl(req.name, req.url)).thenReturn(true)

        val ex = assertThrows<IllegalArgumentException> {
            blogService.registerBlog(req)
        }

        assertEquals("이미 등록된 블로그입니다.", ex.message)
        verify(blogRepository).existsByNameOrUrl(req.name, req.url)
        verifyNoMoreInteractions(blogRepository) // insertBlog 미호출 검증
    }

    /* =========================
       unsubscribeBlog
     ========================= */

    @Test
    fun `unsubscribeBlog - 존재하는 블로그를 정상 삭제하고 반환한다`() {
        val blogId = 1L
        val blog = Blog(id = blogId, name = "테스트 블로그", url = "https://example.com")

        whenever(blogRepository.findById(blogId)).thenReturn(blog)
        whenever(blogRepository.deleteBlog(blogId)).thenReturn(1)

        val result = blogService.unsubscribeBlog(blogId)

        assertEquals(blog, result)
        verify(blogRepository).deleteBlog(blogId)
    }

    @Test
    fun `unsubscribeBlog - 존재하지 않는 blogId면 예외가 발생하고 deleteBlog는 호출되지 않는다`() {
        val blogId = 999L

        whenever(blogRepository.findById(blogId)).thenReturn(null)

        val ex = assertThrows<IllegalArgumentException> {
            blogService.unsubscribeBlog(blogId)
        }

        assertEquals("블로그를 찾을 수 없습니다.", ex.message)
        verify(blogRepository, never()).deleteBlog(blogId)
    }

    @Test
    fun `unsubscribeBlog - 삭제 행이 0개이면 예외가 발생한다`() {
        val blogId = 1L
        val blog = Blog(id = blogId, name = "테스트 블로그", url = "https://example.com")

        whenever(blogRepository.findById(blogId)).thenReturn(blog)
        whenever(blogRepository.deleteBlog(blogId)).thenReturn(0)

        val ex = assertThrows<IllegalArgumentException> {
            blogService.unsubscribeBlog(blogId)
        }

        assertEquals("블로그를 찾을 수 없습니다.", ex.message)
    }
}
