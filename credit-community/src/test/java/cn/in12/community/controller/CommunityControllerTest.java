package cn.in12.community.controller;

import cn.in12.common.context.LoginUser;
import cn.in12.common.context.LoginUserHolder;
import cn.in12.common.exception.BizException;
import cn.in12.community.entity.CommunityPost;
import cn.in12.community.entity.PostReply;
import cn.in12.community.service.CommunityPostService;
import cn.in12.community.service.PostReplyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 社区接口关键规则测试：发布身份取自登录态、公告权限、作者/管理员删除权限、回复校验。
 */
@ExtendWith(MockitoExtension.class)
class CommunityControllerTest {

    @Mock
    private CommunityPostService communityPostService;
    @Mock
    private PostReplyService postReplyService;

    @InjectMocks
    private CommunityController controller;

    @BeforeEach
    void setUp() {
        LoginUserHolder.set(new LoginUser(2L, "student01", "STUDENT"));
    }

    @AfterEach
    void tearDown() {
        LoginUserHolder.clear();
    }

    private CommunityPost post(long id, long userId, int postType) {
        CommunityPost p = new CommunityPost();
        p.setId(id);
        p.setUserId(userId);
        p.setTitle("求助");
        p.setContent("内容");
        p.setPostType(postType);
        return p;
    }

    // ========== 发帖 ==========

    @Test
    void 发帖时发布人取自登录态且类型默认求助() {
        CommunityPost input = new CommunityPost();
        input.setTitle("  矩阵快速幂怎么优化  ");
        input.setContent("求思路");
        input.setUserId(999L);
        when(communityPostService.save(any(CommunityPost.class))).thenReturn(true);

        var result = controller.createPost(input);
        assertEquals(200, result.getCode());

        ArgumentCaptor<CommunityPost> captor = ArgumentCaptor.forClass(CommunityPost.class);
        verify(communityPostService).save(captor.capture());
        CommunityPost saved = captor.getValue();
        assertEquals(2L, saved.getUserId(), "发布人必须以登录态为准");
        assertEquals("矩阵快速幂怎么优化", saved.getTitle());
        assertEquals(0, saved.getPostType());
    }

    @Test
    void 学生不能发布官方公告() {
        CommunityPost input = new CommunityPost();
        input.setTitle("公告");
        input.setContent("内容");
        input.setPostType(1);

        BizException ex = assertThrows(BizException.class, () -> controller.createPost(input));
        assertEquals(403, ex.getCode());
        verify(communityPostService, never()).save(any());
    }

    @Test
    void 管理员可以发布官方公告() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        CommunityPost input = new CommunityPost();
        input.setTitle("系统公告");
        input.setContent("内容");
        input.setPostType(1);
        when(communityPostService.save(any(CommunityPost.class))).thenReturn(true);

        assertEquals(200, controller.createPost(input).getCode());
    }

    @Test
    void 发帖校验标题内容与类型() {
        CommunityPost blankTitle = new CommunityPost();
        blankTitle.setContent("内容");
        assertEquals(400, assertThrows(BizException.class, () -> controller.createPost(blankTitle)).getCode());

        CommunityPost blankContent = new CommunityPost();
        blankContent.setTitle("标题");
        assertEquals(400, assertThrows(BizException.class, () -> controller.createPost(blankContent)).getCode());

        CommunityPost longTitle = new CommunityPost();
        longTitle.setTitle("x".repeat(101));
        longTitle.setContent("内容");
        assertEquals(400, assertThrows(BizException.class, () -> controller.createPost(longTitle)).getCode());

        CommunityPost badType = new CommunityPost();
        badType.setTitle("标题");
        badType.setContent("内容");
        badType.setPostType(9);
        assertEquals(400, assertThrows(BizException.class, () -> controller.createPost(badType)).getCode());
        verify(communityPostService, never()).save(any());
    }

    @Test
    void 未登录不能发帖() {
        LoginUserHolder.clear();
        CommunityPost input = new CommunityPost();
        input.setTitle("标题");
        input.setContent("内容");
        assertEquals(401, assertThrows(BizException.class, () -> controller.createPost(input)).getCode());
    }

    // ========== 删除 ==========

    @Test
    void 学生只能删除自己的帖子() {
        when(communityPostService.getById(10L)).thenReturn(post(10L, 2L, 0));
        when(communityPostService.removeById(10L)).thenReturn(true);
        assertEquals(200, controller.delete(10L).getCode());

        when(communityPostService.getById(11L)).thenReturn(post(11L, 3L, 0));
        BizException ex = assertThrows(BizException.class, () -> controller.delete(11L));
        assertEquals(403, ex.getCode());

        when(communityPostService.getById(12L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.delete(12L)).getCode());
    }

    @Test
    void 管理员可以删除他人帖子() {
        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(communityPostService.getById(10L)).thenReturn(post(10L, 2L, 0));
        when(communityPostService.removeById(10L)).thenReturn(true);

        assertEquals(200, controller.delete(10L).getCode());
        verify(communityPostService).removeById(10L);
    }

    // ========== 编辑 ==========

    @Test
    void 编辑帖子需要ID且帖子存在() {
        CommunityPost noId = new CommunityPost();
        assertEquals(400, assertThrows(BizException.class, () -> controller.updatePost(noId)).getCode());

        CommunityPost missing = post(99L, 2L, 0);
        when(communityPostService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.updatePost(missing)).getCode());
    }

    @Test
    void 学生不能编辑他人帖子且不能更改类型() {
        when(communityPostService.getById(10L)).thenReturn(post(10L, 3L, 0));
        CommunityPost other = post(10L, 3L, 0);
        assertEquals(403, assertThrows(BizException.class, () -> controller.updatePost(other)).getCode());

        when(communityPostService.getById(11L)).thenReturn(post(11L, 2L, 0));
        CommunityPost self = new CommunityPost();
        self.setId(11L);
        self.setPostType(1);
        self.setTitle("新标题");
        when(communityPostService.updateById(any(CommunityPost.class))).thenReturn(true);
        assertEquals(200, controller.updatePost(self).getCode());
        verify(communityPostService).updateById(any(CommunityPost.class));
    }

    @Test
    void 编辑时校验标题与内容不能为空() {
        when(communityPostService.getById(10L)).thenReturn(post(10L, 2L, 0));

        CommunityPost blankTitle = new CommunityPost();
        blankTitle.setId(10L);
        blankTitle.setTitle("  ");
        assertEquals(400, assertThrows(BizException.class, () -> controller.updatePost(blankTitle)).getCode());

        CommunityPost blankContent = new CommunityPost();
        blankContent.setId(10L);
        blankContent.setContent("  ");
        assertEquals(400, assertThrows(BizException.class, () -> controller.updatePost(blankContent)).getCode());
        verify(communityPostService, never()).updateById(any());
    }

    // ========== 我的帖子 ==========

    @Test
    void 学生不能查看他人帖子列表() {
        BizException ex = assertThrows(BizException.class, () -> controller.getMyPosts(99L));
        assertEquals(403, ex.getCode());

        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        @SuppressWarnings("unchecked")
        com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper<CommunityPost> chain =
                mock(com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper.class);
        when(communityPostService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.orderByDesc(org.mockito.ArgumentMatchers.<com.baomidou.mybatisplus.core.toolkit.support.SFunction<CommunityPost, ?>>any())).thenReturn(chain);
        when(chain.list()).thenReturn(java.util.List.of());
        assertDoesNotThrow(() -> controller.getMyPosts(99L));
    }

    // ========== 回复 ==========

    @Test
    void 回复必须指定存在的帖子且内容非空() {
        PostReply noPost = new PostReply();
        noPost.setContent("顶");
        assertEquals(400, assertThrows(BizException.class, () -> controller.reply(noPost)).getCode());

        PostReply blank = new PostReply();
        blank.setPostId(10L);
        blank.setContent("  ");
        assertEquals(400, assertThrows(BizException.class, () -> controller.reply(blank)).getCode());

        PostReply missingPost = new PostReply();
        missingPost.setPostId(99L);
        missingPost.setContent("顶");
        when(communityPostService.getById(99L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.reply(missingPost)).getCode());
        verify(postReplyService, never()).save(any());
    }

    @Test
    void 回复时回复人取自登录态() {
        PostReply input = new PostReply();
        input.setPostId(10L);
        input.setContent("  这样写可以  ");
        input.setUserId(999L);
        when(communityPostService.getById(10L)).thenReturn(post(10L, 3L, 0));
        when(postReplyService.save(any(PostReply.class))).thenReturn(true);

        assertEquals(200, controller.reply(input).getCode());

        ArgumentCaptor<PostReply> captor = ArgumentCaptor.forClass(PostReply.class);
        verify(postReplyService).save(captor.capture());
        PostReply saved = captor.getValue();
        assertEquals(2L, saved.getUserId(), "回复人必须以登录态为准");
        assertEquals("student01", saved.getNickname());
        assertEquals("这样写可以", saved.getContent());
    }

    @Test
    void 删除回复仅限本人或管理员() {
        PostReply exist = new PostReply();
        exist.setId(5L);
        exist.setUserId(3L);
        when(postReplyService.getById(5L)).thenReturn(exist);
        assertEquals(403, assertThrows(BizException.class, () -> controller.deleteReply(5L)).getCode());

        LoginUserHolder.set(new LoginUser(1L, "admin", "ADMIN"));
        when(postReplyService.removeById(5L)).thenReturn(true);
        assertEquals(200, controller.deleteReply(5L).getCode());

        when(postReplyService.getById(6L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> controller.deleteReply(6L)).getCode());
    }
}
