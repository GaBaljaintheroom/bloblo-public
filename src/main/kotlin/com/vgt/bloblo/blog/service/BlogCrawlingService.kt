package com.vgt.bloblo.blog.service

import com.rometools.rome.feed.synd.SyndEntry
import com.rometools.rome.io.SyndFeedInput
import com.vgt.bloblo.blog.repository.BlogRepository
import com.vgt.bloblo.blog.repository.PostRepository
import com.vgt.bloblo.blog.constants.BlogSourceType
import com.vgt.bloblo.blog.util.BlogExtractor
import com.vgt.jooq.tables.pojos.Post
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.slf4j.LoggerFactory
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.stereotype.Service
import org.springframework.util.ObjectUtils
import org.springframework.web.client.RestTemplate
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.net.URI
import java.time.Instant

/**
 * 블로그 크롤링 서비스
 *
 * @author 박준수
 *
 */
@Service
class BlogCrawlingService(
    private val blogRepository: BlogRepository,
    private val postRepository: PostRepository,
    private val blogExtractor: BlogExtractor,
    private val summaryService: SummaryService,
    private val blogSlackBotService: BlogSlackBotService,
    private val restTemplate: RestTemplate,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    /**
     * blog 테이블 기준으로 신규 게시글 수집
     */
    fun collectNewPostsFromBlogs() {
        blogRepository.findAll().forEach { blog ->
            val sourceType = BlogSourceType.from(blog.sourceType)

            when (sourceType) {
                BlogSourceType.RSS -> {
                    val entries = blog.rssUrl
                        ?.let { collectFromRss(it) }
                        ?: emptyList()

                    entries.forEach { entry ->
                        val postUrl = entry.link ?: return@forEach
                        if (postRepository.existsByPostUrl(postUrl)) return@forEach

                        crawlAndSaveFromRss(entry, blog.id!!)
                    }
                }

                BlogSourceType.HTML -> {
                    val postUrls = blog.url
                        ?.let { collectFromHtml(it) }
                        ?: emptyList()

                    postUrls.forEach { postUrl ->
                        if (postRepository.existsByPostUrl(postUrl)) return@forEach

                        crawlAndSaveFromHtml(postUrl, blog.id!!)
                    }
                }
            }
        }
    }

    /* =========================
       HTML 처리
     ========================= */

    private fun collectFromHtml(blogUrl: String): List<String> {
        val document = getHtmlDocument(blogUrl) ?: return listOf()

        return extractPostUrlsBySource(document, blogUrl)
    }

    private fun crawlAndSaveFromHtml(postUrl: String, blogId: Long) {
        val document = getHtmlDocument(postUrl) ?: return

        val title = blogExtractor.extractTitle(document)
        val content = blogExtractor.extractContent(document)

        if (title.isBlank() || content.isBlank()) {
            logger.warn(
                "HTML 게시글 처리 skipped: 제목 또는 본문이 비어 있음 - postUrl={}",
                postUrl
            )
            return
        }

        val summaryResult = summarize(content, postUrl)

        savePost(
            blogId = blogId,
            postUrl = postUrl,
            title = title,
            content = content,
            summary = summaryResult.summary,
            durationMs = summaryResult.durationMs
        )
    }

    /* =========================
       RSS 처리
     ========================= */

    private fun collectFromRss(
        rssUrl: String,
        depth: Int = 0
    ): List<SyndEntry> {
        if (depth > 3) return emptyList() // redirect 무한 루프 방지

        return try {
            val headers = HttpHeaders().apply {
                add(HttpHeaders.USER_AGENT, "Mozilla/5.0 (compatible; RSS Reader)")
                add(
                    HttpHeaders.ACCEPT,
                    "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8"
                )
                add(HttpHeaders.ACCEPT_ENCODING, "identity") // gzip 금지
            }

            val response = restTemplate.exchange(
                rssUrl,
                HttpMethod.GET,
                HttpEntity<Void>(headers),
                ByteArray::class.java
            )

            // redirect 직접 처리
            if (response.statusCode.is3xxRedirection) {
                val location = response.headers.location?.toString() ?: return emptyList()

                // 🔥 https → http downgrade 보정
                val fixedUrl = location.replaceFirst("http://", "https://")

                return collectFromRss(fixedUrl, depth + 1)
            }

            val bytes = response.body ?: return emptyList()

            // Rome 파싱
            ByteArrayInputStream(bytes).use { inputStream ->
                val feed = SyndFeedInput().build(
                    InputSource(InputStreamReader(inputStream, Charsets.UTF_8))
                )
                feed.entries
                    .sortedByDescending { it.resolveDate() }
                    .take(5)
            }

        } catch (e: Exception) {
            logger.error("RSS 수집 실패: {}", rssUrl, e)
            emptyList()
        }
    }

    private fun SyndEntry.resolveDate(): Instant =
        listOfNotNull(
            this.updatedDate,
            this.publishedDate
        ).maxOfOrNull { it.toInstant() }
            ?: Instant.EPOCH

    private fun crawlAndSaveFromRss(entry: SyndEntry, blogId: Long) {
        val postUrl = entry.link!!

        val title =
            entry.title?.trim()
                ?: getHtmlDocument(postUrl)
                    ?.let { blogExtractor.extractTitle(it) }

        val rssContent =
            entry.contents.firstOrNull()?.value
                ?: entry.description?.value

        val content =
            rssContent
                ?.let { Jsoup.parse(it).text() }
                ?.takeIf { it.length > 100 }
                ?.let { blogExtractor.cleanTextForLLM(it) }
                ?: run {
                    val document = getHtmlDocument(postUrl) ?: return
                    blogExtractor.extractContent(document)
                }

        if (ObjectUtils.isEmpty(title) || ObjectUtils.isEmpty(content)) {
            logger.warn(
                "RSS 게시글 처리 skipped: 제목 또는 본문이 비어 있음 - postUrl={}",
                postUrl
            )
            return
        }

        val summaryResult = summarize(content, postUrl)

        savePost(
            blogId = blogId,
            postUrl = postUrl,
            title = title ?: "",
            content = content,
            summary = summaryResult.summary,
            durationMs = summaryResult.durationMs
        )
    }

    /* =========================
       공통 저장 / 요약
     ========================= */

    private fun summarize(content: String, postUrl: String): SummaryResult {
        val startTime = System.nanoTime()
        val summary = summaryService.summarize(content)
        val endTime = System.nanoTime()

        val durationMs = (endTime - startTime) / 1_000_000
        val minutes = durationMs / 60_000
        val seconds = (durationMs % 60_000) / 1_000

        logger.info(
            "요약 완료 (소요 시간: {}분 {}초) - postUrl={}",
            minutes,
            seconds,
            postUrl
        )

        return SummaryResult(summary, durationMs)
    }

    private fun savePost(
        blogId: Long,
        postUrl: String,
        title: String,
        content: String,
        summary: String,
        durationMs: Long
    ) {
        val post = Post().apply {
            this.blogId = blogId
            this.postUrl = postUrl
            this.title = title
            this.content = content
            this.summarizedContent = summary
            this.summarizedDurationMs = durationMs
        }

        postRepository.insertPost(post)

        blogSlackBotService.send(
            title = title,
            summaryText = summary,
            postUrl = postUrl
        )

        logger.info("게시글 저장 완료: {}", postUrl)
    }

    /* =========================
       HTML 유틸
     ========================= */

    private fun getHtmlDocument(url: String): Document? {
        return try {
            Jsoup.connect(url)
                .userAgent("Mozilla/5.0")
                .timeout(5_000)
                .get()
        } catch (e: Exception) {
            logger.error("HTML fetch failed: {}", url, e)
            null
        }
    }

    private fun extractPostUrlsBySource(
        document: Document,
        blogUrl: String
    ): List<String> =
        document.select("a[href]")
            .asSequence()
            .mapNotNull { el ->
                val href = el.attr("href")
                when {
                    href.startsWith("http") -> href
                    href.startsWith("/") -> blogUrl.removeSuffix("/") + href
                    else -> null
                }
            }
            .filter { url -> isValidPostUrl(url, blogUrl) }
            .distinct()
            .take(5)
            .toList()

    private fun isValidPostUrl(url: String, blogUrl: String): Boolean {
        val blogHost = URI(blogUrl).host ?: return false
        val urlHost = URI(url).host ?: return false

        return blogHost == urlHost && url.contains("/post/")
    }
}

/* =========================
   보조 DTO
 ========================= */

data class SummaryResult(
    val summary: String,
    val durationMs: Long
)

