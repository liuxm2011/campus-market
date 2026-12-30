package com.campusmarket.app.module.message;

import com.campusmarket.app.web.auth.AuthPrincipal;
import com.campusmarket.app.web.auth.CurrentUser;
import com.campusmarket.common.api.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 私密留言接口（v1.5，API-M10~M12）。
 *
 * <p>全需登录。数据边界在 {@link ProductMessageService}：thread 只返回
 * 「我是接收方或发送方」的消息，第三方拿不到。
 */
@Tag(name = "私密留言", description = "商品详情页买家-卖家双方可见留言（thread/send/reply）")
@RestController
public class ProductMessageController {

    private final ProductMessageService productMessageService;

    public ProductMessageController(ProductMessageService productMessageService) {
        this.productMessageService = productMessageService;
    }

    /** 留言请求体；{@code @Size} 与 Service 内 trim 后 2-200 字口径一致 */
    public record MessageRequest(
            @NotBlank(message = "留言内容不能为空")
            @Size(min = 2, max = 200, message = "留言内容 2-200 字")
            String content) {
    }

    @Operation(summary = "留言会话列表", description = "按对端分组；卖家=多个买家，买家=与卖家单会话")
    @GetMapping("/products/{id}/messages/sessions")
    public Result<MessageVO.SessionList> sessions(@CurrentUser AuthPrincipal principal,
                                                  @PathVariable Long id,
                                                  @RequestParam(required = false) String focusMsgId) {
        return Result.ok(productMessageService.sessions(principal.uid(), id, focusMsgId));
    }

    @Operation(summary = "留言线程", description = "与该对端双方往来留言（时间正序）；afterId 传上次最后一条 id 只返回新增（实时轮询增量）")
    @GetMapping("/products/{id}/messages")
    public Result<MessageVO.ProductThread> thread(@CurrentUser AuthPrincipal principal,
                                                  @PathVariable Long id,
                                                  @RequestParam Long peerId,
                                                  @RequestParam(required = false) Long afterId) {
        return Result.ok(productMessageService.thread(principal.uid(), id, peerId, afterId));
    }

    @Operation(summary = "发送留言", description = "买家给卖家留言；仅商品在售时可发")
    @PostMapping("/products/{id}/messages")
    public Result<MessageVO.ProductItem> send(@CurrentUser AuthPrincipal principal,
                                              @PathVariable Long id,
                                              @Valid @RequestBody MessageRequest body) {
        return Result.ok(productMessageService.send(principal.uid(), id, body.content()));
    }

    @Operation(summary = "回复留言", description = "卖家回复买家留言；仅接收方可回复")
    @PostMapping("/messages/{id}/reply")
    public Result<MessageVO.ProductItem> reply(@CurrentUser AuthPrincipal principal,
                                               @PathVariable Long id,
                                               @Valid @RequestBody MessageRequest body) {
        return Result.ok(productMessageService.reply(principal.uid(), id, body.content()));
    }
}
