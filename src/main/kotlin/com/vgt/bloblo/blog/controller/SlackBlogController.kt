package com.vgt.bloblo.blog.controller

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.vgt.bloblo.blog.dto.BlogRegisterReq
import com.vgt.bloblo.blog.service.BlogModalService
import com.vgt.bloblo.blog.service.BlogService
import com.vgt.bloblo.blog.constants.BlogSourceType
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * 블로그 컨트롤러
 *
 * @author 박준수
 * 
 */
@RestController
@RequestMapping("/slack/blog")
class SlackBlogController(
    private var blogService: BlogService,
    private var blogModalService: BlogModalService
) {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val gson = Gson()

    @PostMapping("/subscribe")
    fun subscribeCommand(@RequestParam("trigger_id") triggerId: String,
                         @RequestParam("response_url") responseUrl: String): ResponseEntity<Void> {
        return try {
            blogModalService.openSubscribeModal(triggerId)
            ResponseEntity.ok().build()
        } catch (e: Exception) {
            // 로그 남기기
            logger.error("Slack subscribeCommand 실패", e)

            // 사용자에게 에러 메시지 보내기
            blogModalService.sendEphemeralMessage(responseUrl, "모달을 여는 중 오류가 발생했습니다.")

            ResponseEntity.ok().build()
        }
    }

    @PostMapping("/unsubscribe")
    fun unsubscribeCommand(@RequestParam("trigger_id") triggerId: String,
                         @RequestParam("response_url") responseUrl: String): ResponseEntity<Void> {
        return try {
            blogModalService.openUnsubscribeModal(triggerId)
            ResponseEntity.ok().build()
        } catch (e: Exception) {
            // 로그 남기기
            logger.error("Slack subscribeCommand 실패", e)

            // 사용자에게 에러 메시지 보내기
            blogModalService.sendEphemeralMessage(responseUrl, "모달을 여는 중 오류가 발생했습니다.")

            ResponseEntity.ok().build()
        }
    }



    @PostMapping("/interactions")
    fun handleInteraction(
        @RequestParam("payload") payload: String
    ): ResponseEntity<String> {

        val data = gson.fromJson(payload, JsonObject::class.java)
        val type = data["type"].asString

        // 모달 제출일 때만 처리
        if (type == "view_submission") {

            val view = data["view"].asJsonObject
            val callbackId = view["callback_id"].asString
            val values = view["state"].asJsonObject["values"].asJsonObject

            // ===========================
            // 구독 모달 처리
            // ===========================
            if (callbackId == "subscribe_blog_modal") {

                val name = values["name_block"].asJsonObject["name_input"].asJsonObject["value"].asString
                val url = values["url_block"].asJsonObject["url_input"].asJsonObject["value"].asString

                val errors = mutableMapOf<String, String>()

                if (name.isBlank()) errors["name_block"] = "블로그 이름을 입력해주세요."
                if (url.isBlank()) errors["url_block"] = "블로그 URL을 입력해주세요."
                else if (!url.startsWith("http")) errors["url_block"] = "올바른 URL 형식이 아닙니다."

                if (errors.isNotEmpty()) {
                    return ResponseEntity.ok(
                        """
                    {
                      "response_action": "errors",
                      "errors": ${gson.toJson(errors)}
                    }
                    """.trimIndent()
                    )
                }

                // 블로그 등록
                return try {
                    val blog = blogService.registerBlog(BlogRegisterReq(name = name, url = url))

                    val sourceMessage = BlogSourceType.from(blog.sourceType).description()

                    val modalMessage = blogModalService.buildModalUpdateMessage(
                        title = "블로그 등록 완료",
                        message = """
                            ✅ 블로그가 등록되었습니다!
                            
                            • 이름: ${blog.name}
                            • URL: ${blog.url}
                            • RSS URL : ${blog.rssUrl ?: ""}
                            • 수집 방식: ${blog.sourceType}
                            
                            $sourceMessage
                        """.trimIndent()
                    )


                    ResponseEntity.ok(modalMessage)

                } catch (e: IllegalArgumentException) {
                    ResponseEntity.ok(
                        """
                    {
                      "response_action": "errors",
                      "errors": {
                        "name_block": "${e.message}"
                      }
                    }
                    """.trimIndent()
                    )
                }

                // ===========================
                // 구독 취소 모달 처리
                // ===========================
            } else if (callbackId == "unsubscribe_blog_modal") {

                val selectedBlogIdStr = values["blog_select_block"]
                    .asJsonObject["blog_select_action"]
                    .asJsonObject["selected_option"]
                    .asJsonObject["value"]
                    .asString

                return try {
                    val blogId = selectedBlogIdStr.toLong()
                    val blog = blogService.unsubscribeBlog(blogId)

                    // 모달 안에서 메시지 표시
                    val modalMessage = blogModalService.buildModalUpdateMessage(
                        title = "블로그 구독 취소",
                        message = "⚠️ 블로그 구독이 취소되었습니다.\n• 이름: ${blog.name}\n• URL: ${blog.url}"
                    )

                    ResponseEntity.ok(modalMessage)

                } catch (e: Exception) {
                    logger.error("블로그 구독 취소 실패", e)

                    ResponseEntity.ok(
                        """
                    {
                      "response_action": "errors",
                      "errors": {
                        "blog_select_block": "블로그 구독 취소 중 오류가 발생했습니다."
                      }
                    }
                    """.trimIndent()
                    )
                }
            }
        }

        return ResponseEntity.ok("")
    }

}
