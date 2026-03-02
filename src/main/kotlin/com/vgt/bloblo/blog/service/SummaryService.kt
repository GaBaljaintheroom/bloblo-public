package com.vgt.bloblo.blog.service

/**
 * 요약 비즈니스 인터페이스
 *
 * @author 박준수
 * 
 */
interface SummaryService {
    fun summarize(content: String): String
}
