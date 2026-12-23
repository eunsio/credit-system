package cn.in12.community.controller;

import cn.in12.common.Result;
import cn.in12.common.context.LoginUser;
import cn.in12.common.exception.BizException;
import cn.in12.common.web.AuthGuard;
import cn.in12.community.entity.CommunityPost;
import cn.in12.community.entity.PostReply;
import cn.in12.community.service.CommunityPostService;
import cn.in12.community.service.PostReplyService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "技术求助社区管理")
@RestController
@RequestMapping("/community")
public class CommunityController {

    private static final int POST_TYPE_HELP = 0;
    private static final int POST_TYPE_NOTICE = 1;

    @Autowired
    private CommunityPostService communityPostService;

    @Autowired
    private PostReplyService postReplyService;

    /**
     * 发布求助/公告：发布人身份取自登录态；官方公告仅管理员可发。
     */
    @Operation(summary = "发布求助/公告信息 (学生/管理员)")
    @PostMapping("/post")
    public Result<String> createPost(@RequestBody CommunityPost post) {
        LoginUser current = AuthGuard.requireLogin();
        if (post.getTitle() == null || post.getTitle().isBlank()) {
            throw new BizException(400, "标题不能为空");
        }
        if (post.getContent() == null || post.getContent().isBlank()) {
            throw new BizException(400, "内容不能为空");
        }
        if (post.getTitle().length() > 100) {
            throw new BizException(400, "标题最多 100 个字符");
        }
        int postType = post.getPostType() == null ? POST_TYPE_HELP : post.getPostType();
        if (postType != POST_TYPE_HELP && postType != POST_TYPE_NOTICE) {
            throw new BizException(400, "非法的信息类型");
        }
        if (postType == POST_TYPE_NOTICE && !current.isAdmin()) {
            throw BizException.forbidden("仅管理员可发布官方公告");
        }

        CommunityPost entity = new CommunityPost();
        entity.setUserId(current.userId());
        entity.setTitle(post.getTitle().trim());
        entity.setContent(post.getContent());
        entity.setPostType(postType);

        boolean success = communityPostService.save(entity);
        return success ? Result.success("发布成功") : Result.error("发布失败");
    }

    @Operation(summary = "查看所有求助/公告信息")
    @GetMapping("/list")
    public Result<Page<CommunityPost>> list(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "postType", required = false) Integer postType) {
        AuthGuard.requireLogin();
        var wrapper = communityPostService.lambdaQuery()
                .orderByDesc(CommunityPost::getCreateTime);
        if (postType != null) {
            wrapper.eq(CommunityPost::getPostType, postType);
        }
        int safeSize = Math.max(1, Math.min(size, 100));
        int safePage = Math.max(page, 1);
        return Result.success(wrapper.page(new Page<>(safePage, safeSize)));
    }

    @Operation(summary = "删除信息 (管理员/作者本人)")
    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable("id") Long id) {
        LoginUser current = AuthGuard.requireLogin();
        CommunityPost exist = communityPostService.getById(id);
        if (exist == null) {
            throw BizException.notFound("帖子不存在");
        }
        if (!current.isAdmin() && !current.userId().equals(exist.getUserId())) {
            throw BizException.forbidden("无权删除他人帖子");
        }
        boolean success = communityPostService.removeById(id);
        return success ? Result.success("删除成功") : Result.error("删除失败");
    }

    @Operation(summary = "查看某用户发布的所有帖子 (本人/管理员)")
    @GetMapping("/my-posts/{userId}")
    public Result<List<CommunityPost>> getMyPosts(@PathVariable("userId") Long userId) {
        AuthGuard.requireSelfOrAdmin(userId);
        List<CommunityPost> posts = communityPostService.lambdaQuery()
                .eq(CommunityPost::getUserId, userId)
                .orderByDesc(CommunityPost::getCreateTime)
                .list();
        return Result.success(posts);
    }

    @Operation(summary = "编辑帖子 (作者本人/管理员)")
    @PutMapping("/update")
    public Result<String> updatePost(@RequestBody CommunityPost post) {
        LoginUser current = AuthGuard.requireLogin();
        if (post.getId() == null) {
            throw new BizException(400, "帖子ID不能为空");
        }
        CommunityPost exist = communityPostService.getById(post.getId());
        if (exist == null) {
            throw BizException.notFound("帖子不存在");
        }
        if (!current.isAdmin() && !current.userId().equals(exist.getUserId())) {
            throw BizException.forbidden("无权修改他人帖子");
        }
        if (post.getTitle() != null) {
            if (post.getTitle().isBlank() || post.getTitle().length() > 100) {
                throw new BizException(400, "标题长度需在 1~100 个字符之间");
            }
            exist.setTitle(post.getTitle().trim());
        }
        if (post.getContent() != null) {
            if (post.getContent().isBlank()) {
                throw new BizException(400, "内容不能为空");
            }
            exist.setContent(post.getContent());
        }
        if (post.getPostType() != null && current.isAdmin()) {
            if (post.getPostType() != POST_TYPE_HELP && post.getPostType() != POST_TYPE_NOTICE) {
                throw new BizException(400, "非法的信息类型");
            }
            exist.setPostType(post.getPostType());
        }
        boolean success = communityPostService.updateById(exist);
        return success ? Result.success("修改成功") : Result.error("修改失败");
    }

    @Operation(summary = "查看信息详情")
    @GetMapping("/{id}")
    public Result<CommunityPost> getById(@PathVariable("id") Long id) {
        AuthGuard.requireLogin();
        return Result.success(communityPostService.getById(id));
    }

    // ========== 回复相关接口 ==========

    @Operation(summary = "回复帖子（学生/管理员）")
    @PostMapping("/reply")
    public Result<String> reply(@RequestBody PostReply reply) {
        LoginUser current = AuthGuard.requireLogin();
        if (reply.getPostId() == null) {
            throw new BizException(400, "帖子ID不能为空");
        }
        if (reply.getContent() == null || reply.getContent().isBlank()) {
            throw new BizException(400, "回复内容不能为空");
        }
        CommunityPost post = communityPostService.getById(reply.getPostId());
        if (post == null) {
            throw BizException.notFound("帖子不存在");
        }

        PostReply entity = new PostReply();
        entity.setPostId(reply.getPostId());
        entity.setUserId(current.userId());
        entity.setNickname(current.username());
        entity.setContent(reply.getContent().trim());

        boolean success = postReplyService.save(entity);
        return success ? Result.success("回复成功") : Result.error("回复失败");
    }

    @Operation(summary = "获取帖子的所有回复")
    @GetMapping("/replies/{postId}")
    public Result<List<PostReply>> getReplies(@PathVariable("postId") Long postId) {
        AuthGuard.requireLogin();
        List<PostReply> replies = postReplyService.lambdaQuery()
                .eq(PostReply::getPostId, postId)
                .orderByAsc(PostReply::getCreateTime)
                .list();
        return Result.success(replies);
    }

    @Operation(summary = "删除回复 (管理员/回复人本人)")
    @DeleteMapping("/reply/{id}")
    public Result<String> deleteReply(@PathVariable("id") Long id) {
        LoginUser current = AuthGuard.requireLogin();
        PostReply exist = postReplyService.getById(id);
        if (exist == null) {
            throw BizException.notFound("回复不存在");
        }
        if (!current.isAdmin() && !current.userId().equals(exist.getUserId())) {
            throw BizException.forbidden("无权删除他人回复");
        }
        boolean success = postReplyService.removeById(id);
        return success ? Result.success("删除成功") : Result.error("删除失败");
    }
}
