package common;

import java.io.Serializable;
import java.util.List;

/**
 * 消息类，用于节点间通信
 */
public class Message implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private MessageType type;        // 消息类型
    private String senderId;         // 发送节点ID
    private long timestamp;          // 时间戳
    private Object data;             // 负载数据
    private long incarnation;        // 发送者版本号
    
    public Message() {}
    
    public Message(MessageType type, String senderId, Object data) {
        this.type = type;
        this.senderId = senderId;
        this.data = data;
        this.timestamp = System.currentTimeMillis();
        this.incarnation = System.currentTimeMillis();
    }
    
    // Getters and Setters
    public MessageType getType() {
        return type;
    }
    
    public void setType(MessageType type) {
        this.type = type;
    }
    
    public String getSenderId() {
        return senderId;
    }
    
    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
    
    public Object getData() {
        return data;
    }
    
    public void setData(Object data) {
        this.data = data;
    }
    
    public long getIncarnation() {
        return incarnation;
    }
    
    public void setIncarnation(long incarnation) {
        this.incarnation = incarnation;
    }
    
    @Override
    public String toString() {
        return "Message{" +
                "type=" + type +
                ", senderId='" + senderId + '\'' +
                ", timestamp=" + timestamp +
                ", data=" + data +
                ", incarnation=" + incarnation +
                '}';
    }
}