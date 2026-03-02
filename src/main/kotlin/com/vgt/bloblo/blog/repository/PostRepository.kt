package com.vgt.bloblo.blog.repository

import com.vgt.jooq.tables.pojos.Post
import com.vgt.jooq.tables.references.POST
import org.jooq.DSLContext
import org.springframework.stereotype.Repository

/**
 * POST 레포지토리
 *
 * @author 박준수
 * 
 */
@Repository
class PostRepository(
    private var dsl: DSLContext
) {
    // Post 존재하는지 확인
    fun existsByPostUrl(postUrl: String): Boolean {
        return dsl.fetchExists(
            dsl.selectFrom(POST)
                .where(
                    POST.POST_URL.eq(postUrl)
                )
        )
    }

    fun insertPost(post: Post) {
        dsl.insertInto(POST)
            .set(dsl.newRecord(POST, post))
            .execute()
    }
}
