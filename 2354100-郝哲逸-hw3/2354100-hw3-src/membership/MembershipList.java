package membership;

import common.MemberInfo;
import common.MemberStatus;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;

/**
 * 组成员列表类
 */
public class MembershipList {
    private Map<String, MemberInfo> members;  // 所有成员信息
    private String localNodeId;               // 本节点ID
    private long localIncarnation;            // 本节点版本号
    
    public MembershipList(String localNodeId) {
        this.localNodeId = localNodeId;
        this.members = new ConcurrentHashMap<>();
        this.localIncarnation = System.currentTimeMillis();
    }
    
    /**
     * 添加成员
     */
    public void addMember(MemberInfo member) {
        members.put(member.getNodeId(), member);
    }
    
    /**
     * 移除成员
     */
    public void removeMember(String nodeId) {
        members.remove(nodeId);
    }
    
    /**
     * 更新成员信息
     */
    public void updateMember(MemberInfo member) {
        MemberInfo existing = members.get(member.getNodeId());
        if (existing != null) {
            // 只有版本号更高的更新才被接受
            if (member.getIncarnation() >= existing.getIncarnation()) {
                members.put(member.getNodeId(), member);
            }
        } else {
            members.put(member.getNodeId(), member);
        }
    }
    
    /**
     * 获取成员信息
     */
    public MemberInfo getMember(String nodeId) {
        return members.get(nodeId);
    }
    
    /**
     * 获取所有活跃成员
     */
    public List<MemberInfo> getAliveMembers() {
        List<MemberInfo> aliveMembers = new ArrayList<>();
        for (MemberInfo member : members.values()) {
            if (member.getStatus() == MemberStatus.ALIVE) {
                aliveMembers.add(member);
            }
        }
        return aliveMembers;
    }
    
    /**
     * 获取所有成员
     */
    public List<MemberInfo> getAllMembers() {
        return new ArrayList<>(members.values());
    }
    
    /**
     * 清空成员列表
     */
    public void clearAllMembers() {
        members.clear();
    }
    
    /**
     * 获取成员数量
     */
    public int getMemberCount() {
        return members.size();
    }
    
    /**
     * 检查是否包含指定成员
     */
    public boolean containsMember(String nodeId) {
        return members.containsKey(nodeId);
    }
    
    /**
     * 获取本地节点ID
     */
    public String getLocalNodeId() {
        return localNodeId;
    }
    
    /**
     * 更新本地版本号
     */
    public void updateLocalIncarnation() {
        this.localIncarnation = System.currentTimeMillis();
    }
    
    /**
     * 获取本地版本号
     */
    public long getLocalIncarnation() {
        return localIncarnation;
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("MembershipList{localNodeId='").append(localNodeId).append("', members=[\n");
        for (MemberInfo member : members.values()) {
            sb.append("  ").append(member.toString()).append("\n");
        }
        sb.append("]}");
        return sb.toString();
    }
}