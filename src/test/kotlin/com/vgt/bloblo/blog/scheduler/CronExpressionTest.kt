package com.vgt.bloblo.blog.scheduler

import org.springframework.scheduling.support.CronExpression
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test

class CronExpressionTest {

    private val zone = ZoneId.of("Asia/Seoul")

    @Test
    fun `매일 07,12,18,22시 cron 테스트`() {
        val cron = CronExpression.parse("0 5 7,12,18,22 * * *")

        // 기준 시각 (앱이 살아 있는 시점이라고 가정)
        var now = ZonedDateTime.of(
            2026, 3, 3,
            23, 5, 0, 0,
            zone
        )

        println("기준 시각: $now")

        repeat(5) {
            val next = cron.next(now)
            println("다음 실행 시각: $next")
            now = next!!
        }
    }
}