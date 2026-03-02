package com.vgt.bloblo.blog.service

import com.slack.api.Slack
import com.slack.api.methods.SlackApiException
import com.slack.api.methods.request.views.ViewsOpenRequest
import com.slack.api.model.kotlin_extension.view.blocks
import com.slack.api.model.view.View
import com.slack.api.model.view.Views.*
import com.vgt.bloblo.blog.property.SlackProperties
import com.vgt.bloblo.blog.repository.BlogRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.io.IOException


@Service
class BlogModalService(
    private val slackProperties: SlackProperties,
    private val blogRepository: BlogRepository) {


    private val logger = LoggerFactory.getLogger(this::class.java)
    private val slack = Slack.getInstance()
    private val botToken = slackProperties.botToken;

    /**
     * /구독 명령어 호출 시 모달 열기
     */
    fun openSubscribeModal(triggerId: String) {
        val modalView: View = view { thisView ->
            thisView
                .callbackId("subscribe_blog_modal")
                .type("modal")
                .title(viewTitle { it.type("plain_text").text("블로그 구독") })
                .submit(viewSubmit { it.type("plain_text").text("등록") })
                .close(viewClose { it.type("plain_text").text("닫기") })
                .blocks {
                    input {
                        blockId("name_block")
                        label("블로그 이름")
                        plainTextInput { actionId("name_input") }
                    }
                    input {
                        blockId("url_block")
                        label("블로그 URL")
                        plainTextInput { actionId("url_input") }
                    }
                }
        }

        try {
            slack.methods(botToken).viewsOpen(
                ViewsOpenRequest.builder()
                    .triggerId(triggerId)
                    .view(modalView)
                    .build()
            )
        } catch (e: IOException) {
            logger.error("Something went wrong", e)
        } catch (e: SlackApiException) {
            logger.error("SlackAPi went wrong", e)
        }
    }

    /**
     * 블로그 목록 모달
     */
    fun openUnsubscribeModal(triggerId: String) {
        val blogs = blogRepository.findAll()

        if (blogs.isEmpty()) {
            logger.info("등록된 블로그 없음")
            return
        }

        val modalView: View = view { thisView ->
            thisView
                .callbackId("unsubscribe_blog_modal")
                .type("modal")
                .title(viewTitle { it.type("plain_text").text("블로그 구독 취소") })
                .submit(viewSubmit { it.type("plain_text").text("취소") })
                .close(viewClose { it.type("plain_text").text("닫기") })
                .blocks {

                    input {
                        blockId("blog_select_block")
                        label("취소할 블로그 선택")

                        staticSelect {
                            actionId("blog_select_action")
                            placeholder("블로그를 선택하세요")

                            options {
                                blogs.forEach { blog ->
                                    option {
                                        text(
                                            "plain_text",
                                            blog.name ?: "없음"
                                        )
                                        value(blog.id?.toString() ?: "")
                                    }
                                }
                            }
                        }

                    }
                }
        }

        try {
            slack.methods(botToken).viewsOpen(
                ViewsOpenRequest.builder()
                    .triggerId(triggerId)
                    .view(modalView)
                    .build()
            )
        } catch (e: IOException) {
            logger.error("Something went wrong", e)
        } catch (e: SlackApiException) {
            logger.error("SlackApi went wrong", e)
        }
    }

    fun sendEphemeralMessage(responseUrl: String, message: String) {
        val payload = """
            {
              "response_type": "ephemeral",
              "text": "$message"
            }
            """.trimIndent()

        Slack.getInstance().send(responseUrl, payload)
    }


    /**
     * 모달 제출 후 모달 안에서 메시지 표시 (response_action: update)
     * 등록/취소 성공 메시지용
     */
    fun buildModalUpdateMessage(title: String, message: String): String {
        return """
        {
          "response_action": "update",
          "view": {
            "type": "modal",
            "title": {
              "type": "plain_text",
              "text": "$title"
            },
            "close": {
              "type": "plain_text",
              "text": "닫기"
            },
            "blocks": [
              {
                "type": "section",
                "text": {
                  "type": "mrkdwn",
                  "text": "$message"
                }
              }
            ]
          }
        }
        """.trimIndent()
    }

}

