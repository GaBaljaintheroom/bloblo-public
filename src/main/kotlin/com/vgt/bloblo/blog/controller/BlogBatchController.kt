package com.vgt.bloblo.blog.controller

import com.vgt.bloblo.blog.service.BlogCrawlingService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 블로그 배치 수동 실행 컨트롤러
 *
 * @author 박준수
 */
@RestController
@RequestMapping("/blog/batch")
class BlogBatchController(
    private val blogCrawlingService: BlogCrawlingService
) {

    /**
     * 블로그 신규 게시글 수집 수동 실행
     */
    @PostMapping("/collect")
    fun collectNewPosts(): ResponseEntity<Void> {
        blogCrawlingService.collectNewPostsFromBlogs()
        return ResponseEntity.ok().build()
    }
}
