package com.vgt.bloblo.blog.constants

enum class BlogSourceType {
    RSS,
    HTML;

    fun description(): String =
        when (this) {
            RSS -> "📡 RSS 피드를 감지해서 자동 수집 방식으로 등록했어요!"
            HTML -> "🌐 RSS가 없어 HTML 크롤링 방식으로 등록했어요."
        }

    companion object {
        fun from(sourceType: String?): BlogSourceType =
            sourceType
                ?.uppercase()
                ?.let { valueOf(it) }
                ?: HTML

        fun fromRssUrl(rssUrl: String?): BlogSourceType =
            if (rssUrl.isNullOrBlank()) HTML else RSS
    }
}