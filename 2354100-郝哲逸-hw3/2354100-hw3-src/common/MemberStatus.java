package common;

/**
 * 成员状态枚举
 */
public enum MemberStatus {
    ALIVE,      // 活跃
    SUSPECTED,  // 怀疑失效
    DEAD,       // 已确认失效
    LEFT        // 主动离开
}