-- V1：基线表结构（与 deploy/sql/init.sql 保持一致，使用 IF NOT EXISTS 兼容已由 init.sql 初始化的库）

CREATE TABLE IF NOT EXISTS `sys_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username` VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名/学号/工号',
    `password` VARCHAR(100) NOT NULL COMMENT '密码',
    `nickname` VARCHAR(50) DEFAULT NULL COMMENT '昵称',
    `avatar` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '绑定手机号',
    `role` VARCHAR(20) NOT NULL COMMENT '角色: STUDENT, ADMIN, INSTRUCTOR',
    `bio` TEXT DEFAULT NULL COMMENT '简介 (主要用于教师)',
    `contact_info` VARCHAR(255) DEFAULT NULL COMMENT '联系方式 (主要用于教师)',
    `status` TINYINT DEFAULT 1 COMMENT '状态: 1-正常, 0-禁用',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户基础表';

CREATE TABLE IF NOT EXISTS `sys_competition` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `title` VARCHAR(100) NOT NULL COMMENT '比赛名称',
    `content` TEXT COMMENT '比赛详情介绍',
    `start_time` DATETIME COMMENT '开始报名时间',
    `end_time` DATETIME COMMENT '截止日期',
    `registration_url` VARCHAR(255) COMMENT '报名系统跳转链接',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='比赛信息表';

CREATE TABLE IF NOT EXISTS `sys_credit_apply` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '申请学生ID',
    `award_title` VARCHAR(100) NOT NULL COMMENT '获奖名称/项目名称（同一学年不可重复申领同一奖项）',
    `image_url` TEXT NOT NULL COMMENT '获奖证明照片/文件链接（多图逗号分隔）',
    `credit_score` DECIMAL(5,2) DEFAULT 0.00 COMMENT '申请学分分值',
    `status` TINYINT DEFAULT 0 COMMENT '审核状态: 0-待审核, 1-已批准, 2-已驳回',
    `audit_remark` VARCHAR(255) DEFAULT NULL COMMENT '审批备注/驳回原因',
    `audit_time` DATETIME DEFAULT NULL COMMENT '审批时间',
    `auditor_id` BIGINT DEFAULT NULL COMMENT '审批人ID',
    `academic_year` VARCHAR(20) DEFAULT NULL COMMENT '所属学年 (用于获奖统计)',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_status` (`status`),
    UNIQUE KEY `uk_user_award_year` (`user_id`, `award_title`, `academic_year`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='创新学分申领记录表';

CREATE TABLE IF NOT EXISTS `sys_community_post` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '发布人ID',
    `title` VARCHAR(100) NOT NULL COMMENT '标题',
    `content` TEXT NOT NULL COMMENT '详情内容',
    `post_type` TINYINT NOT NULL DEFAULT 0 COMMENT '信息类型: 0-技术求助, 1-官方支持公告',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技术社区信息表';

CREATE TABLE IF NOT EXISTS `sys_post_reply` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `post_id` BIGINT NOT NULL COMMENT '帖子ID',
    `user_id` BIGINT NOT NULL COMMENT '回复人ID',
    `nickname` VARCHAR(50) DEFAULT NULL COMMENT '回复人昵称',
    `content` TEXT NOT NULL COMMENT '回复内容',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_post_id` (`post_id`),
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子回复表';
