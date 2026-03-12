package com.vgt.bloblo.blog.util

import com.rometools.rome.io.SyndFeedInput
import org.jsoup.Jsoup
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.net.URI

@Component
class RssDetector(
    private val restClient: RestClient
) {

    /**
     * 블로그 URL로부터 RSS URL 감지
     */
    fun detect(blogUrl: String): String? {

        detectCustomFeed(blogUrl)?.let { return it }

        // HTML에서 <link rel="alternate"> 탐색
        detectFromHtml(blogUrl)?.let { return it }

        // li 구조에서 RSS URL 탐색
        detectRssFromLi(blogUrl)?.let { return it }

        // 관례적인 RSS URL fallback
        return detectByConvention(blogUrl)
    }

    private fun detectCustomFeed(blogUrl: String): String? {
        val uri = URI(blogUrl)

        if (uri.host.contains("medium.com")) {
            val path = uri.path.removePrefix("/")
            return "https://medium.com/feed/$path"
        }

        return null;
    }

    /**
     * HTML 문서에서 RSS / Atom link 탐지
     */
    private fun detectFromHtml(blogUrl: String): String? {
        return try {
            val html = restClient.get()
                .uri(blogUrl)
                .header("User-Agent", "Mozilla/5.0")
                .retrieve()
                .body(String::class.java)
                ?: return null

            val document = Jsoup.parse(html, blogUrl)

            document.select("link[rel=alternate]")
                .firstNotNullOfOrNull { element ->
                    val type = element.attr("type")
                    val href = element.attr("abs:href")

                    if (
                        type.contains("rss", ignoreCase = true) ||
                        type.contains("atom", ignoreCase = true)
                    ) {
                        href.ifBlank { null }
                    } else null
                }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * <li> 태그 안의 <a href> URL
     */
    private fun detectRssFromLi(blogUrl: String): String? {
        return try {
            val html = restClient.get()
                .uri(blogUrl)
                .retrieve()
                .body(String::class.java)
                ?: return null

            val document = Jsoup.parse(html, blogUrl)

            document.select(
                "li.rss a[href], li[classname=rss] a[href]"
            )
                .firstOrNull()
                ?.attr("abs:href")
        } catch (e: Exception) {
            null
        }
    }


    /**
     * /rss, /feed 같은 관례적인 RSS URL 검사
     */
    private fun detectByConvention(blogUrl: String): String? {
        val base = blogUrl.removeSuffix("/")

        val candidates = listOf(
            "$base/rss",
            "$base/rss.xml",
            "$base/feed",
            "$base/atom.xml"
        )

        return candidates.firstOrNull { isValidRss(it) }
    }

    /**
     * 실제 RSS 파싱 가능 여부 검증
     */
    private fun isValidRss(rssUrl: String): Boolean {
        return try {
            val bytes = restClient.get()
                .uri(rssUrl)
                .retrieve()
                .body(ByteArray::class.java)
                ?: return false

            ByteArrayInputStream(bytes).use { inputStream ->
                val reader = InputStreamReader(inputStream, Charsets.UTF_8)
                val inputSource = InputSource(reader)

                SyndFeedInput().build(inputSource)
            }

            true
        } catch (e: Exception) {
            false
        }
    }

}
