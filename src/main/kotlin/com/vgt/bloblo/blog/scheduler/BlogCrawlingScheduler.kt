package com.vgt.bloblo.blog.scheduler

import com.vgt.bloblo.blog.service.BlogCrawlingService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * 블로그 크롤링 서비스
 *
 * @author 박준수
 * 
 */
@Component
class BlogCrawlingScheduler(
    private var blogCrawlingService: BlogCrawlingService
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    //"0 5 7,12,18,22 * * *",
    @Scheduled(
        cron = "0 */5 * * * *",
        zone = "Asia/Seoul"
    )
    fun collectNewPosts() {
        logger.info("🔥 BlogCrawlingScheduler 실행")
        logger.info("⏰ NOW={}", java.time.ZonedDateTime.now())
        try {
            blogCrawlingService.collectNewPostsFromBlogs()
        } catch (e: Exception) {
            logger.error("블로그 크롤링 스케줄 실패", e)
        } finally {
            logger.info("◀ END   {}", java.time.ZonedDateTime.now())
        }
    }

}
