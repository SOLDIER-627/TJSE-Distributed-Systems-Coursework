package common;

import java.io.Serializable;

/**
 * 组成员信息类
 */
public class MemberInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String nodeId;           // 节点唯一标识
    private String ip;               // IP地址
    private int port;                // 端口号
    private long timestamp;          // 最后活动时间戳
    private MemberStatus status;     // 状态: ALIVE, SUSPECTED, DEAD, LEFT
    private long incarnation;        // 版本号（用于解决冲突）
    
    public MemberInfo() {}
    
    public MemberInfo(String nodeId, String ip, int port) {
        this.nodeId = nodeId;
        this.ip = ip;
        this.port = port;
        this.timestamp = System.currentTimeMillis();
        this.status = MemberStatus.ALIVE;
        this.incarnation = System.currentTimeMillis();
    }
    
    // Getters and Setters
    public String getNodeId() {
        return nodeId;
    }
    
    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }
    
    public String getIp() {
        return ip;
    }
    
    public void setIp(String ip) {
        this.ip = ip;
    }
    
    public int getPort() {
        return port;
    }
    
    public void setPort(int port) {
        this.port = port;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
    
    public MemberStatus getStatus() {
        return status;
    }
    
    public void setStatus(MemberStatus status) {
        this.status = status;
    }
    
    public long getIncarnation() {
        return incarnation;
    }
    
    public void setIncarnation(long incarnation) {
        this.incarnation = incarnation;
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        MemberInfo that = (MemberInfo) obj;
        return nodeId != null ? nodeId.equals(that.nodeId) : that.nodeId == null;
    }
    
    @Override
    public int hashCode() {
        return nodeId != null ? nodeId.hashCode() : 0;
    }
    
    @Override
    public String toString() {
        return "MemberInfo{" +
                "nodeId='" + nodeId + '\'' +
                ", ip='" + ip + '\'' +
                ", port=" + port +
                ", timestamp=" + timestamp +
                ", status=" + status +
                ", incarnation=" + incarnation +
                '}';
    }
}