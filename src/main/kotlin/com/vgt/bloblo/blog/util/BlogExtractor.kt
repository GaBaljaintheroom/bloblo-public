package com.vgt.bloblo.blog.util

import org.jsoup.nodes.Document

/**
 * html 문서 추출
 *
 * @author 박준수
 * 
 */
interface BlogExtractor {
    fun extractContent(document: Document): String
    fun extractTitle(document: Document): String
    fun cleanTextForLLM(text: String): String
}
