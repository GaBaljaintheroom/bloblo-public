package com.vgt.bloblo.blog.service

import com.vgt.bloblo.blog.dto.BlogRegisterReq
import com.vgt.bloblo.blog.repository.BlogRepository
import com.vgt.bloblo.blog.constants.BlogSourceType
import com.vgt.bloblo.blog.util.RssDetector
import com.vgt.jooq.tables.pojos.Blog
import org.springframework.stereotype.Service

/**
 * 블로그 서비스
 *
 * @author 박준수
 * 
 */
@Service
class BlogService(
    private val blogRepository: BlogRepository,
    private val rssDetector: RssDetector
)
{

    fun registerBlog(req: BlogRegisterReq): Blog {
        // 중복 체크
        if (blogRepository.existsByNameOrUrl(req.name, req.url)) {
            throw IllegalArgumentException("이미 등록된 블로그입니다.")
        }

        // rss 탐지
        val rssUrl = rssDetector.detect(req.url)
        val sourceType = BlogSourceType.fromRssUrl(rssUrl)

        // 블로그 등록
        return blogRepository.insertBlog(req.name, req.url, rssUrl, sourceType)
    }

    fun unsubscribeBlog(blogId: Long): Blog {
       val blog = blogRepository.findById(blogId) ?: throw IllegalArgumentException("블로그를 찾을 수 없습니다.")
       val affectedRows = blogRepository.deleteBlog(blog.id!!)
        if (affectedRows == 0) {
            throw IllegalArgumentException("블로그를 찾을 수 없습니다.")
        }

        return blog
    }
}
