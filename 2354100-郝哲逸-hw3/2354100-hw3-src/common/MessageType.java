package common;

/**
 * 消息类型枚举
 */
public enum MessageType {
    JOIN_REQUEST,      // 加入请求
    JOIN_RESPONSE,     // 加入响应
    HEARTBEAT,         // 心跳
    GOSSIP,            // Gossip传播
    LEAVE_NOTICE,      // 主动离开通知
    SUSPECT_NOTICE,    // 怀疑节点失效
    CONFIRM_DEAD,      // 确认节点死亡
    MEMBERSHIP_LIST    // 成员列表信息
}