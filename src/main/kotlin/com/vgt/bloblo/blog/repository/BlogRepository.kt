package com.vgt.bloblo.blog.repository

import com.vgt.bloblo.blog.constants.BlogSourceType
import com.vgt.jooq.tables.pojos.Blog
import com.vgt.jooq.tables.references.BLOG
import org.jooq.DSLContext
import org.springframework.stereotype.Repository

/**
 * 블로그 레포지토리
 *
 * @author 박준수
 */
@Repository
class BlogRepository(
    private val dsl: DSLContext
) {

    // 이름이나 URL 중복 체크
    fun existsByNameOrUrl(name: String, url: String): Boolean {
        return dsl.fetchExists(
            dsl.selectFrom(BLOG)
                .where(
                    BLOG.NAME.eq(name)
                        .or(BLOG.URL.eq(url))
                )
        )
    }

    /**
     * 블로그 등록
     */
    fun insertBlog(name: String, url: String, rssUrl: String?, sourceType: BlogSourceType): Blog {
        return dsl.insertInto(BLOG)
            .set(BLOG.NAME, name)
            .set(BLOG.URL, url)
            .set(BLOG.RSS_URL, rssUrl)
            .set(BLOG.SOURCE_TYPE, sourceType.name)
            .returning()
            .fetchOne()!!
            .into(Blog::class.java)
    }

    /**
     * 블로그 목록 조회
     */
    fun findAll(): List<Blog> {
        return dsl.selectFrom(BLOG)
            .where(
                BLOG.IS_DELETED.eq(false)
            )
            .fetchInto(Blog::class.java)
    }

    /**
     * 블로그 단건 조회
     */
    fun findById(blogId: Long): Blog? {
        return dsl.selectFrom(BLOG)
            .where(BLOG.ID.eq(blogId))
            .fetchOneInto(Blog::class.java)
    }

    /**
     * 블로그 소프트 딜리트
     */
    fun deleteBlog(blogId: Long): Int {
        return dsl.update(BLOG)
            .set(BLOG.IS_DELETED, true)
            .where(BLOG.ID.eq(blogId))
            .execute() // 변경된 행 수 반환
    }
}
