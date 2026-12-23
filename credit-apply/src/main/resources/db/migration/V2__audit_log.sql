-- V2：审计日志表（记录申领提交、审批、删除、撤回等关键业务操作）

CREATE TABLE IF NOT EXISTS `sys_audit_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `actor_id` BIGINT DEFAULT NULL COMMENT '操作人ID',
    `actor_name` VARCHAR(50) DEFAULT NULL COMMENT '操作人用户名',
    `actor_role` VARCHAR(20) DEFAULT NULL COMMENT '操作人角色',
    `action` VARCHAR(50) NOT NULL COMMENT '操作类型: APPLY_SUBMIT / APPLY_AUDIT / APPLY_DELETE / APPLY_WITHDRAW',
    `target_type` VARCHAR(50) DEFAULT NULL COMMENT '操作对象类型: CREDIT_APPLY',
    `target_id` BIGINT DEFAULT NULL COMMENT '操作对象ID',
    `detail` VARCHAR(1000) DEFAULT NULL COMMENT '操作详情',
    `client_ip` VARCHAR(64) DEFAULT NULL COMMENT '客户端IP',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    INDEX `idx_audit_actor` (`actor_id`),
    INDEX `idx_audit_target` (`target_type`, `target_id`),
    INDEX `idx_audit_create_time` (`create_time`),
    INDEX `idx_audit_action` (`action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务审计日志表';
